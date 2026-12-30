package top.kagg886.pmf.util

import okio.FileSystem

// Server folders are only in the Android app.
private fun missing(): Nothing = throw UnsupportedOperationException("Server folders are only in the Android app")

actual val serversSupported = false
actual suspend fun browseServer(server: SavedServer, path: String?): ServerFolders = missing()
actual suspend fun makeServerFolder(server: SavedServer, path: String): Unit = missing()
actual suspend fun checkServerFolder(server: SavedServer, path: String): Unit = missing()
actual fun serverFileSystem(server: SavedServer, path: String): FileSystem = missing()
actual fun sealPassword(password: String): String = missing()
actual fun openPassword(sealed: String): String = missing()
actual val localNetworkAllowed = true
actual suspend fun askForLocalNetwork() = true
actual fun openAppSettings() = Unit
actual val otherFolderApps = false
actual suspend fun pickFolderWithOtherApp(): String? = null
