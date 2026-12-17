// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.whisper.DictationPrefs
import helium314.keyboard.latin.whisper.ModelDownloadManager
import helium314.keyboard.latin.whisper.ModelDownloadManager.State
import helium314.keyboard.latin.whisper.TranscriptionMode

/** Progress, error and buttons of the local model download, shared by every screen that offers it. */
@Composable
fun ModelDownloadControls(showDelete: Boolean) {
    val context = LocalContext.current
    val state = ModelDownloadManager.state
    val sizeMB = ModelDownloadManager.sizeMB(context).toInt()

    if (state is State.Downloading) {
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
        Text(
            text = "${(state.progress * 100).toInt()}%",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
    }
    if (state is State.Failed) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.whisper_download_failed),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (state is State.Missing || state is State.Failed) {
            OutlinedButton(onClick = { ModelDownloadManager.download(context) }) {
                Text(stringResource(R.string.dictation_model_download_size, sizeMB))
            }
        }
        if (showDelete && state is State.Installed) {
            TextButton(onClick = { ModelDownloadManager.delete(context) }) {
                Text(stringResource(R.string.whisper_delete), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/**
 * Banner at the top of the settings when offline dictation has no model: either never downloaded,
 * or removed by an update that switched models (then it says so, see SherpaModelManager).
 */
@Composable
fun ModelCard() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { ModelDownloadManager.refresh(context) }
    val state = ModelDownloadManager.state
    if (state is State.Installed) return
    if (DictationPrefs(context).transcriptionMode == TranscriptionMode.CLOUD) return
    val redownload = ModelDownloadManager.redownloadNeeded
    val sizeMB = ModelDownloadManager.sizeMB(context).toInt()

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = stringResource(
                    if (redownload) R.string.dictation_model_card_redownload_title
                    else R.string.dictation_model_card_missing_title
                ),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(
                    if (redownload) R.string.dictation_model_card_redownload_summary
                    else R.string.dictation_model_card_missing_summary,
                    sizeMB,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            ModelDownloadControls(showDelete = false)
        }
    }
}
