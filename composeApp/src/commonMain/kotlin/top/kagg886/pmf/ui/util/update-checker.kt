package top.kagg886.pmf.ui.util

import androidx.lifecycle.ViewModel
import com.russhwolf.settings.Settings
import com.russhwolf.settings.nullableString
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.orbitmvi.orbit.Container
import org.orbitmvi.orbit.ContainerHost
import org.orbitmvi.orbit.annotation.OrbitExperimental
import top.kagg886.pmf.BuildConfig
import top.kagg886.pmf.backend.AppConfig
import top.kagg886.pmf.backend.PlatformEngine
import top.kagg886.pmf.backend.SystemConfig
import top.kagg886.pmf.res.Res
import top.kagg886.pmf.res.update_check_failed
import top.kagg886.pmf.res.version_latest
import top.kagg886.pmf.res.you_can_still_check_update_on_setting
import top.kagg886.pmf.util.getString
import top.kagg886.pmf.util.logger

@Serializable
data class Asset(
    val name: String,

    @SerialName("browser_download_url")
    val download: String,
)

@Serializable
data class Release(
    @SerialName("html_url")
    val url: String,
    @SerialName("tag_name")
    val tagName: String,
    val name: String,
    val assets: List<Asset>,
    val body: String,
)

class UpdateCheckViewModel(
    config: Settings = SystemConfig.getConfig(),
) : ContainerHost<UpdateCheckState, UpdateCheckSideEffect>, ViewModel() {
    override val container: Container<UpdateCheckState, UpdateCheckSideEffect> = container(UpdateCheckState.Loading) {
        if (AppConfig.checkUpdateOnStart) {
            checkUpdate()
        }
    }

    private var skipVersion by config.nullableString("skip_version")

    val net = HttpClient(PlatformEngine) {
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                },
            )
        }
    }

    @OptIn(OrbitExperimental::class)
    fun dismiss() = intent {
        runOn<UpdateCheckState.HaveUpdate> {
            skipVersion = "v${BuildConfig.APP_VERSION_NAME}"
            postSideEffect(UpdateCheckSideEffect.Toast(getString(Res.string.you_can_still_check_update_on_setting)))
            reduce {
                state.copy(dismiss = true)
            }
        }
    }

    fun checkUpdate(force: Boolean = false) = intent {
        if (!force && skipVersion == "v${BuildConfig.APP_VERSION_NAME}") {
            if (AppConfig.checkSuccessToast) {
                postSideEffect(UpdateCheckSideEffect.Toast(getString(Res.string.version_latest)))
            }
            return@intent
        }

        // EnjoyerPXV updates come only from its own GitHub releases.
        suspend fun fetchEnjoyerRelease(): Result<Release> = runCatching {
            net.get("https://api.github.com/repos/ishadowx27/EnjoyerPXV/releases/latest").body()
        }

        val results = listOf(fetchEnjoyerRelease())

        // releases/latest is always the newest EnjoyerPXV release, so any other tag than ours means an update.
        val latest = results.firstNotNullOfOrNull { it.getOrNull() }

        if (latest == null) {
            results.forEach { result ->
                result.exceptionOrNull()?.let {
                    logger.e(it) { "update check failed: ${it.message}" }
                }
            }

            // A check you asked for always says how it went.
            if (force || AppConfig.checkFailedToast) {
                postSideEffect(
                    UpdateCheckSideEffect.Toast(
                        getString(Res.string.update_check_failed),
                    ),
                )
            }

            return@intent
        }

        val data = latest

        if (data.tagName.removePrefix("v") != BuildConfig.APP_VERSION_NAME) {
            reduce {
                UpdateCheckState.HaveUpdate(data)
            }
            return@intent
        }

        if (force || AppConfig.checkSuccessToast) {
            postSideEffect(UpdateCheckSideEffect.Toast(getString(Res.string.version_latest)))
        }

        reduce {
            UpdateCheckState.Loading
        }
    }
}

sealed class UpdateCheckState {
    data object Loading : UpdateCheckState()
    data class HaveUpdate(val release: Release, val dismiss: Boolean = false) : UpdateCheckState()
}

sealed class UpdateCheckSideEffect {
    data class Toast(val msg: String) : UpdateCheckSideEffect()
}
