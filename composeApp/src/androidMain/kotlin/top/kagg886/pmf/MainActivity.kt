package top.kagg886.pmf

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.KeyEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import top.kagg886.filepicker.FilePicker
import top.kagg886.pmf.backend.EnjoyerConfig

class MainActivity : ComponentActivity() {
    private val flow = MutableSharedFlow<KeyEvent>()
    private val scope = CoroutineScope(Dispatchers.Main)

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        scope.launch {
            flow.emit(KeyEvent(event))
        }
        return super.dispatchKeyEvent(event)
    }

    private var lastBackAt = 0L

    /**
     * Versions before 3.0.7 used another app ID, so they stay installed next to this one with the same name and icon.
     * If that old copy is still there, offer to uninstall it.
     */
    private fun offerRemovingOldCopy() {
        val installed = runCatching { packageManager.getPackageInfo(OLD_COPY, 0) }.isSuccess
        if (!installed) return
        AlertDialog.Builder(this)
            .setTitle("Old EnjoyerPXV found")
            .setMessage(
                "An older copy of EnjoyerPXV (3.0.6 or earlier) is still installed. It has the same name and icon, " +
                    "so it's easy to open it by mistake. Remove it now?",
            )
            .setPositiveButton("Remove") { _, _ ->
                runCatching { startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$OLD_COPY"))) }
            }
            .setNegativeButton("Not now", null)
            .show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        FilePicker.init(this)
        // Registered first, so it only runs when no screen handles Back itself: it steps back to the previous screen,
        // and on the first screen asks for a second Back before leaving, so a stray gesture never closes the app.
        offerRemovingOldCopy()
        onBackPressedDispatcher.addCallback(this) {
            val stack = RootBackStack.current
            if (stack != null && stack.size > 1) {
                stack.removeLastOrNull()
                return@addCallback
            }
            val now = SystemClock.elapsedRealtime()
            if (!EnjoyerConfig.exitConfirm || now - lastBackAt < 2000) {
                finish()
            } else {
                lastBackAt = now
                val toast = Toast.makeText(this@MainActivity, "Press back again to exit", Toast.LENGTH_SHORT)
                toast.show()
                // Messages stay up for 1 second by default (Settings > EnjoyerPXV).
                window.decorView.postDelayed({ toast.cancel() }, EnjoyerConfig.messageMillis.toLong())
            }
        }
        setContent {
            CompositionLocalProvider(
                LocalKeyStateFlow provides flow,
            ) {
                App()
            }
        }
    }

    private companion object {
        const val OLD_COPY = "top.kagg886.pmf.tony"
    }
}
