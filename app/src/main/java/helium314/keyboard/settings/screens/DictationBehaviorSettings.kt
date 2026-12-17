// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.whisper.MicButtonMode
import helium314.keyboard.latin.whisper.ModelKeepAliveService

/** Tap / hold / toggle behaviour of the mic buttons (toolbar and action bar). */
@Composable
internal fun MicButtonModeSelector() {
    val prefs = LocalContext.current.prefs()
    val modes = MicButtonMode.entries
    val labels = listOf(
        stringResource(R.string.dictation_mic_mode_auto),
        stringResource(R.string.dictation_mic_mode_hold),
        stringResource(R.string.dictation_mic_mode_toggle),
    )
    var selected by remember {
        mutableStateOf(MicButtonMode.fromPref(prefs.getString(Settings.PREF_MIC_BUTTON_MODE, Defaults.PREF_MIC_BUTTON_MODE)))
    }
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        SectionTitle(stringResource(R.string.dictation_mic_mode_title))
        Text(
            text = stringResource(R.string.dictation_mic_mode_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            modes.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = selected == mode,
                    onClick = {
                        selected = mode
                        prefs.edit { putString(Settings.PREF_MIC_BUTTON_MODE, mode.name.lowercase()) }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index, modes.size)
                ) {
                    Text(labels[index], style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        BoolRow(
            key = Settings.PREF_DICTATION_LIVE_TEXT,
            default = Defaults.PREF_DICTATION_LIVE_TEXT,
            title = stringResource(R.string.dictation_live_text_title),
            summary = stringResource(R.string.dictation_live_text_summary),
        )
    }
}

/** Spoken punctuation, filler removal and the user's word replacement rules. */
@Composable
internal fun TextCleanupSection() {
    val prefs = LocalContext.current.prefs()
    var replacements by remember { mutableStateOf(prefs.getString(Settings.PREF_DICTATION_REPLACEMENTS, "") ?: "") }

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        SectionTitle(stringResource(R.string.dictation_cleanup_title))
        BoolRow(
            key = Settings.PREF_DICTATION_VOICE_COMMANDS,
            default = Defaults.PREF_DICTATION_VOICE_COMMANDS,
            title = stringResource(R.string.dictation_voice_commands_title),
            summary = stringResource(R.string.dictation_voice_commands_summary),
        )
        BoolRow(
            key = Settings.PREF_DICTATION_REMOVE_FILLERS,
            default = Defaults.PREF_DICTATION_REMOVE_FILLERS,
            title = stringResource(R.string.dictation_fillers_title),
            summary = stringResource(R.string.dictation_fillers_summary),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = replacements,
            onValueChange = {
                replacements = it
                prefs.edit { putString(Settings.PREF_DICTATION_REPLACEMENTS, it) }
            },
            label = { Text(stringResource(R.string.dictation_replacements_label)) },
            supportingText = { Text(stringResource(R.string.dictation_replacements_hint)) },
            minLines = 2,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Opt-in foreground service that keeps the model in memory while another keyboard is in use. */
@Composable
internal fun KeepModelLoadedRow() {
    val context = LocalContext.current
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        BoolRow(
            key = Settings.PREF_KEEP_MODEL_LOADED,
            default = Defaults.PREF_KEEP_MODEL_LOADED,
            title = stringResource(R.string.dictation_keep_loaded_title),
            summary = stringResource(R.string.dictation_keep_loaded_summary),
            onChange = { ModelKeepAliveService.sync(context) },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun BoolRow(key: String, default: Boolean, title: String, summary: String, onChange: (Boolean) -> Unit = {}) {
    val prefs = LocalContext.current.prefs()
    var checked by remember { mutableStateOf(prefs.getBoolean(key, default)) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = {
                checked = it
                prefs.edit { putBoolean(key, it) }
                onChange(it)
            }
        )
    }
}
