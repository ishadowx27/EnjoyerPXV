package top.kagg886.pmf.util

import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Reads the layout of vertical comic text from the picture itself. Text readers are made for horizontal lines: their
 * boxes around vertical columns are loose, and they often read across columns. So the letters' ink is measured here,
 * put into columns and speeches, and then laid out again as ordinary horizontal lines for the text reader.
 */

/** The color of a speech's lettering: null for black and gray, otherwise its hue (0 to 359). */
data class Ink(val hue: Int?) {
    /** True when the two are plainly different colors, which in comics means different speakers. */
    fun differs(o: Ink): Boolean {
        if (hue == null || o.hue == null) return hue != o.hue
        val d = abs(hue - o.hue)
        return minOf(d, 360 - d) > 45
    }

    val name
        get() = when (hue) {
            null -> "black"
            in 0..14, in 350..359 -> "red"
            in 15..69 -> "orange"
            in 70..169 -> "green"
            in 170..259 -> "blue"
            in 260..289 -> "purple"
            else -> "pink"
        }
}

/** One letter's place in a column; [turn] marks long dashes and dots, which lie on their side in vertical text. */
data class InkLetter(val box: PixelBox, val turn: Boolean)

data class InkColumn(val box: PixelBox, val letters: List<InkLetter>, val ink: Ink)

/** One speaker's text inside the white area [area]: its columns from right to left. */
class InkSpeech(val area: Int, val columns: List<InkColumn>, val letter: Int) {
    val box = columns.map { it.box }.reduce(PixelBox::union)
    val ink = columns.maxBy { it.letters.size }.ink
    val length = columns.sumOf { it.letters.size }
}

/** The picture (shrunk [scale] times) with every pixel marked: -1 for ink, otherwise the white area it's part of. */
class InkMap(val pixels: IntArray, val label: IntArray, val width: Int, val height: Int, val scale: Int)

private class Blot(var left: Int, var top: Int, var right: Int, var bottom: Int, var size: Int, val id: Int) {
    val width get() = right - left
    val height get() = bottom - top
    val box get() = PixelBox(left, top, right, bottom)
}

/**
 * Splits the vertical text inside white area [id] (bounds [area], in map pixels) into speeches. Returns null when there's
 * no text in it or it's horizontal. [hint] is the letter size the text reader saw, if any. Results are in map pixels.
 */
fun InkMap.readArea(id: Int, area: PixelBox, hint: Int?): List<InkSpeech>? {
    val w = area.width
    val h = area.height
    if (w < 12 || h < 12) return null
    // How far the area reaches in every column of pixels; joined bubbles are pinched in where they meet.
    val reachTop = IntArray(w) { Int.MAX_VALUE }
    val reachBottom = IntArray(w) { -1 }
    val reachLeft = IntArray(h) { Int.MAX_VALUE }
    val reachRight = IntArray(h) { -1 }
    for (y in 0 until h) {
        for (x in 0 until w) {
            if (label[(area.top + y) * width + area.left + x] != id) continue
            reachTop[x] = minOf(reachTop[x], y)
            reachBottom[x] = maxOf(reachBottom[x], y)
            reachLeft[y] = minOf(reachLeft[y], x)
            reachRight[y] = maxOf(reachRight[y], x)
        }
    }

    // Connected blots of ink with white all around them: letters and parts of letters.
    val owner = IntArray(w * h)
    val stack = IntArray(w * h)
    val blots = ArrayList<Blot>()
    for (start in 0 until w * h) {
        if (owner[start] != 0 || label[(area.top + start / w) * width + area.left + start % w] != -1) continue
        val b = Blot(w, h, 0, 0, 0, blots.size + 1)
        var n = 0
        stack[n++] = start
        owner[start] = b.id
        while (n > 0) {
            val p = stack[--n]
            val x = p % w
            val y = p / w
            b.size++
            b.left = minOf(b.left, x)
            b.right = maxOf(b.right, x + 1)
            b.top = minOf(b.top, y)
            b.bottom = maxOf(b.bottom, y + 1)
            for (yy in maxOf(0, y - 1)..minOf(h - 1, y + 1)) {
                for (xx in maxOf(0, x - 1)..minOf(w - 1, x + 1)) {
                    val q = yy * w + xx
                    if (owner[q] == 0 && label[(area.top + yy) * width + area.left + xx] == -1) {
                        owner[q] = b.id
                        stack[n++] = q
                    }
                }
            }
        }
        blots += b
    }
    val inside = blots.filter { b ->
        val cx = (b.left + b.right) / 2
        val cy = (b.top + b.bottom) / 2
        b.size >= 3 && b.left > 0 && b.top > 0 && b.right < w && b.bottom < h &&
            reachTop[cx] < b.top && reachBottom[cx] >= b.bottom && reachLeft[cy] < b.left && reachRight[cy] >= b.right
    }
    if (inside.isEmpty()) return null
    // Whole letters are the bigger blots; the reader's own measure helps when a bubble has only a few.
    val sizes = inside.map { maxOf(it.width, it.height) }.filter { it >= 6 && it < minOf(w, h) }.sorted()
    if (sizes.isEmpty()) return null
    var letter = (sizes[(sizes.size * 4 / 5).coerceAtMost(sizes.lastIndex)] * 1.05f).roundToInt().coerceAtLeast(8)
    if (hint != null && (inside.size < 6 || letter > hint * 1.6f || letter < hint * 0.6f)) letter = hint.coerceAtLeast(8)
    val marks = inside.filter { it.width <= letter * 1.6f && it.height <= letter * 1.9f }
    if (marks.isEmpty() || isHorizontal(marks.map { it.box }, letter)) return null

    if (letter > minOf(width, height) / 7) return null
    var strips = cutColumns(marks, letter).map { dropSqueezedFurigana(it, letter) }
    // Furigana: a thin strip hugging the right side of a normal column.
    val usual = strips.map { s -> s.map { it.box }.reduce(PixelBox::union).width }.filter { it > letter / 2 }.sorted().let { it.getOrNull(it.size / 2) } ?: letter
    strips = strips.filterNot { s ->
        val a = s.map { it.box }.reduce(PixelBox::union)
        a.width < usual * 0.62f && strips.any { o ->
            val b = o.map { it.box }.reduce(PixelBox::union)
            o !== s && b.width > usual * 0.62f && a.left - b.right in -(letter / 3)..(letter * 0.3f).roundToInt() && a.top < b.bottom && b.top < a.bottom
        }
    }
    // Real text has something letter-sized in every column; stray lines in a drawing don't.
    strips = strips.filter { s -> s.maxOf { maxOf(it.width, it.height) } > letter * 0.35f }
    if (strips.isEmpty()) return null

    val boxes = strips.map { s -> trimmed(s, letter) { b, x -> (b.top until b.bottom).count { owner[it * w + x] == b.id } } }
    strips = strips.mapIndexed { i, s -> s.filter { (it.left + it.right) / 2 in boxes[i].left..boxes[i].right }.ifEmpty { s } }
    val inks = strips.map { s -> inkOf(s, owner, area, w) }
    val pairs = boxes.indices.flatMap { i -> boxes.indices.filter { it > i }.map { i to it } }
    fun between(a: PixelBox, b: PixelBox) = maxOf(a.left, b.left) - minOf(a.right, b.right)
    fun beside(a: PixelBox, b: PixelBox) = minOf(a.bottom, b.bottom) - maxOf(a.top, b.top) > letter * 0.3f
    val tight = pairs.filter { (i, j) -> beside(boxes[i], boxes[j]) }.map { (i, j) -> between(boxes[i], boxes[j]) }
        .filter { it in 0..letter }.minOrNull() ?: (letter / 3)

    val parent = IntArray(boxes.size) { it }
    fun root(i: Int): Int = if (parent[i] == i) i else root(parent[i])
    for ((i, j) in pairs) {
        val a = boxes[i]
        val b = boxes[j]
        val gap = between(a, b)
        val step = abs(a.top - b.top)
        val same = when {
            inks[i].differs(inks[j]) -> false

            !beside(a, b) || gap > letter * 1.5f || gap < -letter / 2 -> false

            // The next speech starts higher or lower, or stands further off than the columns inside one speech.
            step > letter * 1.6f -> false

            step > letter * 0.9f && gap > tight + letter * 0.25f -> false

            gap > letter * 0.8f && gap > tight * 2 && boxes.size > 2 -> false

            else -> {
                // Pinched in between the two columns: two bubbles joined together.
                val left = if (a.centerX < b.centerX) a else b
                val right = if (a.centerX < b.centerX) b else a
                fun reach(x: Int) = if (reachBottom[x] < 0) 0 else reachBottom[x] - reachTop[x]
                val sides = minOf(reach(left.centerX), reach(right.centerX))
                val middle = (left.centerX..right.centerX).minOf { reach(it) }
                sides - middle <= maxOf(letter * 0.8f, sides * 0.12f)
            }
        }
        if (same) parent[root(i)] = root(j)
    }
    return boxes.indices.groupBy { root(it) }.values.map { members ->
        val ordered = members.sortedByDescending { boxes[it].centerX }
        val pitch = pitchOf(ordered.map { strips[it] to boxes[it] }, letter)
        InkSpeech(
            id,
            ordered.map { i ->
                InkColumn(
                    boxes[i].moved(area),
                    letters(strips[i], boxes[i], pitch, letter) { b, y -> (b.left until b.right).count { owner[y * w + it] == b.id } }.map { InkLetter(it.box.moved(area), it.turn) },
                    inks[i],
                )
            },
            letter,
        )
    }
}

private fun PixelBox.moved(by: PixelBox) = PixelBox(left + by.left, top + by.top, right + by.left, bottom + by.top)

/** Empty stripes between the filled parts of a range. */
private fun stripes(boxes: List<PixelBox>, from: (PixelBox) -> Int, to: (PixelBox) -> Int): List<Int> {
    val gaps = ArrayList<Int>()
    var end = Int.MIN_VALUE
    for (b in boxes.sortedBy(from)) {
        if (end != Int.MIN_VALUE && from(b) > end) gaps += from(b) - end
        end = maxOf(end, to(b))
    }
    return gaps
}

/** Vertical text has its wider empty stripes between columns, horizontal text between rows. */
private fun isHorizontal(boxes: List<PixelBox>, letter: Int): Boolean {
    val all = boxes.reduce(PixelBox::union)
    if (all.width <= letter * 1.5f) return false
    if (all.height <= letter * 1.5f) return all.width > letter * 2.2f
    val upright = stripes(boxes, { it.left }, { it.right }).filter { it > letter * 0.12f }.sorted()
    val level = stripes(boxes, { it.top }, { it.bottom }).filter { it > letter * 0.12f }.sorted()
    if (level.isEmpty()) return false
    if (upright.isEmpty()) return level.size >= (all.height / letter) / 3
    return level[level.size / 2] > upright[upright.size / 2] * 1.25f
}

/** Cuts text into columns along its empty stripes, splitting stacked blocks first. */
private fun cutColumns(blots: List<Blot>, letter: Int): List<List<Blot>> {
    fun cut(part: List<Blot>, upright: Boolean, minGap: Float): List<List<Blot>> {
        val sorted = part.sortedBy { if (upright) it.left else it.top }
        val out = ArrayList<MutableList<Blot>>()
        var end = Int.MIN_VALUE
        for (b in sorted) {
            val start = if (upright) b.left else b.top
            if (out.isEmpty() || start - end >= minGap) out += mutableListOf(b) else out.last() += b
            end = maxOf(end, if (upright) b.right else b.bottom)
        }
        return out
    }
    fun split(part: List<Blot>, depth: Int): List<List<Blot>> {
        val box = part.map { it.box }.reduce(PixelBox::union)
        val narrow = box.width <= letter * 1.35f
        val rows = cut(part, upright = false, minGap = letter * if (narrow) 1.35f else 0.9f)
        if (rows.size > 1 && depth < 8) return rows.flatMap { split(it, depth + 1) }
        if (narrow) return listOf(part)
        val columns = joinHalves(cut(part, upright = true, minGap = maxOf(1.5f, letter * 0.1f)), letter)
        if (columns.size == 1 || depth >= 8) return columns
        return columns.flatMap { split(it, depth + 1) }
    }
    return split(blots, 0)
}

/** Furigana squeezed in between two columns can stick to either one: tiny letters along one side of a too-wide strip. */
private fun dropSqueezedFurigana(strip: List<Blot>, letter: Int): List<Blot> {
    val box = strip.map { it.box }.reduce(PixelBox::union)
    if (box.width <= letter * 1.12f) return strip
    fun tiny(b: Blot) = maxOf(b.width, b.height) <= letter * 0.55f
    val sides = listOf(
        strip.filter { tiny(it) && it.right <= box.left + letter * 0.5f },
        strip.filter { tiny(it) && it.left >= box.right - letter * 0.5f },
    )
    for (side in sides) {
        val rest = strip - side.toSet()
        if (side.size < 2 || rest.isEmpty()) continue
        val restBox = rest.map { it.box }.reduce(PixelBox::union)
        if (restBox.width <= letter * 1.1f && restBox.width < box.width - letter * 0.1f) return rest
    }
    return strip
}

/** The part of a too-wide column that holds the letters: the letter-wide stretch with the most ink. */
private fun trimmed(strip: List<Blot>, letter: Int, inkAt: (Blot, Int) -> Int): PixelBox {
    val box = strip.map { it.box }.reduce(PixelBox::union)
    val keep = (letter * 1.05f).roundToInt()
    if (box.width <= letter * 1.12f) return box
    val ink = IntArray(box.width)
    for (b in strip) for (x in b.left until b.right) ink[x - box.left] += inkAt(b, x)
    val start = (0..box.width - keep).maxBy { from -> (from until from + keep).sumOf { ink[it] } }
    return PixelBox(box.left + start, box.top, box.left + start + keep, box.bottom)
}

/** Letters like い or は have a gap of their own: thin neighbors that make up one letter's width belong together. */
private fun joinHalves(columns: List<List<Blot>>, letter: Int): List<List<Blot>> {
    val out = ArrayList<List<Blot>>()
    for (c in columns) {
        val last = out.lastOrNull()
        if (last != null) {
            val a = last.map { it.box }.reduce(PixelBox::union)
            val b = c.map { it.box }.reduce(PixelBox::union)
            val both = a.union(b)
            val short = minOf(a.height, b.height) <= letter * 1.3f && abs(a.height - b.height) <= letter * 0.8f
            if (short && minOf(a.width, b.width) < letter * 0.55f && both.width <= letter * 1.15f && a.top < b.bottom && b.top < a.bottom) {
                out[out.lastIndex] = last + c
                continue
            }
        }
        out += c
    }
    return out
}

/** The usual color of a column's ink, ignoring the blurred edges of the letters. */
private fun InkMap.inkOf(strip: List<Blot>, owner: IntArray, area: PixelBox, w: Int): Ink {
    val colors = ArrayList<Int>()
    for (b in strip) {
        for (y in b.top until b.bottom) {
            for (x in b.left until b.right) if (owner[y * w + x] == b.id) colors += pixels[(area.top + y) * width + area.left + x]
        }
    }
    fun light(c: Int) = ((c shr 16) and 0xFF) + ((c shr 8) and 0xFF) + (c and 0xFF)
    val core = colors.sortedBy { light(it) }.take((colors.size * 2 / 5).coerceAtLeast(1))
    val r = core.sumOf { (it shr 16) and 0xFF } / core.size
    val g = core.sumOf { (it shr 8) and 0xFF } / core.size
    val b = core.sumOf { it and 0xFF } / core.size
    val high = maxOf(r, g, b)
    val spread = high - minOf(r, g, b)
    if (spread < 70 || high < 100) return Ink(null)
    val hue = when (high) {
        r -> 60f * (g - b) / spread
        g -> 60f * (b - r) / spread + 120
        else -> 60f * (r - g) / spread + 240
    }
    return Ink(((hue + 360) % 360).toInt())
}

/** Finds the cuts between letters that fit an even spacing of [pitch] and cross as little ink as possible. */
private fun cells(strip: List<Blot>, box: PixelBox, pitch: Float, letter: Int): Pair<Float, List<Int>> {
    val h = box.height
    val ink = FloatArray(h + 1)
    // A cut through a blot costs by how much of the letter's width it crosses.
    for (b in strip) for (y in b.top + 1 until b.bottom) ink[y - box.top] += b.width.toFloat() / letter
    val best = FloatArray(h + 1) { Float.MAX_VALUE }
    val from = IntArray(h + 1)
    best[0] = 0f
    val short = (pitch * 0.55f).toInt().coerceAtLeast(2)
    val long = (pitch * 1.4f).toInt()
    for (y in 1..h) {
        for (size in (if (y == h) 1 else short)..long) {
            val s = y - size
            if (s < 0 || best[s] == Float.MAX_VALUE) continue
            val off = (size - pitch) / pitch
            // The last letter may be a small one, like 、 or っ.
            val cost = best[s] + (if (y == h && off < 0) off * off else off * off * 3) + (if (y == h) 0f else ink[y] * 1.5f)
            if (cost < best[y]) {
                best[y] = cost
                from[y] = s
            }
        }
    }
    if (best[h] == Float.MAX_VALUE) return Float.MAX_VALUE to listOf(0, h)
    val cuts = ArrayList<Int>()
    var y = h
    while (y > 0) {
        cuts += y
        y = from[y]
    }
    cuts += 0
    return best[h] to cuts.reversed()
}

private fun pitchOf(columns: List<Pair<List<Blot>, PixelBox>>, letter: Int): Float = (0..10).map { letter * (0.9f + it * 0.05f) }.minBy { p ->
    columns.sumOf { (strip, box) -> cells(strip, box, p, letter).first.coerceAtMost(1e6f).toDouble() }
}

private fun letters(strip: List<Blot>, box: PixelBox, pitch: Float, letter: Int, inkAt: (Blot, Int) -> Int): List<InkLetter> {
    val cuts = cells(strip, box, pitch, letter).second
    return cuts.zipWithNext().mapNotNull { (from, to) ->
        val top = box.top + from
        val bottom = box.top + to
        val parts = strip.filter { (it.top + it.bottom) / 2 in top until bottom }
        if (parts.isEmpty()) return@mapNotNull null
        val ink = parts.map { it.box }.reduce(PixelBox::union)
        val thin = ink.width < letter * 0.38f && ink.height > letter * 0.5f
        val dots = parts.size >= 2 && parts.all { it.width < letter * 0.3f && it.height < letter * 0.3f }
        // A blurry ! is one thin blot too, but it narrows above its dot; a dash is even all the way.
        val dash = parts.size == 1 && parts[0].let { b ->
            val rows = (b.top until b.bottom).map { inkAt(b, it) }
            val waist = rows.subList(rows.size * 55 / 100, rows.size * 90 / 100).minOrNull() ?: 0
            waist * 2 > rows.max()
        }
        InkLetter(PixelBox(box.left, top, box.right, bottom), thin && (dash || dots))
    }
}

/** One letter to copy from the picture ([from], full-size pixels) onto a sheet of horizontal lines. */
class SheetLetter(val from: PixelBox, val turn: Boolean, val x: Int, val y: Int)

/** Speeches laid out again as horizontal lines, [ROW] letters at most per line, for the text reader. */
class TextSheet(val width: Int, val height: Int, val letters: List<SheetLetter>, private val rows: List<Int>) {
    /** The speech whose line is at height [y] on the sheet. */
    fun speechAt(y: Int): Int? = rows.getOrNull((y - MARGIN / 2) / LINE)

    companion object {
        const val CELL = 48
        const val ROW = 18
        const val LINE = 100
        const val MARGIN = 48
        const val LINES = 12

        /** Lays out [speeches] (in map pixels, shrunk [scale] times) on as many sheets as needed. */
        fun layOut(speeches: List<InkSpeech>, scale: Int): List<TextSheet> {
            val lines = speeches.flatMapIndexed { i, s -> s.columns.flatMap { it.letters }.chunked(ROW).map { i to it } }
            return lines.chunked(LINES).map { page ->
                TextSheet(
                    MARGIN * 2 + CELL * page.maxOf { it.second.size },
                    MARGIN + LINE * page.size,
                    page.flatMapIndexed { row, (_, line) ->
                        line.mapIndexed { n, l ->
                            val b = l.box
                            SheetLetter(
                                PixelBox(b.left * scale, b.top * scale, b.right * scale, b.bottom * scale),
                                l.turn,
                                MARGIN + n * CELL,
                                MARGIN / 2 + row * LINE + (LINE - CELL) / 2,
                            )
                        }
                    },
                    page.map { it.first },
                )
            }
        }
    }
}
