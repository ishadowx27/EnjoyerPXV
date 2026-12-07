package top.kagg886.pmf.util

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

// Google ML Kit, on the phone: the language is detected, its pack (about 30 MB) is downloaded once, then
// translating works offline.
actual suspend fun translateToEnglish(text: String): String? {
    if (text.isBlank()) return text
    val language = LanguageIdentification.getClient().identifyLanguage(text).await()
    if (language == "und" || language == "en") return text
    val source = TranslateLanguage.fromLanguageTag(language.substringBefore('-')) ?: return null
    val translator = Translation.getClient(
        TranslatorOptions.Builder()
            .setSourceLanguage(source)
            .setTargetLanguage(TranslateLanguage.ENGLISH)
            .build(),
    )
    return try {
        translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
        translator.translate(text).await()
    } finally {
        translator.close()
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}
