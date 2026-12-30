package top.kagg886.pmf.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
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
import kotlin.math.ceil
import kotlin.math.sqrt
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

/** Looks for bubbles on a copy of at most about three million pixels: enough for small letters, and quick. */
private fun Bitmap.bubbles(lines: List<TextPiece>): Bubbles {
    val scale = ceil(sqrt(width.toDouble() * height / 3_000_000)).toInt().coerceAtLeast(1)
    val sw = width / scale
    val sh = height / scale
    val small = if (scale == 1) this else Bitmap.createScaledBitmap(this, sw, sh, true)
    val pixels = IntArray(sw * sh)
    small.getPixels(pixels, 0, sw, 0, 0, sw, sh)
    if (small !== this) small.recycle()
    return findBubbles(pixels, sw, sh, scale, lines)
}

private fun Char.isComicLetter() = isKana() || isHan() || isHangul()

/** Reads speeches after laying their letters out as horizontal lines, which the reader is far better at. */
private suspend fun Bitmap.readSpeeches(speeches: List<InkSpeech>, scale: Int): List<String> {
    suspend fun read(reader: TextRecognizer): List<String> {
        val texts = List(speeches.size) { StringBuilder() }
        for (sheet in TextSheet.layOut(speeches, scale)) {
            val page = Bitmap.createBitmap(sheet.width, sheet.height, Bitmap.Config.ARGB_8888)
            drawSheet(sheet, page)
            val lines = reader.process(InputImage.fromBitmap(page, 0)).await().textBlocks.flatMap { it.lines }
            page.recycle()
            lines.mapNotNull { l -> l.boundingBox?.let { it to l.text } }
                .sortedWith(compareBy({ (box, _) -> (box.centerY() - TextSheet.MARGIN / 2) / TextSheet.LINE }, { (box, _) -> box.left }))
                .forEach { (box, text) -> sheet.speechAt(box.centerY())?.let { texts[it].append(text.filterNot(Char::isWhitespace)) } }
        }
        return texts.map { it.toString() }
    }
    val ja = read(japanese)
    // Vertical Chinese: plenty of characters but not a single kana.
    val all = ja.joinToString("")
    if (all.none { it.isKana() } && all.count { it.isHan() } >= 6) return read(chinese)
    return ja
}

/** Copies the letters from the picture onto the sheet, with more contrast so colored lettering reads as well as black. */
private fun Bitmap.drawSheet(sheet: TextSheet, page: Bitmap) {
    val canvas = Canvas(page)
    canvas.drawColor(Color.WHITE)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    val c = 1.6f
    val shift = 255 * (1 - c)
    paint.colorFilter = ColorMatrixColorFilter(
        ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, shift, 0f, c, 0f, 0f, shift, 0f, 0f, c, 0f, shift, 0f, 0f, 0f, 1f, 0f)),
    )
    for (letter in sheet.letters) {
        val from = letter.from
        val zoom = (TextSheet.CELL - 4f) / maxOf(from.width, from.height).coerceAtLeast(1)
        val halfWidth = from.width * zoom / 2
        val halfHeight = from.height * zoom / 2
        canvas.save()
        canvas.translate(letter.x + TextSheet.CELL / 2f, letter.y + TextSheet.CELL / 2f)
        if (letter.turn) canvas.rotate(-90f)
        canvas.drawBitmap(
            this,
            Rect(from.left, from.top, from.right, from.bottom),
            RectF(-halfWidth, -halfHeight, halfWidth, halfHeight),
            paint,
        )
        canvas.restore()
    }
}

private fun PixelBox.times(k: Int) = PixelBox(left * k, top * k, right * k, bottom * k)

// Single strokes the reader sees in plain drawing lines.
private const val STROKES = "ノ一ーくへしハ八二三ニイトリソンつの人入十口ロ丶｜l"

/** True when [text] is a believable reading of a speech of [letters] letters; [sure] when the reader saw text there before. */
private fun believable(text: String, letters: Int, sure: Boolean): Boolean {
    if (text.length < letters * 0.6f || text.length > letters * 1.6f + 1) return false
    if (sure) return text.any { it.isComicLetter() }
    val real = text.count { it.isComicLetter() && it !in STROKES }
    return real >= 2 || (real == 1 && text.any { it in "!?！？…‥" })
}

actual suspend fun readPictureText(bytes: ByteArray): List<PictureTextBlock> = withContext(Dispatchers.Default) {
    val bitmap = decode(bytes) ?: error("couldn't open the picture")
    try {
        val (found, isKorean) = readLines(bitmap)
        // Pictures without any text at all are left alone.
        if (found.isEmpty()) return@withContext emptyList()
        val lines = found.map { it.toPiece() }
        val bubbles = bitmap.bubbles(lines)
        val groups = mutableListOf<TextGroup>()
        val done = mutableSetOf<Int>()
        if (!isKorean) {
            // Vertical text in bubbles is measured in the picture itself, bubble by bubble, column by column.
            val scale = bubbles.map.scale
            val candidates = bubbles.areas + bubbles.unread
            val speeches = candidates.keys.flatMap { id ->
                val seen = lines.filterIndexed { i, _ -> bubbles.bubbleOf[i] == id }.map { minOf(it.box.width, it.box.height) }.sorted()
                bubbles.map.readArea(id, bubbles.everyArea[id - 1].first, seen.getOrNull(seen.size / 2)?.div(scale)).orEmpty()
            }
            val texts = bitmap.readSpeeches(speeches, scale)
            for ((id, members) in speeches.indices.groupBy { speeches[it].area }) {
                val sure = id in bubbles.areas
                val good = members.filter { believable(texts[it], speeches[it].length, sure) }
                // When most of a bubble can't be made out this way, the first reading is used for it instead.
                if (good.isEmpty() || (sure && good.sumOf { speeches[it].length } * 2 < members.sumOf { speeches[it].length })) continue
                done += id
                val area = candidates.getValue(id)
                val spoken = good.filterNot { isWatermark(texts[it]) }
                groups += spoken.map { i ->
                    val speech = speeches[i]
                    val box = speech.box.times(scale)
                    val pad = speech.letter * scale / 3
                    val roomy = PixelBox(
                        area.left + area.width / 14,
                        area.top + area.height / 14,
                        area.right - area.width / 14,
                        area.bottom - area.height / 14,
                    )
                    TextGroup(texts[i], if (members.size == 1) roomy.union(box) else box.grow(pad).within(area), speech.ink)
                }
            }
        }
        // Everything else (horizontal text, text on the drawing itself) keeps the reader's own lines.
        val rest = lines.indices.filter { bubbles.bubbleOf[it] !in done }
        groups += layOutPage(
            rest.map { lines[it] },
            Bubbles(
                IntArray(rest.size) { bubbles.bubbleOf[rest[it]] },
                IntArray(rest.size) { bubbles.areaOf[rest[it]] },
                bubbles.areas,
                emptyMap(),
                bubbles.map,
                bubbles.everyArea,
            ),
            isKorean,
        )
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        readingOrder(groups).map { (text, box, ink) ->
            PictureTextBlock(
                text = text,
                left = (box.left / w).coerceIn(0f, 1f),
                top = (box.top / h).coerceIn(0f, 1f),
                right = (box.right / w).coerceIn(0f, 1f),
                bottom = (box.bottom / h).coerceIn(0f, 1f),
                ink = ink?.name,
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
        if (!isKorean) {
            // The same picture-based reading as for whole pages, on every white area in the selection.
            val pieces = found.map { it.toPiece() }
            val bubbles = area.bubbles(pieces)
            val total = bubbles.map.width * bubbles.map.height
            val speeches = bubbles.everyArea.withIndex().filter { (_, a) -> a.second > total / 12 }
                .flatMap { (i, a) -> bubbles.map.readArea(i + 1, a.first, null).orEmpty() }
            val texts = area.readSpeeches(speeches, bubbles.map.scale)
            val groups = speeches.indices.filter { believable(texts[it], speeches[it].length, sure = true) }
                .map { TextGroup(texts[it], speeches[it].box.times(bubbles.map.scale)) }
            val seen = pieces.sumOf { it.text.length }
            if (groups.isNotEmpty() && groups.sumOf { it.text.length } * 2 >= seen) {
                area.recycle()
                return@withContext readingOrder(groups).joinToString("\n") { it.text }
            }
        }
        area.recycle()
        // Several speeches in one box are kept on lines of their own.
        readingOrder(splitSpeech(found.map { it.toPiece() }, isKorean)).joinToString("\n") { it.text }
    } finally {
        bitmap.recycle()
    }
}
