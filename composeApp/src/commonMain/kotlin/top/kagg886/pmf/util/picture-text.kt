package top.kagg886.pmf.util

/** A piece of text found in a picture. The box is given as fractions (0 to 1) of the picture's width and height. */
data class PictureTextBlock(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    /** Color of the lettering ("black", "pink", ...) when it could be told; in comics it often shows who is speaking. */
    val ink: String? = null,
)

/** Finds Japanese, Korean or Chinese text in a picture (empty when there is none, or on platforms without it). */
expect suspend fun readPictureText(bytes: ByteArray): List<PictureTextBlock>

/** Reads the text inside an area of the picture (fractions of its width and height), in reading order. */
expect suspend fun readTextInArea(bytes: ByteArray, left: Float, top: Float, right: Float, bottom: Float): String
