package top.kagg886.pmf.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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

actual suspend fun readPictureText(bytes: ByteArray): List<PictureTextBlock> = withContext(Dispatchers.Default) {
    val bitmap = decode(bytes) ?: error("couldn't open the picture")
    try {
        val image = InputImage.fromBitmap(bitmap, 0)
        // Read with each language's reader and keep the one that found the most of its own writing.
        val ja = japanese.process(image).await()
        val ko = korean.process(image).await()
        val best = when {
            ko.score { it.isHangul() } > ja.score { it.isKana() || it.isHan() } / 2 -> ko
            ja.score { it.isKana() } >= 2 -> ja
            else -> chinese.process(image).await().takeIf { it.score { c -> c.isHan() } > ja.score { c -> c.isHan() } } ?: ja
        }
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val spaced = best === ko
        best.textBlocks.mapNotNull { block ->
            val box = block.boundingBox ?: return@mapNotNull null
            // Lines of a bubble become one sentence (Korean keeps spaces between lines).
            val text = block.lines.joinToString(if (spaced) " " else "") { it.text.trim() }.trim()
            val hasAsian = text.any { it.isKana() || it.isHan() || it.isHangul() }
            if (!hasAsian) return@mapNotNull null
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
