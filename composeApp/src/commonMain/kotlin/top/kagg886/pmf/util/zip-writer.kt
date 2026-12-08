package top.kagg886.pmf.util

import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import okio.BufferedSink

/** CRC-32 (the checksum ZIP files use). */
private val crcTable = IntArray(256) { n ->
    var c = n
    repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor 0xEDB88320.toInt() else c ushr 1 }
    c
}

fun crc32(bytes: ByteArray): Int {
    var c = -1
    for (b in bytes) c = crcTable[(c xor b.toInt()) and 0xFF] xor (c ushr 8)
    return c.inv()
}

/**
 * Writes a ZIP file one entry at a time, without compression (pictures are already compressed), so only one
 * picture is held in memory at once. File names are stored as UTF-8, so Japanese titles stay readable.
 */
class ZipWriter(private val out: BufferedSink) : AutoCloseable {
    private class Entry(val name: ByteArray, val crc: Int, val size: Int, val offset: Long)

    private val entries = mutableListOf<Entry>()
    private var offset = 0L
    private val time: Int
    private val date: Int

    init {
        val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
        time = (now.hour shl 11) or (now.minute shl 5) or (now.second / 2)
        date = ((now.year - 1980).coerceAtLeast(0) shl 9) or (now.month.ordinal + 1 shl 5) or now.day
    }

    fun add(name: String, data: ByteArray) {
        val nameBytes = name.encodeToByteArray()
        val crc = crc32(data)
        entries += Entry(nameBytes, crc, data.size, offset)
        out.writeIntLe(0x04034b50)
        out.writeShortLe(20) // version needed
        out.writeShortLe(0x0800) // UTF-8 names
        out.writeShortLe(0) // stored (no compression)
        out.writeShortLe(time)
        out.writeShortLe(date)
        out.writeIntLe(crc)
        out.writeIntLe(data.size)
        out.writeIntLe(data.size)
        out.writeShortLe(nameBytes.size)
        out.writeShortLe(0)
        out.write(nameBytes)
        out.write(data)
        offset += 30 + nameBytes.size + data.size
    }

    override fun close() {
        val start = offset
        var size = 0L
        for (e in entries) {
            out.writeIntLe(0x02014b50)
            out.writeShortLe(20) // made by
            out.writeShortLe(20) // needed
            out.writeShortLe(0x0800)
            out.writeShortLe(0)
            out.writeShortLe(time)
            out.writeShortLe(date)
            out.writeIntLe(e.crc)
            out.writeIntLe(e.size)
            out.writeIntLe(e.size)
            out.writeShortLe(e.name.size)
            out.writeShortLe(0) // extra
            out.writeShortLe(0) // comment
            out.writeShortLe(0) // disk
            out.writeShortLe(0) // internal attributes
            out.writeIntLe(0) // external attributes
            out.writeIntLe(e.offset.toInt())
            out.write(e.name)
            size += 46 + e.name.size
        }
        out.writeIntLe(0x06054b50)
        out.writeShortLe(0)
        out.writeShortLe(0)
        out.writeShortLe(entries.size)
        out.writeShortLe(entries.size)
        out.writeIntLe(size.toInt())
        out.writeIntLe(start.toInt())
        out.writeShortLe(0)
        out.close()
    }
}
