package com.mkveditor.app

import java.io.InputStream
import java.io.ByteArrayOutputStream

class MKVTrackModifier(private val parser: MKVParser) {
    
    fun setDefaultTracks(input: InputStream, defaultAudioIndex: Int, defaultSubtitleIndex: Int): ByteArray {
        val data = input.readBytes()
        val output = ByteArrayOutputStream()
        
        try {
            // Find the Tracks element
            val tracksInfo = findTracksElement(data)
            
            if (tracksInfo == null) {
                // If we can't find tracks, return original data
                return data
            }
            
            val (tracksStart, tracksSize) = tracksInfo
            
            // Copy everything before tracks
            output.write(data, 0, tracksStart)
            
            // Modify and write tracks
            val modifiedTracks = modifyTracksData(
                data, 
                tracksStart, 
                tracksSize,
                defaultAudioIndex,
                defaultSubtitleIndex
            )
            output.write(modifiedTracks)
            
            // Copy everything after tracks
            val afterTracks = tracksStart + tracksSize
            if (afterTracks < data.size) {
                output.write(data, afterTracks, data.size - afterTracks)
            }
            
        } catch (e: Exception) {
            e.printStackTrace()
            return data
        }
        
        return output.toByteArray()
    }
    
    private fun findTracksElement(data: ByteArray): Pair<Int, Int>? {
        // Tracks ID: 0x1654AE6B
        val tracksID = byteArrayOf(0x16.toByte(), 0x54.toByte(), 0xAE.toByte(), 0x6B.toByte())
        
        var pos = 0
        while (pos < data.size - 4) {
            if (data[pos] == tracksID[0] && 
                data[pos + 1] == tracksID[1] && 
                data[pos + 2] == tracksID[2] && 
                data[pos + 3] == tracksID[3]) {
                
                // Read element size
                val sizeStart = pos + 4
                val size = readElementSize(data, sizeStart)
                val sizeLength = getElementSizeLength(data, sizeStart)
                
                return Pair(pos, 4 + sizeLength + size)
            }
            pos++
        }
        
        return null
    }
    
    private fun modifyTracksData(
        data: ByteArray,
        tracksStart: Int,
        tracksSize: Int,
        defaultAudioIndex: Int,
        defaultSubtitleIndex: Int
    ): ByteArray {
        val output = ByteArrayOutputStream()
        val tracksEnd = tracksStart + tracksSize
        
        // Copy Tracks element ID and size
        val sizeStart = tracksStart + 4
        val sizeLength = getElementSizeLength(data, sizeStart)
        output.write(data, tracksStart, 4 + sizeLength)
        
        // Parse and modify TrackEntry elements
        var pos = tracksStart + 4 + sizeLength
        var audioTrackCount = 0
        var subtitleTrackCount = 0
        
        while (pos < tracksEnd) {
            // TrackEntry ID: 0xAE
            if (data[pos] == 0xAE.toByte()) {
                val entryStart = pos
                pos++
                
                // Read TrackEntry size
                val entrySize = readElementSize(data, pos)
                val entrySizeLength = getElementSizeLength(data, pos)
                pos += entrySizeLength
                
                val entryEnd = pos + entrySize
                val entryData = data.copyOfRange(entryStart, entryEnd)
                
                // Determine track type
                val trackType = getTrackType(entryData)
                
                // Modify default flag based on track type and index
                val modifiedEntry = when (trackType) {
                    2 -> { // Audio
                        val shouldBeDefault = audioTrackCount == defaultAudioIndex
                        audioTrackCount++
                        setDefaultFlag(entryData, shouldBeDefault)
                    }
                    17 -> { // Subtitle
                        val shouldBeDefault = subtitleTrackCount == defaultSubtitleIndex
                        subtitleTrackCount++
                        setDefaultFlag(entryData, shouldBeDefault)
                    }
                    else -> entryData
                }
                
                output.write(modifiedEntry)
                pos = entryEnd
            } else {
                output.write(data[pos].toInt())
                pos++
            }
        }
        
        return output.toByteArray()
    }
    
    private fun getTrackType(trackEntryData: ByteArray): Int {
        // TrackType ID: 0x83
        for (i in 0 until trackEntryData.size - 2) {
            if (trackEntryData[i] == 0x83.toByte()) {
                // Next byte should be size (usually 0x81 for 1 byte)
                if (trackEntryData[i + 1] == 0x81.toByte()) {
                    return trackEntryData[i + 2].toInt() and 0xFF
                }
            }
        }
        return 0
    }
    
    private fun setDefaultFlag(trackEntryData: ByteArray, isDefault: Boolean): ByteArray {
        val output = ByteArrayOutputStream()
        val flagDefaultID = 0x88.toByte()
        var flagFound = false
        var i = 0
        
        while (i < trackEntryData.size) {
            if (trackEntryData[i] == flagDefaultID && i + 2 < trackEntryData.size) {
                // Found FlagDefault element
                output.write(trackEntryData[i].toInt()) // ID
                output.write(trackEntryData[i + 1].toInt()) // Size
                output.write(if (isDefault) 1 else 0) // Value
                i += 3
                flagFound = true
            } else {
                output.write(trackEntryData[i].toInt())
                i++
            }
        }
        
        // If FlagDefault wasn't found, add it before the end of TrackEntry
        if (!flagFound) {
            // Find a good place to insert (after TrackNumber and TrackType)
            val result = ByteArrayOutputStream()
            var inserted = false
            var j = 0
            
            while (j < trackEntryData.size) {
                result.write(trackEntryData[j].toInt())
                
                // Insert after TrackType (0x83)
                if (!inserted && trackEntryData[j] == 0x83.toByte() && j + 2 < trackEntryData.size) {
                    j += 2 // Skip size and value
                    result.write(trackEntryData[j - 1].toInt())
                    result.write(trackEntryData[j].toInt())
                    
                    // Insert FlagDefault
                    result.write(flagDefaultID.toInt())
                    result.write(0x81.toByte().toInt()) // Size = 1
                    result.write(if (isDefault) 1 else 0)
                    inserted = true
                }
                j++
            }
            
            return if (inserted) result.toByteArray() else trackEntryData
        }
        
        return output.toByteArray()
    }
    
    private fun readElementSize(data: ByteArray, offset: Int): Int {
        val firstByte = data[offset].toInt() and 0xFF
        val sizeLength = getElementSizeLength(data, offset)
        
        var size = (firstByte and (0xFF shr sizeLength))
        for (i in 1 until sizeLength) {
            size = (size shl 8) or (data[offset + i].toInt() and 0xFF)
        }
        
        return size
    }
    
    private fun getElementSizeLength(data: ByteArray, offset: Int): Int {
        val firstByte = data[offset].toInt() and 0xFF
        var mask = 0x80
        
        for (i in 1..8) {
            if ((firstByte and mask) != 0) return i
            mask = mask shr 1
        }
        
        return 1
    }
}
