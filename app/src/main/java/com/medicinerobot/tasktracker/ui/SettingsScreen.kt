package com.medicinerobot.tasktracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.medicinerobot.tasktracker.robot.RobotParam
import com.medicinerobot.tasktracker.robot.RobotProtocol
import com.medicinerobot.tasktracker.robot.RobotViewModel
import com.medicinerobot.tasktracker.robot.SettingsDraftUi

private data class FilteredParam(val param: RobotParam, val valueText: String)

@Composable
fun SettingsScreen(state: SettingsDraftUi, viewModel: RobotViewModel) {
    val settings = state.settings
    var search by rememberSaveable { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Ayar adı veya kod adı ara…") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = viewModel::loadSettings, enabled = !state.saving) {
                Text("Yeniden yükle")
            }
            TextButton(onClick = viewModel::restoreAll, enabled = settings != null && !state.saving) {
                Text("Orijinale getir")
            }
        }

        val dirtyKeys = settings?.let { RobotProtocol.dirtyKeys(it, state.draft) } ?: emptyList()
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = when {
                        settings == null -> "Ayarlar yükleniyor…"
                        dirtyKeys.isEmpty() -> "Taslak robottaki ayarlarla aynı"
                        else -> "${fmtInt(dirtyKeys.size)} değişiklik henüz robota uygulanmadı"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = viewModel::saveSettings,
                    enabled = settings != null && !state.saving && dirtyKeys.isNotEmpty(),
                ) {
                    Text("Kaydet ve uygula")
                }
            }
        }

        if (state.message.isNotEmpty()) {
            Text(
                text = state.message,
                color = if (state.messageIsError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        if (settings == null) {
            Text(
                "Robota bağlanınca ayarlar otomatik alınır; gerekirse Yeniden yükle kullanın.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
            return@Column
        }

        val query = search.trim().lowercase()
        val filtered = settings.params
            .filter { param ->
                query.isEmpty() ||
                    (param.key + " " + param.label + " " + param.group + " " + param.hint).lowercase().contains(query)
            }
            .map { param -> FilteredParam(param, state.draft[param.key].orEmpty()) }

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
            for (group in settings.groups) {
                val groupParams = filtered.filter { it.param.group == group }
                if (groupParams.isEmpty()) continue
                item(key = "group:$group") {
                    Text(
                        text = group,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
                items(groupParams, key = { "param:${it.param.key}" }) { entry ->
                    ParamRow(
                        param = entry.param,
                        valueText = entry.valueText,
                        saving = state.saving,
                        onText = { raw -> viewModel.updateDraft(entry.param.key, raw) },
                        onReset = { viewModel.resetParam(entry.param.key) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ParamRow(
    param: RobotParam,
    valueText: String,
    saving: Boolean,
    onText: (String) -> Unit,
    onReset: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(param.label, style = MaterialTheme.typography.bodyLarge)
        Text(
            param.key,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (param.hint.isNotEmpty()) {
            Text(
                param.hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.width(84.dp)) {
                Text(
                    "Orijinal",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(originalText(param), style = MaterialTheme.typography.bodyMedium)
            }
            if (param.isToggle) {
                val current = valueText.toDoubleOrNull()
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = current == 0.0,
                        onClick = { onText("0") },
                        label = { Text("Kapalı") },
                        enabled = !saving,
                    )
                    FilterChip(
                        selected = current == 1.0,
                        onClick = { onText("1") },
                        label = { Text("Açık") },
                        enabled = !saving,
                    )
                }
            } else {
                val parsed = valueText.toDoubleOrNull()
                OutlinedTextField(
                    value = valueText,
                    onValueChange = onText,
                    enabled = !saving,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = parsed == null || parsed < param.min || parsed > param.max,
                    modifier = Modifier.width(120.dp),
                )
            }
            TextButton(onClick = onReset, enabled = !saving) {
                Text("Orijinale dön", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun originalText(param: RobotParam): String = when {
    param.isToggle -> if (param.original != 0.0) "Açık" else "Kapalı"
    param.unit.isNotEmpty() -> fmt(param.original) + " " + param.unit
    else -> fmt(param.original)
}
