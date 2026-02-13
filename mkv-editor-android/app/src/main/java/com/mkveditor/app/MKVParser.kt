package com.mkveditor.app

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class MKVParser {
    var fileInfo: MKVFileInfo = MKVFileInfo()
    private val ebmlIds = mapOf(
        0x1A45DFA3 to "EBML",
        0x18538067 to "Segment",
        0x1549A966 to "SegmentInfo",
        0x1654AE6B to "Tracks",
        0xAE to "TrackEntry",
        0xD7 to "TrackNumber",
        0x83 to "TrackType",
        0x86 to "CodecID",
        0x536E to "Name",
        0x22B59C to "Language",
        0x88 to "FlagDefault",
        0x55B0 to "Color",
        0x2AD7B1 to "TimecodeScale",
        0x4489 to "Duration"
    )
    
    fun parse(input: InputStream): MKVFileInfo {
        try {
            val buffer = input.readBytes()
            var offset = 0
            
            // Parse EBML header
            val (ebmlId, ebmlSize, newOffset) = readElement(buffer, offset)
            offset = newOffset
            
            if (ebmlId == 0x1A45DFA3) {
                offset += ebmlSize.toInt()
            }
            
            // Parse Segment
            val (segId, segSize, segOffset) = readElement(buffer, offset)
            offset = segOffset
            
            if (segId == 0x18538067) {
                parseSegment(buffer, offset, segSize.toInt())
            }
            
            fileInfo.fileSize = buffer.size.toLong()
            
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        return fileInfo
    }
    
    private fun parseSegment(buffer: ByteArray, start: Int, size: Int) {
        var offset = start
        val end = start + size
        
        while (offset < end && offset < buffer.size) {
            try {
                val (id, elemSize, newOffset) = readElement(buffer, offset)
                offset = newOffset
                
                when (id) {
                    0x1549A966 -> parseSegmentInfo(buffer, offset, elemSize.toInt())
                    0x1654AE6B -> parseTracks(buffer, offset, elemSize.toInt())
                }
                
                offset += elemSize.toInt()
            } catch (e: Exception) {
                break
            }
        }
    }
    
    private fun parseSegmentInfo(buffer: ByteArray, start: Int, size: Int) {
        var offset = start
        val end = start + size
        
        while (offset < end && offset < buffer.size) {
            try {
                val (id, elemSize, newOffset) = readElement(buffer, offset)
                offset = newOffset
                
                when (id) {
                    0x2AD7B1 -> { // TimecodeScale
                        // Read timecode scale
                    }
                    0x4489 -> { // Duration
                        if (elemSize <= 8) {
                            val duration = readFloat(buffer, offset, elemSize.toInt())
                            fileInfo.duration = (duration * 1000).toLong() // Convert to milliseconds
                        }
                    }
                }
                
                offset += elemSize.toInt()
            } catch (e: Exception) {
                break
            }
        }
    }
    
    private fun parseTracks(buffer: ByteArray, start: Int, size: Int) {
        var offset = start
        val end = start + size
        val tracks = mutableListOf<TrackInfo>()
        
        while (offset < end && offset < buffer.size) {
            try {
                val (id, elemSize, newOffset) = readElement(buffer, offset)
                offset = newOffset
                
                if (id == 0xAE) { // TrackEntry
                    val track = parseTrackEntry(buffer, offset, elemSize.toInt())
                    tracks.add(track)
                }
                
                offset += elemSize.toInt()
            } catch (e: Exception) {
                break
            }
        }
        
        fileInfo.tracks = tracks
    }
    
    private fun parseTrackEntry(buffer: ByteArray, start: Int, size: Int): TrackInfo {
        var offset = start
        val end = start + size
        val track = TrackInfo()
        
        while (offset < end && offset < buffer.size) {
            try {
                val (id, elemSize, newOffset) = readElement(buffer, offset)
                offset = newOffset
                
                when (id) {
                    0xD7 -> track.number = readUInt(buffer, offset, elemSize.toInt()).toInt()
                    0x83 -> track.type = readUInt(buffer, offset, elemSize.toInt()).toInt()
                    0x86 -> track.codecId = readString(buffer, offset, elemSize.toInt())
                    0x536E -> track.name = readString(buffer, offset, elemSize.toInt())
                    0x22B59C -> track.language = readString(buffer, offset, elemSize.toInt())
                    0x88 -> track.isDefault = readUInt(buffer, offset, elemSize.toInt()) == 1L
                }
                
                offset += elemSize.toInt()
            } catch (e: Exception) {
                break
            }
        }
        
        return track
    }
    
    private fun readElement(buffer: ByteArray, offset: Int): Triple<Int, Long, Int> {
        var pos = offset
        val id = readVInt(buffer, pos)
        pos += getVIntSize(buffer[offset].toInt() and 0xFF)
        val size = readVInt(buffer, pos)
        pos += getVIntSize(buffer[pos].toInt() and 0xFF)
        return Triple(id.toInt(), size, pos)
    }
    
    private fun readVInt(buffer: ByteArray, offset: Int): Long {
        val firstByte = buffer[offset].toInt() and 0xFF
        val size = getVIntSize(firstByte)
        
        var value = (firstByte and (0xFF shr size)).toLong()
        for (i in 1 until size) {
            value = (value shl 8) or (buffer[offset + i].toLong() and 0xFF)
        }
        
        return value
    }
    
    private fun getVIntSize(firstByte: Int): Int {
        var mask = 0x80
        for (i in 1..8) {
            if ((firstByte and mask) != 0) return i
            mask = mask shr 1
        }
        return 1
    }
    
    private fun readUInt(buffer: ByteArray, offset: Int, size: Int): Long {
        var value = 0L
        for (i in 0 until size.coerceAtMost(8)) {
            value = (value shl 8) or (buffer[offset + i].toLong() and 0xFF)
        }
        return value
    }
    
    private fun readFloat(buffer: ByteArray, offset: Int, size: Int): Double {
        return when (size) {
            4 -> {
                val bits = readUInt(buffer, offset, 4).toInt()
                java.lang.Float.intBitsToFloat(bits).toDouble()
            }
            8 -> {
                val bits = readUInt(buffer, offset, 8)
                java.lang.Double.longBitsToDouble(bits)
            }
            else -> 0.0
        }
    }
    
    private fun readString(buffer: ByteArray, offset: Int, size: Int): String {
        return String(buffer, offset, size, Charsets.UTF_8)
    }
}

data class MKVFileInfo(
    var fileName: String = "",
    var fileSize: Long = 0,
    var duration: Long = 0,
    var tracks: List<TrackInfo> = emptyList()
) {
    val videoTracks: List<TrackInfo>
        get() = tracks.filter { it.type == 1 }
    
    val audioTracks: List<TrackInfo>
        get() = tracks.filter { it.type == 2 }
    
    val subtitleTracks: List<TrackInfo>
        get() = tracks.filter { it.type == 17 }
}

data class TrackInfo(
    var number: Int = 0,
    var type: Int = 0, // 1=video, 2=audio, 17=subtitle
    var codecId: String = "",
    var name: String = "",
    var language: String = "und",
    var isDefault: Boolean = false
) {
    val typeName: String
        get() = when (type) {
            1 -> "Video"
            2 -> "Audio"
            17 -> "Subtitle"
            else -> "Unknown"
        }
}
