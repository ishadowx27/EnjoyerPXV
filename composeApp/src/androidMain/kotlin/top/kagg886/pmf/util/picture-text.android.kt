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

/**
 * Finds speech bubbles: white areas closed in by an outline. Each line of text is matched to the bubble around it
 * (its id, or 0 when it isn't in one), and each bubble's inside area is returned in whole-picture pixels.
 */
private fun findBubbles(bitmap: Bitmap, lines: List<Found>): Pair<IntArray, Map<Int, Rect>> {
    val scale = maxOf(1, maxOf(bitmap.width, bitmap.height) / 1200)
    val sw = bitmap.width / scale
    val sh = bitmap.height / scale
    val small = if (scale == 1) bitmap else Bitmap.createScaledBitmap(bitmap, sw, sh, true)
    val pixels = IntArray(sw * sh)
    small.getPixels(pixels, 0, sw, 0, 0, sw, sh)
    if (small !== bitmap) small.recycle()
    // 0: not looked at yet, -1: dark (ink), above 0: the white area it belongs to.
    val label = IntArray(sw * sh)
    for (i in pixels.indices) {
        val c = pixels[i]
        val lum = (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
        if (lum < 190) label[i] = -1
    }
    val areas = HashMap<Int, Rect>()
    val sizes = HashMap<Int, Int>()
    val edges = HashSet<Int>()
    var next = 1
    val stack = IntArray(sw * sh)
    fun fill(seed: Int): Int {
        if (label[seed] != 0) return label[seed]
        val id = next++
        var top = 0
        stack[top++] = seed
        label[seed] = id
        var count = 0
        var minX = sw
        var minY = sh
        var maxX = 0
        var maxY = 0
        while (top > 0) {
            val p = stack[--top]
            val x = p % sw
            val y = p / sw
            count++
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
            if (x == 0 || y == 0 || x == sw - 1 || y == sh - 1) edges += id
            if (x > 0 && label[p - 1] == 0) {
                label[p - 1] = id
                stack[top++] = p - 1
            }
            if (x < sw - 1 && label[p + 1] == 0) {
                label[p + 1] = id
                stack[top++] = p + 1
            }
            if (y > 0 && label[p - sw] == 0) {
                label[p - sw] = id
                stack[top++] = p - sw
            }
            if (y < sh - 1 && label[p + sw] == 0) {
                label[p + sw] = id
                stack[top++] = p + sw
            }
        }
        sizes[id] = count
        areas[id] = Rect(minX * scale, minY * scale, (maxX + 1) * scale, (maxY + 1) * scale)
        return id
    }
    // Look around each line (just outside its letters) for the white area it sits in.
    val lineArea = IntArray(lines.size)
    for ((index, line) in lines.withIndex()) {
        val b = line.box
        val pad = maxOf(2, minOf(b.width(), b.height()) / 4)
        val votes = HashMap<Int, Int>()
        for (k in 0..15) {
            val f = k / 15f
            val points = listOf(
                (b.left + f * b.width()).toInt() to b.top - pad,
                (b.left + f * b.width()).toInt() to b.bottom + pad,
                b.left - pad to (b.top + f * b.height()).toInt(),
                b.right + pad to (b.top + f * b.height()).toInt(),
            )
            for ((px, py) in points) {
                val x = (px / scale).coerceIn(0, sw - 1)
                val y = (py / scale).coerceIn(0, sh - 1)
                val i = y * sw + x
                if (label[i] == -1) continue
                val id = fill(i)
                votes[id] = (votes[id] ?: 0) + 1
            }
        }
        lineArea[index] = votes.maxByOrNull { it.value }?.key ?: 0
    }
    // A white area is a bubble only when it's closed (doesn't run off the picture), isn't huge, and the text
    // fills a fair part of it (a whole white panel background with a little text isn't a bubble).
    val total = sw * sh
    val bubbles = HashMap<Int, Rect>()
    for (id in lineArea.toSet()) {
        if (id <= 0 || id in edges) continue
        val area = areas[id] ?: continue
        if ((sizes[id] ?: 0) > total / 5) continue
        val text = Rect(lines[lineArea.indexOf(id)].box)
        lines.indices.filter { lineArea[it] == id }.forEach { text.union(lines[it].box) }
        val textArea = text.width().toLong() * text.height()
        if (textArea * 14 < area.width().toLong() * area.height()) continue
        bubbles[id] = area
    }
    return IntArray(lines.size) { if (lineArea[it] in bubbles) lineArea[it] else 0 } to bubbles
}

/** Drops furigana: the tiny reading hints printed beside kanji, which would garble the sentence. */
private fun List<Found>.withoutFurigana(): List<Found> {
    if (size < 2) return this
    val letters = map { minOf(it.box.width(), it.box.height()) }.sorted()
    val usual = letters[letters.size / 2]
    return filter { minOf(it.box.width(), it.box.height()) >= usual * 0.62f }
}

actual suspend fun readPictureText(bytes: ByteArray): List<PictureTextBlock> = withContext(Dispatchers.Default) {
    val bitmap = decode(bytes) ?: error("couldn't open the picture")
    try {
        val w = bitmap.width
        val h = bitmap.height
        val (lines, korean) = readLines(bitmap)
        if (lines.isEmpty()) return@withContext emptyList()
        // Text inside the same speech bubble belongs together; text outside bubbles is grouped by closeness.
        val (bubbleOf, bubbles) = findBubbles(bitmap, lines)
        val groups = mutableListOf<Pair<String, Rect>>()
        for ((id, members) in lines.indices.filter { bubbleOf[it] > 0 }.groupBy { bubbleOf[it] }) {
            val (text, textBox) = orderAndJoin(members.map { lines[it] }.withoutFurigana(), korean)
            // The box covers the bubble's inside (a little smaller), so the English has room.
            val inside = Rect(bubbles.getValue(id)).apply { inset(width() / 14, height() / 14) }
            if (!inside.contains(textBox)) inside.union(textBox)
            groups += text to inside
        }
        groups += groupByCloseness(lines.indices.filter { bubbleOf[it] == 0 }.map { lines[it] }, korean)
        groups.sortedWith(compareBy<Pair<String, Rect>> { it.second.top }.thenByDescending { it.second.right })
            .map { (text, box) ->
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

actual suspend fun readTextInArea(bytes: ByteArray, left: Float, top: Float, right: Float, bottom: Float): String =
    withContext(Dispatchers.Default) {
        val bitmap = decode(bytes) ?: error("couldn't open the picture")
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
            val (lines, korean) = readLines(area)
            area.recycle()
            orderAndJoin(lines.withoutFurigana(), korean).first
        } finally {
            bitmap.recycle()
        }
    }

/** Groups lines that sit close together (text outside bubbles), one group per caption. */
private fun groupByCloseness(lines: List<Found>, spaced: Boolean): List<Pair<String, Rect>> {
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
        orderAndJoin(members.map { lines[it] }.withoutFurigana(), spaced)
    }
}

/**
 * Puts a group's lines in reading order and joins them: columns of vertical text right to left (as in manga),
 * rows of horizontal text top to bottom. Returns the sentence and the box around it.
 */
private fun orderAndJoin(group: List<Found>, spaced: Boolean): Pair<String, Rect> {
    if (group.isEmpty()) return "" to Rect()
    val box = Rect(group.first().box).apply { group.forEach { union(it.box) } }
    // Size of one letter, from the narrow side of each line.
    val letter = group.map { minOf(it.box.width(), it.box.height()) }.sorted()[group.size / 2].coerceAtLeast(8)
    // Vertical when the lines are tall and thin, or (when the reader gave single letters) the group is tall.
    val tallLines = group.count { it.box.height() > it.box.width() * 1.2f }
    val shortLines = group.all { it.text.length <= 2 }
    val vertical = tallLines * 2 >= group.size || (shortLines && box.height() > box.width())
    val ordered = if (vertical) {
        group.sortedWith(compareBy<Found> { (box.right - it.box.centerX()) / letter }.thenBy { it.box.top })
    } else {
        group.sortedWith(compareBy<Found> { (it.box.centerY() - box.top) / letter }.thenBy { it.box.left })
    }
    return ordered.joinToString(if (spaced) " " else "") { it.text } to box
}
