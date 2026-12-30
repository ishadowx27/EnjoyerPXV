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

/** Decodes the picture. Ones wider than about 2400 pixels are shrunk unless [full]: letters stay readable, and it's far quicker. */
private fun decode(bytes: ByteArray, full: Boolean = false): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (
        bounds.outWidth.toLong() * bounds.outHeight / (sample.toLong() * sample) > 16_000_000L ||
        (!full && bounds.outWidth / sample > 2400)
    ) {
        sample *= 2
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
}

private fun Text.score(test: (Char) -> Boolean) = text.count(test)

/** One line of text found by the reader, with its box in whole-picture pixels. */
private class Found(val text: String, val box: Rect)

/** Reads one slice of the picture with the language reader that suits it best. */
private suspend fun readSlice(image: InputImage): Pair<Text, Boolean> {
    val ja = japanese.process(image).await()
    // Plenty of kana: Japanese. Nothing at all: most drawings, so the other two readers needn't look.
    if (ja.score { it.isKana() } >= 2 || ja.textBlocks.isEmpty()) return ja to false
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

/**
 * Reads every line of text in the picture. Tall pages (manga strips) are read in overlapping slices about as tall
 * as they are wide, so the letters stay big enough for the reader. Returns the lines and whether they're Korean.
 */
private suspend fun readLines(bitmap: Bitmap): Pair<List<Found>, Boolean> {
    val w = bitmap.width
    val h = bitmap.height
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
    return found to korean
}

private fun Found.toPiece() = TextPiece(text, PixelBox(box.left, box.top, box.right, box.bottom))

/** Looks for bubbles on a copy shrunk to about 1200 pixels, which is plenty for outlines and much faster. */
private fun Bitmap.bubbles(lines: List<TextPiece>): Bubbles {
    val scale = maxOf(1, maxOf(width, height) / 1200)
    val sw = width / scale
    val sh = height / scale
    val small = if (scale == 1) this else Bitmap.createScaledBitmap(this, sw, sh, true)
    val pixels = IntArray(sw * sh)
    small.getPixels(pixels, 0, sw, 0, 0, sw, sh)
    if (small !== this) small.recycle()
    return findBubbles(pixels, sw, sh, scale, lines)
}

// Single strokes the reader sees in plain drawing lines.
private const val STROKES = "ノ一ーくへしハ八二三ニイトリソンつの人入十口ロ丶｜l"

/** Takes a closer look at a bubble nobody read: short lines like "…!?" are easily missed on a full page. */
private suspend fun Bitmap.readCloser(area: PixelBox, isKorean: Boolean): List<TextPiece> {
    val box = area.within(PixelBox(0, 0, width, height))
    val zoom = (480f / minOf(box.width, box.height)).coerceIn(1f, 4f)
    val cut = Bitmap.createBitmap(this, box.left, box.top, box.width, box.height)
    val big = Bitmap.createScaledBitmap(cut, (box.width * zoom).toInt(), (box.height * zoom).toInt(), true)
    if (big !== cut) cut.recycle()
    val text = (if (isKorean) korean else japanese).process(InputImage.fromBitmap(big, 0)).await()
    big.recycle()
    val pieces = text.textBlocks.flatMap { it.lines }.mapNotNull { line ->
        val b = line.boundingBox ?: return@mapNotNull null
        TextPiece(
            line.text.trim(),
            PixelBox(
                box.left + (b.left / zoom).toInt(),
                box.top + (b.top / zoom).toInt(),
                box.left + (b.right / zoom).toInt(),
                box.top + (b.bottom / zoom).toInt(),
            ),
        )
    }
    val all = pieces.joinToString("") { it.text }
    val real = all.count { (it.isKana() || it.isHan() || it.isHangul()) && it !in STROKES }
    val marks = all.any { it in "!?！？…‥" }
    return if (real >= 2 || (real == 1 && marks)) pieces else emptyList()
}

actual suspend fun readPictureText(bytes: ByteArray): List<PictureTextBlock> = withContext(Dispatchers.Default) {
    val bitmap = decode(bytes) ?: error("couldn't open the picture")
    try {
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val (found, isKorean) = readLines(bitmap)
        // Pictures without any text at all are left alone.
        if (found.isEmpty()) return@withContext emptyList()
        var lines = found.map { it.toPiece() }
        var bubbles = bitmap.bubbles(lines)
        val missed = bubbles.unread.flatMap { area ->
            runCatching { bitmap.readCloser(area, isKorean) }.getOrDefault(emptyList())
        }
        if (missed.isNotEmpty()) {
            lines = lines + missed
            bubbles = bitmap.bubbles(lines)
        }
        layOutPage(lines, bubbles, isKorean).map { (text, box) ->
            PictureTextBlock(
                text = text,
                left = (box.left / w).coerceIn(0f, 1f),
                top = (box.top / h).coerceIn(0f, 1f),
                right = (box.right / w).coerceIn(0f, 1f),
                bottom = (box.bottom / h).coerceIn(0f, 1f),
            )
        }
    } finally {
        bitmap.recycle()
    }
}

actual suspend fun readTextInArea(bytes: ByteArray, left: Float, top: Float, right: Float, bottom: Float): String = withContext(Dispatchers.Default) {
    val bitmap = decode(bytes, full = true) ?: error("couldn't open the picture")
    try {
        val x = (left * bitmap.width).toInt().coerceIn(0, bitmap.width - 1)
        val y = (top * bitmap.height).toInt().coerceIn(0, bitmap.height - 1)
        val cw = ((right - left) * bitmap.width).toInt().coerceIn(1, bitmap.width - x)
        val ch = ((bottom - top) * bitmap.height).toInt().coerceIn(1, bitmap.height - y)
        var area = Bitmap.createBitmap(bitmap, x, y, cw, ch)
        // Small selections are enlarged so the reader can make out the letters.
        if (minOf(cw, ch) < 300) {
            val k = 300f / minOf(cw, ch)
            val big = Bitmap.createScaledBitmap(area, (cw * k).toInt(), (ch * k).toInt(), true)
            area.recycle()
            area = big
        }
        val (found, isKorean) = readLines(area)
        area.recycle()
        // Several speeches in one box are kept on lines of their own.
        readingOrder(splitSpeech(found.map { it.toPiece() }, isKorean)).joinToString("\n") { it.text }
    } finally {
        bitmap.recycle()
    }
}
