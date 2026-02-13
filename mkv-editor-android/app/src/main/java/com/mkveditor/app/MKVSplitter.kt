package com.mkveditor.app

import java.io.InputStream
import java.io.ByteArrayOutputStream

class MKVSplitter(private val parser: MKVParser) {
    
    fun splitBySize(input: InputStream, maxSizeBytes: Long): List<ByteArray> {
        val outputFiles = mutableListOf<ByteArray>()
        val fullData = input.readBytes()
        
        try {
            // Find cluster boundaries for splitting
            val clusters = findClusters(fullData)
            
            if (clusters.isEmpty()) {
                // If no clusters found, just split by size
                return splitByRawSize(fullData, maxSizeBytes)
            }
            
            var currentFile = ByteArrayOutputStream()
            var currentSize = 0L
            var headerWritten = false
            
            val header = extractHeader(fullData, clusters.first())
            
            for (i in clusters.indices) {
                val clusterStart = clusters[i]
                val clusterEnd = if (i < clusters.size - 1) clusters[i + 1] else fullData.size
                val clusterSize = (clusterEnd - clusterStart).toLong()
                
                // Start new file if current would exceed max size
                if (currentSize + clusterSize > maxSizeBytes && currentSize > 0) {
                    outputFiles.add(currentFile.toByteArray())
                    currentFile = ByteArrayOutputStream()
                    currentSize = 0
                    headerWritten = false
                }
                
                // Write header if needed
                if (!headerWritten) {
                    currentFile.write(header)
                    currentSize += header.size
                    headerWritten = true
                }
                
                // Write cluster
                currentFile.write(fullData, clusterStart, clusterEnd - clusterStart)
                currentSize += clusterSize
            }
            
            // Add last file
            if (currentSize > 0) {
                outputFiles.add(currentFile.toByteArray())
            }
            
        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback to raw split
            return splitByRawSize(fullData, maxSizeBytes)
        }
        
        return outputFiles
    }
    
    fun splitByTime(input: InputStream, durationSeconds: Int): List<ByteArray> {
        val outputFiles = mutableListOf<ByteArray>()
        val fullData = input.readBytes()
        
        try {
            val clusters = findClustersWithTimecodes(fullData)
            
            if (clusters.isEmpty()) {
                // Can't split by time without timecodes, fall back to count-based split
                return splitByCount(fullData, 2)
            }
            
            val header = extractHeader(fullData, clusters.first().first)
            val targetDurationMs = durationSeconds * 1000L
            var currentFile = ByteArrayOutputStream()
            var currentStartTime = 0L
            var headerWritten = false
            
            for (i in clusters.indices) {
                val (clusterStart, timecode) = clusters[i]
                val clusterEnd = if (i < clusters.size - 1) clusters[i + 1].first else fullData.size
                
                // Check if we need to start a new file
                if (timecode - currentStartTime >= targetDurationMs && currentFile.size() > 0) {
                    outputFiles.add(currentFile.toByteArray())
                    currentFile = ByteArrayOutputStream()
                    currentStartTime = timecode
                    headerWritten = false
                }
                
                // Write header if needed
                if (!headerWritten) {
                    currentFile.write(header)
                    headerWritten = true
                }
                
                // Write cluster
                currentFile.write(fullData, clusterStart, clusterEnd - clusterStart)
            }
            
            // Add last file
            if (currentFile.size() > 0) {
                outputFiles.add(currentFile.toByteArray())
            }
            
        } catch (e: Exception) {
            e.printStackTrace()
            return splitByCount(fullData, 2)
        }
        
        return outputFiles
    }
    
    private fun findClusters(data: ByteArray): List<Int> {
        val clusters = mutableListOf<Int>()
        val clusterID = byteArrayOf(0x1F.toByte(), 0x43.toByte(), 0xB6.toByte(), 0x75.toByte())
        
        var pos = 0
        while (pos < data.size - 4) {
            if (data[pos] == clusterID[0] && 
                data[pos + 1] == clusterID[1] && 
                data[pos + 2] == clusterID[2] && 
                data[pos + 3] == clusterID[3]) {
                clusters.add(pos)
                pos += 4
            } else {
                pos++
            }
        }
        
        return clusters
    }
    
    private fun findClustersWithTimecodes(data: ByteArray): List<Pair<Int, Long>> {
        val clusters = mutableListOf<Pair<Int, Long>>()
        val clusterID = byteArrayOf(0x1F.toByte(), 0x43.toByte(), 0xB6.toByte(), 0x75.toByte())
        val timecodeID = byteArrayOf(0xE7.toByte())
        
        var pos = 0
        while (pos < data.size - 4) {
            if (data[pos] == clusterID[0] && 
                data[pos + 1] == clusterID[1] && 
                data[pos + 2] == clusterID[2] && 
                data[pos + 3] == clusterID[3]) {
                
                // Try to read timecode (usually within first 20 bytes of cluster)
                var timecode = 0L
                for (offset in 4..24) {
                    if (pos + offset < data.size && data[pos + offset] == timecodeID[0]) {
                        // Read the timecode value (simplified)
                        val tcSize = data[pos + offset + 1].toInt() and 0xFF
                        if (tcSize <= 8 && pos + offset + 1 + tcSize < data.size) {
                            for (i in 0 until tcSize) {
                                timecode = (timecode shl 8) or (data[pos + offset + 2 + i].toLong() and 0xFF)
                            }
                            break
                        }
                    }
                }
                
                clusters.add(Pair(pos, timecode))
                pos += 4
            } else {
                pos++
            }
        }
        
        return clusters
    }
    
    private fun extractHeader(data: ByteArray, firstClusterPos: Int): ByteArray {
        // Extract everything before the first cluster (EBML + Segment Info + Tracks)
        return data.copyOfRange(0, firstClusterPos)
    }
    
    private fun splitByRawSize(data: ByteArray, maxSize: Long): List<ByteArray> {
        val result = mutableListOf<ByteArray>()
        var offset = 0
        
        while (offset < data.size) {
            val chunkSize = minOf(maxSize.toInt(), data.size - offset)
            result.add(data.copyOfRange(offset, offset + chunkSize))
            offset += chunkSize
        }
        
        return result
    }
    
    private fun splitByCount(data: ByteArray, count: Int): List<ByteArray> {
        val result = mutableListOf<ByteArray>()
        val chunkSize = data.size / count
        
        for (i in 0 until count) {
            val start = i * chunkSize
            val end = if (i == count - 1) data.size else (i + 1) * chunkSize
            result.add(data.copyOfRange(start, end))
        }
        
        return result
    }
}
