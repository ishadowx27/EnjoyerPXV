package top.kagg886.pmf.util

import kotlin.math.abs

/** A rectangle in picture pixels. */
data class PixelBox(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left
    val height get() = bottom - top
    val centerX get() = (left + right) / 2
    val centerY get() = (top + bottom) / 2

    fun union(o: PixelBox) = PixelBox(minOf(left, o.left), minOf(top, o.top), maxOf(right, o.right), maxOf(bottom, o.bottom))

    fun grow(by: Int) = PixelBox(left - by, top - by, right + by, bottom + by)

    /** The part inside [o]; stays as it is when they don't touch. */
    fun within(o: PixelBox): PixelBox {
        val b = PixelBox(maxOf(left, o.left), maxOf(top, o.top), minOf(right, o.right), minOf(bottom, o.bottom))
        return if (b.width > 0 && b.height > 0) b else this
    }
}

/** A piece of text the reader found: a column or row, part of one, or a single letter. */
data class TextPiece(val text: String, val box: PixelBox)

/** One speaker's text: a whole bubble, or one lobe of bubbles drawn joined together. */
data class TextGroup(val text: String, val box: PixelBox, val ink: Ink? = null)

private fun List<Int>.median() = sorted()[size / 2]

private fun boxAround(pieces: List<TextPiece>) = pieces.map { it.box }.reduce(PixelBox::union)

/** Size of one letter: the usual narrow side of the pieces. */
private fun letterSize(pieces: List<TextPiece>) = pieces.map { minOf(it.box.width, it.box.height) }.median().coerceAtLeast(6)

/** Distance between two ranges; below zero when they overlap. */
private fun gap(aStart: Int, aEnd: Int, bStart: Int, bEnd: Int) = maxOf(aStart, bStart) - minOf(aEnd, bEnd)

private fun clusters(count: Int, linked: (Int, Int) -> Boolean): List<List<Int>> {
    val parent = IntArray(count) { it }
    fun root(i: Int): Int {
        var x = i
        while (parent[x] != x) x = parent[x]
        return x
    }
    for (i in 0 until count) {
        for (j in i + 1 until count) if (linked(i, j)) parent[root(i)] = root(j)
    }
    return (0 until count).groupBy { root(it) }.values.toList()
}

/** True for vertical text: tall columns, or single letters that sit closer to the one below than to the one beside. */
private fun isVertical(pieces: List<TextPiece>): Boolean {
    val long = pieces.filter { it.text.length > 1 }
    val tall = long.count { it.box.height > it.box.width * 1.2f }
    val wide = long.count { it.box.width > it.box.height * 1.2f }
    if (tall != wide) return tall > wide
    var below = 0
    var beside = 0
    for (p in pieces) {
        val a = p.box
        val others = pieces.filter { it !== p }.map { it.box }
        val down = others.filter { it.centerY > a.centerY && abs(it.centerX - a.centerX) < a.width / 2 }
            .minOfOrNull { it.top - a.bottom }
        val side = others.filter { it.centerX > a.centerX && abs(it.centerY - a.centerY) < a.height / 2 }
            .minOfOrNull { it.left - a.right }
        if ((down ?: Int.MAX_VALUE) < (side ?: Int.MAX_VALUE)) {
            below++
        } else if (side != null) {
            beside++
        }
    }
    if (below != beside) return below > beside
    val all = boxAround(pieces)
    return all.height >= all.width
}

/**
 * Splits text into separate speech pieces, each in reading order. Bubbles that touch are often drawn as one white
 * shape with no line between them, so the shape alone can't tell them apart. The lettering can: columns of one
 * speech start at the same height and sit evenly close together, while the next bubble's columns start higher or
 * lower and stand a little further off.
 */
fun splitSpeech(pieces: List<TextPiece>, spaced: Boolean): List<TextGroup> {
    if (pieces.isEmpty()) return emptyList()
    val groups = if (isVertical(pieces)) splitColumns(pieces) else splitRows(pieces)
    return groups.map { group -> TextGroup(group.joinToString(if (spaced) " " else "") { it.text }, boxAround(group)) }
}

private fun splitColumns(pieces: List<TextPiece>): List<List<TextPiece>> {
    val letter = letterSize(pieces)
    // Letters and part-columns standing on top of each other form one column.
    val columns = clusters(pieces.size) { i, j ->
        val a = pieces[i].box
        val b = pieces[j].box
        abs(a.centerX - b.centerX) < letter * 0.45f && gap(a.top, a.bottom, b.top, b.bottom) < letter * 1.6f
    }.map { ids ->
        val parts = ids.map { pieces[it] }.sortedBy { it.box.top }
        TextPiece(parts.joinToString("") { it.text }, boxAround(parts))
    }
    val usual = columns.map { it.box.width }.median()
    // Furigana: a thin column hugging the right side of a normal one.
    val main = columns.filterNot { c ->
        c.box.width < usual * 0.62f && columns.any { o ->
            o !== c && o.box.width >= usual * 0.62f &&
                c.box.left - o.box.right in -(letter / 2)..(letter * 0.6f).toInt() &&
                gap(c.box.top, c.box.bottom, o.box.top, o.box.bottom) < 0
        }
    }
    // The tightest spacing between neighboring columns is the spacing inside one speech.
    val near = main.flatMap { a -> main.filter { it !== a }.map { b -> gap(a.box.left, a.box.right, b.box.left, b.box.right) } }
        .filter { it in -(letter / 2)..(letter * 1.3f).toInt() }
    val tight = near.minOrNull() ?: 0
    return clusters(main.size) { i, j ->
        val a = main[i].box
        val b = main[j].box
        val between = gap(a.left, a.right, b.left, b.right)
        val offset = abs(a.top - b.top)
        when {
            between > letter * 1.3f || between < -letter / 2 -> false
            gap(a.top, a.bottom, b.top, b.bottom) > letter * 0.5f -> false
            offset > letter * 2f -> false
            offset > letter * 1.1f && between > minOf(tight + letter * 0.3f, letter * 0.6f) -> false
            else -> true
        }
    }.map { ids -> ids.map { main[it] }.sortedByDescending { it.box.centerX } }
}

private fun splitRows(pieces: List<TextPiece>): List<List<TextPiece>> {
    val letter = letterSize(pieces)
    // Parts of one line, side by side.
    val rows = clusters(pieces.size) { i, j ->
        val a = pieces[i].box
        val b = pieces[j].box
        abs(a.centerY - b.centerY) < letter * 0.45f && gap(a.left, a.right, b.left, b.right) < letter * 1.2f
    }.map { ids ->
        val parts = ids.map { pieces[it] }.sortedBy { it.box.left }
        TextPiece(parts.joinToString("") { it.text }, boxAround(parts))
    }
    val usual = rows.map { it.box.height }.median()
    // Furigana: a flat row just above a normal one.
    val main = rows.filterNot { r ->
        r.box.height < usual * 0.62f && rows.any { o ->
            o !== r && o.box.height >= usual * 0.62f &&
                o.box.top - r.box.bottom in -(letter / 2)..(letter * 0.6f).toInt() &&
                gap(r.box.left, r.box.right, o.box.left, o.box.right) < 0
        }
    }
    return clusters(main.size) { i, j ->
        val a = main[i].box
        val b = main[j].box
        gap(a.left, a.right, b.left, b.right) < 0 && gap(a.top, a.bottom, b.top, b.bottom) < letter * 0.9f
    }.map { ids -> ids.map { main[it] }.sortedBy { it.box.top } }
}

/** What [findBubbles] found; areas are in whole-picture pixels. */
class Bubbles(
    /** For each piece of text, the bubble it's in (0: none). */
    val bubbleOf: IntArray,
    /** For each piece of text, the white area around it even when that isn't a bubble (0: none). */
    val areaOf: IntArray,
    val areas: Map<Int, PixelBox>,
    /** Closed white shapes with something drawn inside but no text read yet: worth a closer look. */
    val unread: Map<Int, PixelBox>,
    val map: InkMap,
    /** Bounds of every white area (its id is the place in the list plus one), in map pixels, and its size. */
    val everyArea: List<Pair<PixelBox, Int>>,
)

/**
 * Finds speech bubbles: white areas closed in by an outline. [pixels] is the picture ([sw] by [sh], ARGB), possibly
 * shrunk [scale] times; text boxes and results are in full-size pixels.
 */
fun findBubbles(pixels: IntArray, sw: Int, sh: Int, scale: Int, lines: List<TextPiece>): Bubbles {
    // 0: not looked at yet, -1: dark (ink), above 0: the white area it belongs to.
    val label = IntArray(sw * sh)
    for (i in pixels.indices) {
        val c = pixels[i]
        val lum = (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
        if (lum < 200) label[i] = -1
    }
    val small = ArrayList<PixelBox>()
    val sizes = ArrayList<Int>()
    val edges = HashSet<Int>()
    val stack = IntArray(sw * sh)
    fun fill(seed: Int): Int {
        if (label[seed] != 0) return label[seed]
        val id = small.size + 1
        var top = 0
        stack[top++] = seed
        label[seed] = id
        var count = 0
        var minX = sw
        var minY = sh
        var maxX = 0
        var maxY = 0
        fun visit(p: Int) {
            if (label[p] == 0) {
                label[p] = id
                stack[top++] = p
            }
        }
        while (top > 0) {
            val p = stack[--top]
            val x = p % sw
            val y = p / sw
            count++
            minX = minOf(minX, x)
            maxX = maxOf(maxX, x)
            minY = minOf(minY, y)
            maxY = maxOf(maxY, y)
            if (x == 0 || y == 0 || x == sw - 1 || y == sh - 1) edges += id
            if (x > 0) visit(p - 1)
            if (x < sw - 1) visit(p + 1)
            if (y > 0) visit(p - sw)
            if (y < sh - 1) visit(p + sw)
        }
        small += PixelBox(minX, minY, maxX + 1, maxY + 1)
        sizes += count
        return id
    }

    // Look around each piece of text (just outside its letters) for the white area it sits in.
    val areaOf = IntArray(lines.size)
    for ((index, line) in lines.withIndex()) {
        val b = line.box
        val votes = HashMap<Int, Int>()
        fun look(px: Int, py: Int) {
            val i = (py / scale).coerceIn(0, sh - 1) * sw + (px / scale).coerceIn(0, sw - 1)
            if (label[i] != -1) fill(i).let { votes[it] = (votes[it] ?: 0) + 1 }
        }
        // The gaps between the letters count as well as the space around them.
        for (row in -1..13) {
            for (col in -1..13) look(b.left + col * b.width / 12, b.top + row * b.height / 12)
        }
        // Holes inside letters (like in 口) are white areas too, but far too small to hold the text.
        val needed = (b.width / scale) * (b.height / scale) / 2
        areaOf[index] = votes.filter { sizes[it.key - 1] >= needed && it.value >= 15 }.maxByOrNull { it.value }?.key ?: 0
    }

    // A letter touching the outline may see no white around it, or only a pocket between itself and the outline: it
    // goes with the letters it lines up with.
    for (i in lines.indices.filter { i -> areaOf[i] == 0 || areaOf.count { it == areaOf[i] } == 1 }) {
        val b = lines[i].box
        val mate = lines.indices.filter { j -> areaOf[j] > 0 && areaOf.count { it == areaOf[j] } > 1 }.firstOrNull {
            val o = lines[it].box
            val stacked = abs(o.centerX - b.centerX) < b.width / 2 && gap(o.top, o.bottom, b.top, b.bottom) < b.width / 2
            val inRow = abs(o.centerY - b.centerY) < b.height / 2 && gap(o.left, o.right, b.left, b.right) < b.height / 2
            stacked || inRow
        }
        if (mate != null) areaOf[i] = areaOf[mate]
    }

    // A white area is a bubble when it isn't huge and its text fills a fair part of it (a white background with a
    // little text isn't one). One running off the picture's edge has to be smaller still.
    val total = sw * sh
    val areas = HashMap<Int, PixelBox>()
    for (id in areaOf.toSet()) {
        if (id <= 0) continue
        if (sizes[id - 1] > total / (if (id in edges) 12 else 5)) continue
        val a = small[id - 1]
        val area = PixelBox(a.left * scale, a.top * scale, a.right * scale, a.bottom * scale)
        val text = boxAround(lines.filterIndexed { i, _ -> areaOf[i] == id })
        if (text.width.toLong() * text.height * 14 < area.width.toLong() * area.height) continue
        areas[id] = area
    }

    // Small closed shapes nobody read: short lines like "…!?" are easily missed on a full page.
    val read = areaOf.toSet()
    val unread = HashMap<Int, PixelBox>()
    for (y in 2 until sh step 5) {
        for (x in 2 until sw step 5) {
            val i = y * sw + x
            if (label[i] != 0) continue
            val id = fill(i)
            val a = small[id - 1]
            if (id in read || id in edges || sizes[id - 1] < total / 1500 || sizes[id - 1] > total / 8) continue
            if (minOf(a.width, a.height) < 24 || sizes[id - 1] < a.width * a.height * 0.5f) continue
            // Something has to be written in its middle.
            var ink = 0
            var seen = 0
            for (yy in a.top + a.height / 5 until a.bottom - a.height / 5) {
                for (xx in a.left + a.width / 5 until a.right - a.width / 5) {
                    seen++
                    if (label[yy * sw + xx] == -1) ink++
                }
            }
            if (seen == 0 || ink * 100 !in seen * 2..seen * 45) continue
            unread[id] = PixelBox(a.left * scale, a.top * scale, a.right * scale, a.bottom * scale)
        }
    }
    return Bubbles(
        IntArray(lines.size) { if (areaOf[it] in areas) areaOf[it] else 0 },
        areaOf,
        areas,
        unread.entries.sortedByDescending { it.value.width * it.value.height }.take(12).associate { it.key to it.value },
        InkMap(pixels, label, sw, sh, scale),
        small.zip(sizes),
    )
}

/** Puts a page's text into separate speech pieces with their boxes, in manga reading order. */
fun layOutPage(lines: List<TextPiece>, bubbles: Bubbles, spaced: Boolean): List<TextGroup> {
    val groups = mutableListOf<TextGroup>()
    for ((id, members) in lines.indices.filter { bubbles.bubbleOf[it] > 0 }.groupBy { bubbles.bubbleOf[it] }) {
        val area = bubbles.areas.getValue(id)
        // Watermarks printed across a bubble don't belong to what's said in it.
        val inBubble = members.map { lines[it] }
        val speech = inBubble.filterNot { isWatermark(it.text) }
        val parts = splitSpeech(speech, spaced)
        if (parts.size == 1) {
            // One speech: the box covers the bubble's inside, so the English has room.
            val inside = PixelBox(
                area.left + area.width / 14,
                area.top + area.height / 14,
                area.right - area.width / 14,
                area.bottom - area.height / 14,
            )
            groups += TextGroup(parts[0].text, inside.union(parts[0].box))
        } else {
            val pad = letterSize(speech.ifEmpty { inBubble }) / 3
            groups += parts.map { TextGroup(it.text, it.box.grow(pad).within(area)) }
        }
    }
    // Text outside bubbles: each white area on its own, so neighbors never mix.
    for (members in lines.indices.filter { bubbles.bubbleOf[it] == 0 }.groupBy { bubbles.areaOf[it] }.values) {
        groups += splitSpeech(members.map { lines[it] }, spaced)
    }
    return readingOrder(groups)
}

/** Top to bottom; groups side by side at about the same height go right to left. */
fun readingOrder(groups: List<TextGroup>): List<TextGroup> {
    val left = groups.sortedBy { it.box.top }.toMutableList()
    val ordered = mutableListOf<TextGroup>()
    while (left.isNotEmpty()) {
        val first = left.first()
        val row = left.filter { it.box.top < first.box.top + first.box.height / 2 }.sortedByDescending { it.box.right }
        ordered += row
        left.removeAll(row)
    }
    return ordered
}

/**
 * The space the English may use for the box at [index]: vertical Japanese leaves tall, thin boxes where English would
 * be tiny, so the box is widened as far as its neighbors and the picture's edges ([width]) allow.
 */
fun roomForEnglish(boxes: List<PixelBox>, index: Int, width: Int): PixelBox {
    val b = boxes[index]
    val want = (b.height * 0.8f).toInt() - b.width
    if (want <= 0) return b
    val beside = boxes.filterIndexed { i, o -> i != index && gap(b.top, b.bottom, o.top, o.bottom) < 0 }
    val minLeft = beside.filter { it.centerX < b.centerX }.maxOfOrNull { it.right } ?: 0
    val maxRight = beside.filter { it.centerX >= b.centerX }.minOfOrNull { it.left } ?: width
    val freeLeft = (b.left - minLeft).coerceAtLeast(0)
    val freeRight = (maxRight - b.right).coerceAtLeast(0)
    var toLeft = minOf(want / 2, freeLeft)
    val toRight = minOf(want - toLeft, freeRight)
    toLeft = minOf(want - toRight, freeLeft)
    return PixelBox(b.left - toLeft, b.top, b.right + toRight, b.bottom)
}
