package top.kagg886.pmf.util

actual suspend fun readPictureText(bytes: ByteArray): List<PictureTextBlock> = emptyList()

actual suspend fun readTextInArea(bytes: ByteArray, left: Float, top: Float, right: Float, bottom: Float): String = ""
