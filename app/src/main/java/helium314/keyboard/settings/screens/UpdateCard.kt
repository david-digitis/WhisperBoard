// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.R
import helium314.keyboard.latin.update.ReleaseInfo
import helium314.keyboard.latin.update.UpdateInstaller
import helium314.keyboard.latin.update.UpdateManager
import helium314.keyboard.latin.update.UpdateManager.State

/** One-line status for the "Check for updates" row in About. */
@Composable
fun updateStatusText(state: State): String = when (state) {
    State.Idle -> stringResource(R.string.update_state_idle)
    State.Checking -> stringResource(R.string.update_state_checking)
    is State.UpToDate -> stringResource(R.string.update_state_up_to_date, BuildConfig.VERSION_NAME)
    is State.Failed -> state.release?.let { stringResource(R.string.update_available_title, it.version) }
        ?: stringResource(R.string.update_state_failed, state.message)
    else -> stringResource(R.string.update_available_title, UpdateManager.currentRelease?.version ?: "")
}

/** Shows nothing unless a newer release is known. Safe to place on any settings screen. */
@Composable
fun UpdateCard() {
    val state = UpdateManager.state
    val release = UpdateManager.currentRelease ?: return
    val context = LocalContext.current

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.update_available_title, release.version),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(R.string.update_available_size, release.apkSize / 1_000_000),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (release.notes.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = release.notes.trim(),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 10,
                    overflow = TextOverflow.Ellipsis
                )
            }
            UpdateProgress(state)
            Spacer(Modifier.height(8.dp))
            UpdateButtons(state, release, context)
        }
    }
}

@Composable
private fun UpdateProgress(state: State) {
    when (state) {
        is State.Downloading -> {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
            Text(
                text = if (state.progress >= 1f) stringResource(R.string.update_verifying)
                else "${(state.progress * 100).toInt()}%",
                style = MaterialTheme.typography.bodySmall
            )
        }
        is State.Failed -> {
            Spacer(Modifier.height(8.dp))
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        is State.Ready -> if (!rememberCanInstall()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.update_permission_hint),
                style = MaterialTheme.typography.bodySmall
            )
        }
        else -> Unit
    }
}

@Composable
private fun UpdateButtons(state: State, release: ReleaseInfo, context: Context) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { openPage(context, release.pageUrl) }) {
            Text(stringResource(R.string.update_release_notes))
        }
        when {
            !UpdateInstaller.isSupported() -> Unit
            state is State.Available || state is State.Failed ->
                Button(onClick = { UpdateManager.download(context) }) {
                    Text(stringResource(R.string.update_download))
                }
            state is State.Ready ->
                Button(onClick = { UpdateManager.install(context) }) {
                    Text(stringResource(R.string.update_install))
                }
        }
    }
}

/** Re-read on every resume: the user comes back from Android's "install unknown apps" screen. */
@Composable
private fun rememberCanInstall(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var canInstall by remember { mutableStateOf(UpdateInstaller.canInstall(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) canInstall = UpdateInstaller.canInstall(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return canInstall
}

private fun openPage(context: Context, url: String) {
    context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
