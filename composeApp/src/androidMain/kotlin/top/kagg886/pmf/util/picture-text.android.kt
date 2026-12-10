package top.kagg886.pmf.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}

// The three readers are built into the app; each is created once and kept.
private val japanese: TextRecognizer by lazy { TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build()) }
private val korean: TextRecognizer by lazy { TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build()) }
private val chinese: TextRecognizer by lazy { TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build()) }

private fun Char.isKana() = this in '぀'..'ヿ'
private fun Char.isHangul() = this in '가'..'힯' || this in 'ᄀ'..'ᇿ' || this in '㄰'..'㆏'
private fun Char.isHan() = this in '一'..'鿿' || this in '㐀'..'䶿'

/** Decodes the picture, shrinking very large ones (over about 16 million pixels) to save memory. */
private fun decode(bytes: ByteArray): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth.toLong() * bounds.outHeight / (sample.toLong() * sample) > 16_000_000L) sample *= 2
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
}

private fun Text.score(test: (Char) -> Boolean) = text.count(test)

/** One line of text found by the reader, with its box in whole-picture pixels. */
private class Found(val text: String, val box: Rect)

/** Reads one slice of the picture with the language reader that suits it best. */
private suspend fun readSlice(image: InputImage): Pair<Text, Boolean> {
    val ja = japanese.process(image).await()
    if (ja.score { it.isKana() } >= 2) return ja to false
    val ko = korean.process(image).await()
    if (ko.score { it.isHangul() } > ja.score { it.isKana() || it.isHan() } / 2) return ko to true
    val zh = chinese.process(image).await()
    return (if (zh.score { it.isHan() } > ja.score { it.isHan() }) zh else ja) to false
}

private fun Rect.overlapRatio(other: Rect): Float {
    val r = Rect()
    if (!r.setIntersect(this, other)) return 0f
    val area = r.width().toFloat() * r.height()
    return area / minOf(width() * height(), other.width() * other.height()).coerceAtLeast(1)
}

actual suspend fun readPictureText(bytes: ByteArray): List<PictureTextBlock> = withContext(Dispatchers.Default) {
    val bitmap = decode(bytes) ?: error("couldn't open the picture")
    try {
        val w = bitmap.width
        val h = bitmap.height
        // Tall pages (manga strips) are read in overlapping slices about as tall as they are wide, so the
        // letters stay big enough for the reader; a whole tall page would be shrunk until the text is unreadable.
        val sliceHeight = minOf(h, (w * 1.3f).toInt().coerceAtLeast(400))
        val step = (sliceHeight * 0.8f).toInt().coerceAtLeast(1)
        val found = mutableListOf<Found>()
        var korean = false
        var top = 0
        while (true) {
            val height = minOf(sliceHeight, h - top)
            val slice = if (top == 0 && height == h) bitmap else Bitmap.createBitmap(bitmap, 0, top, w, height)
            val (text, isKorean) = readSlice(InputImage.fromBitmap(slice, 0))
            if (slice !== bitmap) slice.recycle()
            korean = korean || isKorean
            for (block in text.textBlocks) {
                for (line in block.lines) {
                    val box = line.boundingBox ?: continue
                    val t = line.text.trim()
                    if (t.none { it.isKana() || it.isHan() || it.isHangul() }) continue
                    box.offset(0, top)
                    // The same line read twice where slices overlap: keep the longer reading.
                    val twin = found.indexOfFirst { it.box.overlapRatio(box) > 0.6f }
                    if (twin >= 0) {
                        if (t.length > found[twin].text.length) found[twin] = Found(t, box)
                    } else {
                        found += Found(t, box)
                    }
                }
            }
            if (top + height >= h) break
            top += step
        }
        groupIntoBubbles(found, korean).map { (text, box) ->
            PictureTextBlock(
                text = text,
                left = (box.left / w.toFloat()).coerceIn(0f, 1f),
                top = (box.top / h.toFloat()).coerceIn(0f, 1f),
                right = (box.right / w.toFloat()).coerceIn(0f, 1f),
                bottom = (box.bottom / h.toFloat()).coerceIn(0f, 1f),
            )
        }
    } finally {
        bitmap.recycle()
    }
}

/**
 * Puts lines that sit close together into one bubble, and orders them the way they're read: columns of vertical
 * text right to left (as in manga), rows of horizontal text top to bottom.
 */
private fun groupIntoBubbles(lines: List<Found>, spaced: Boolean): List<Pair<String, Rect>> {
    if (lines.isEmpty()) return emptyList()
    val parent = IntArray(lines.size) { it }
    fun root(i: Int): Int {
        var x = i
        while (parent[x] != x) x = parent[x]
        return x
    }
    // Two lines belong together when their boxes, grown by about one letter, touch.
    val grown = lines.map { f ->
        val letter = minOf(f.box.width(), f.box.height()).coerceAtLeast(8)
        Rect(f.box).apply { inset(-(letter * 0.7f).toInt(), -(letter * 0.7f).toInt()) }
    }
    for (i in lines.indices) {
        for (j in i + 1 until lines.size) {
            if (Rect.intersects(grown[i], grown[j])) parent[root(i)] = root(j)
        }
    }
    return lines.indices.groupBy { root(it) }.values.map { members ->
        val group = members.map { lines[it] }
        val box = Rect(group.first().box).apply { group.forEach { union(it.box) } }
        // Size of one letter, from the narrow side of each line.
        val letter = group.map { minOf(it.box.width(), it.box.height()) }.sorted()[group.size / 2].coerceAtLeast(8)
        // Vertical when the lines are tall and thin, or (when the reader gave single letters) the bubble is tall.
        val tallLines = group.count { it.box.height() > it.box.width() * 1.2f }
        val shortLines = group.all { it.text.length <= 2 }
        val vertical = tallLines * 2 >= group.size || (shortLines && box.height() > box.width())
        val ordered = if (vertical) {
            // Columns from right to left, each read top to bottom.
            group.sortedWith(compareBy<Found> { (box.right - it.box.centerX()) / letter }.thenBy { it.box.top })
        } else {
            // Rows from top to bottom, each read left to right.
            group.sortedWith(compareBy<Found> { (it.box.centerY() - box.top) / letter }.thenBy { it.box.left })
        }
        ordered.joinToString(if (spaced) " " else "") { it.text } to box
    }.sortedWith(compareBy<Pair<String, Rect>> { it.second.top }.thenByDescending { it.second.right })
}
