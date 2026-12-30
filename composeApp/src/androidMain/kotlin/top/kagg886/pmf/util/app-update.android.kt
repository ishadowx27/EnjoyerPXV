package top.kagg886.pmf.util

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import okio.Path
import top.kagg886.pmf.PMFApplication

actual fun canInstallUpdates(): Boolean {
    val app = PMFApplication.getApp()
    return Build.VERSION.SDK_INT < Build.VERSION_CODES.O || app.packageManager.canRequestPackageInstalls()
}

actual fun openInstallPermissionSettings() {
    val app = PMFApplication.getApp()
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
    } else {
        Intent(Settings.ACTION_SECURITY_SETTINGS)
    }
    app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

actual fun installUpdate(apk: Path) {
    val app = PMFApplication.getApp()
    val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", apk.toFile())
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    app.startActivity(intent)
}

actual val is64BitDevice: Boolean get() = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()
