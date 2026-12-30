package top.kagg886.pmf.util

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import co.touchlab.kermit.Logger
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import top.kagg886.filepicker.FilePicker
import top.kagg886.filepicker.openFolderPicker
import top.kagg886.filepicker.requestPermission
import top.kagg886.pmf.PMFApplication
import top.kagg886.pmf.server.ServerAddress
import top.kagg886.pmf.server.ServerFileSystem
import top.kagg886.pmf.server.ServerType
import top.kagg886.pmf.server.browseServer as browse
import top.kagg886.pmf.server.checkServerFolder as check
import top.kagg886.pmf.server.makeServerFolder as make

actual val serversSupported = true

private fun SavedServer.address() = ServerAddress(ServerType.valueOf(kind.name), host, port, user, openPassword(sealedPassword), hostKey)

actual suspend fun browseServer(server: SavedServer, path: String?): ServerFolders = withContext(Dispatchers.IO) {
    browse(server.address(), path).let { ServerFolders(it.path, it.folders, it.hostKey) }
}

actual suspend fun makeServerFolder(server: SavedServer, path: String) = withContext(Dispatchers.IO) { make(server.address(), path) }

actual suspend fun checkServerFolder(server: SavedServer, path: String) = withContext(Dispatchers.IO) { check(server.address(), path) }

actual fun serverFileSystem(server: SavedServer, path: String): FileSystem = ServerFileSystem(server.address(), path, PMFApplication.getApp().cacheDir.resolve("servers"))

private const val KEY = "server_passwords"
private const val CIPHER = "AES/GCM/NoPadding"
private const val IV_BYTES = 12

/** A key made and kept by Android's own key store; the app can use it but nobody can copy it off the phone. */
private fun key(): SecretKey {
    val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    (store.getKey(KEY, null) as? SecretKey)?.let { return it }
    return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
        init(
            KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
    }.generateKey()
}

actual fun sealPassword(password: String): String {
    if (password.isEmpty()) return ""
    val cipher = Cipher.getInstance(CIPHER).apply { init(Cipher.ENCRYPT_MODE, key()) }
    return Base64.encodeToString(cipher.iv + cipher.doFinal(password.encodeToByteArray()), Base64.NO_WRAP)
}

actual fun openPassword(sealed: String): String {
    if (sealed.isEmpty()) return ""
    return runCatching {
        val bytes = Base64.decode(sealed, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(CIPHER).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV_BYTES)) }
        cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString()
    }.onFailure { Logger.withTag("SavedServers").w(it) { "a server password can't be read any more" } }.getOrDefault("")
}

private const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
private const val ANDROID_17 = 37

actual val localNetworkAllowed: Boolean
    get() = Build.VERSION.SDK_INT < ANDROID_17 ||
        PMFApplication.getApp().checkSelfPermission(LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED

actual suspend fun askForLocalNetwork(): Boolean = localNetworkAllowed || FilePicker.requestPermission(LOCAL_NETWORK)

actual fun openAppSettings() {
    val app = PMFApplication.getApp()
    val page = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))
    app.startActivity(page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

actual val otherFolderApps: Boolean
    get() = PMFApplication.getApp().packageManager.queryIntentActivities(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 0).size > 1

actual suspend fun pickFolderWithOtherApp(): String? = FilePicker.openFolderPicker(otherApps = true)?.toString()
