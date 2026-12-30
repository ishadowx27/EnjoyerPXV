package top.kagg886.pmf.util

import okio.Path

actual fun canInstallUpdates(): Boolean = false

actual fun openInstallPermissionSettings() = Unit

actual fun installUpdate(apk: Path) = Unit

actual val is64BitDevice: Boolean = true
