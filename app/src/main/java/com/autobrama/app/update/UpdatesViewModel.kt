package com.autobrama.app.update

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.autobrama.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class UpdateUiState(
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val progress: Int = 0,
    val release: GitHubRelease? = null,
    val file: File? = null,
    val message: String? = null,
    val automatic: Boolean = true
)

class UpdatesViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val _state = MutableStateFlow(
        UpdateUiState(automatic = UpdateScheduler.isEnabled(application))
    )
    val state: StateFlow<UpdateUiState> = _state

    fun setAutomatic(enabled: Boolean) {
        UpdateScheduler.setEnabled(app, enabled)
        _state.value = _state.value.copy(automatic = enabled)
    }

    fun checkNow(force: Boolean) {
        if (_state.value.checking || _state.value.downloading) return
        if (!force && (!UpdateScheduler.isEnabled(app) || !UpdateScheduler.isDue(app))) return
        viewModelScope.launch {
            _state.value = _state.value.copy(checking = true, message = null)
            try {
                val release = withContext(Dispatchers.IO) {
                    GitHubUpdates.newestRelease(BuildConfig.VERSION_NAME)
                }
                UpdateScheduler.markChecked(app)
                _state.value = _state.value.copy(
                    checking = false, release = release, file = null,
                    message = if (release == null) "Masz aktualną wersję aplikacji." else null
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    checking = false, message = "Nie mogę sprawdzić GitHub: ${e.message}"
                )
            }
        }
    }

    fun downloadForInstall() {
        val release = _state.value.release ?: return
        if (_state.value.downloading) return
        viewModelScope.launch {
            _state.value = _state.value.copy(downloading = true, progress = 0, file = null, message = null)
            try {
                val apk = withContext(Dispatchers.IO) {
                    GitHubUpdates.download(app, release) { progress ->
                        _state.value = _state.value.copy(progress = progress)
                    }
                }
                _state.value = _state.value.copy(downloading = false, file = apk, progress = 100)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    downloading = false, file = null,
                    message = "Nie udało się pobrać aktualizacji: ${e.message}"
                )
            }
        }
    }

    fun requestSystemInstaller(context: Context) {
        val apk = _state.value.file ?: return
        if (!apk.isFile || !apk.canonicalPath.startsWith(
                File(context.cacheDir, "updates").canonicalPath + File.separator
            )
        ) {
            _state.value = _state.value.copy(message = "Nie znaleziono pobranego APK.")
            return
        }
        try {
            val uri = FileProvider.getUriForFile(
                context, "${context.packageName}.updatefileprovider", apk
            )
            val install = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = android.content.ClipData.newUri(
                    context.contentResolver, "APK AutoBrama", uri
                )
            }
            context.startActivity(install)
        } catch (e: Exception) {
            _state.value = _state.value.copy(message = "Nie mogę uruchomić instalatora: ${e.message}")
        }
    }

    fun requestUnknownSourcesPermission(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
        }
}
