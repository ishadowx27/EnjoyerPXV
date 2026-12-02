package top.kagg886.pmf

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import top.kagg886.pmf.ui.route.crash.CrashApp

class CrashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only the app itself opens this screen; without crash details there is nothing to show.
        val ex = intent.getStringExtra("exceptions") ?: run {
            finish()
            return
        }
        setContent {
            CrashApp(throwable = ex)
        }
    }
}
