package com.autobrama.app.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.autobrama.app.BuildConfig
import com.autobrama.app.update.UpdatesViewModel

/** A user chooses whether to install; Android's system installer confirms it. */
@Composable
fun GitHubUpdateCard(updates: UpdatesViewModel) {
    val context = LocalContext.current
    val current by updates.state.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
        ) updates.requestSystemInstaller(context)
    }

    LaunchedEffect(current.file) {
        if (current.file != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                permissionLauncher.launch(updates.requestUnknownSourcesPermission(context))
            } else {
                updates.requestSystemInstaller(context)
            }
        }
    }

    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Aktualizacje z GitHub", style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text("Zainstalowana wersja: ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Sprawdzaj automatycznie (co 24 h)",
                    modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                Switch(checked = current.automatic, onCheckedChange = updates::setAutomatic)
            }
            Text("Po wykryciu nowej wersji otrzymasz powiadomienie. " +
                "Instalację zatwierdzasz w Androidzie; ustawienia bram pozostają zapisane.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (current.release != null) {
                val release = current.release!!
                Text("Dostępna nowa wersja: ${release.version}",
                    fontWeight = FontWeight.SemiBold)
                if (current.downloading) {
                    LinearProgressIndicator(
                        progress = { current.progress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Pobieranie i sprawdzanie APK: ${current.progress}%",
                        style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    onClick = {
                        if (current.file == null) updates.downloadForInstall()
                        else updates.requestSystemInstaller(context)
                    },
                    enabled = !current.downloading && !current.checking,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (current.file == null) "Pobierz i zainstaluj ${release.version}"
                        else "Uruchom instalator")
                }
                if (current.file != null) {
                    Text("Jeśli instalator nie wystartował, sprawdź zezwolenie „Instaluj nieznane aplikacje” " +
                        "dla AutoBrama.", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (current.message != null) {
                Text(current.message!!, style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(
                onClick = { updates.checkNow(force = true) },
                enabled = !current.checking && !current.downloading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (current.checking) "Sprawdzam GitHub…" else "Sprawdź teraz")
            }
        }
    }
}
