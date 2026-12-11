package com.lu4p.fokuslauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lu4p.fokuslauncher.search.AiProviderType
import com.lu4p.fokuslauncher.search.WebSearchEngine
import com.lu4p.fokuslauncher.ui.settings.components.SectionHeader
import com.lu4p.fokuslauncher.ui.settings.components.SettingsDivider
import com.lu4p.fokuslauncher.ui.settings.components.SettingsToggleRow
import com.lu4p.fokuslauncher.ui.theme.FokusBackdrop

@Composable
fun GlobalSearchSettingsScreen(
    viewModel: GlobalSearchSettingsViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {},
    backgroundScrim: Color = FokusBackdrop.ScrimColorWithoutBlur,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var apiKeyDraft by remember { mutableStateOf(state.aiApiKey) }
    var modelDraft by remember { mutableStateOf(state.aiModel) }
    var baseUrlDraft by remember { mutableStateOf(state.aiBaseUrl) }

    LaunchedEffect(state.aiApiKey, state.aiModel, state.aiBaseUrl) {
        if (apiKeyDraft.isEmpty() && state.aiApiKey.isNotEmpty()) apiKeyDraft = state.aiApiKey
        modelDraft = state.aiModel
        baseUrlDraft = state.aiBaseUrl
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(backgroundScrim)
                .navigationBarsPadding(),
    ) {
        FokusSettingsTopBar(
            titleText = "Global Search",
            onNavigateBack = onNavigateBack,
            containerColor = MaterialTheme.colorScheme.background,
        )

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "How to use Global Search",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text =
                                "• Calculator: 250 * 1.18, (12 + 8) / 4\n" +
                                    "• Units: 10 km to miles, 72 kg to lbs, 100 f to c\n" +
                                    "• Currency: 100 usd to inr\n" +
                                    "• Date & Time: 45 days from today, today + 2 weeks, now\n" +
                                    "• Colors: #FF5733 or rgb(255, 87, 51)\n" +
                                    "• Alarms & Timers: alarm 7:30 am, timer 15 min\n" +
                                    "• Dictionary: define lucid\n" +
                                    "• Websites: github.com · AI: type any question & tap Ask AI",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                        )
                    }
                }
            }
            item { SectionHeader("Search Sources") }
            item {
                SettingsToggleRow(
                    label = "Contacts",
                    subtitle = "Search contacts and call, SMS, or WhatsApp directly",
                    checked = state.contactsEnabled,
                    onCheckedChange = viewModel::setContactsEnabled,
                )
            }
            item {
                SettingsToggleRow(
                    label = "Files",
                    subtitle = "Search device documents, images, and downloads",
                    checked = state.filesEnabled,
                    onCheckedChange = viewModel::setFilesEnabled,
                )
            }
            item {
                SettingsToggleRow(
                    label = "Websites & Web Search",
                    subtitle = "Open URLs directly or search the web",
                    checked = state.websitesEnabled,
                    onCheckedChange = viewModel::setWebsitesEnabled,
                )
            }
            item {
                SettingsToggleRow(
                    label = "Instant Tools",
                    subtitle = "Calculator, unit & currency converter, dates, colors, alarms, dictionary",
                    checked = state.toolsEnabled,
                    onCheckedChange = viewModel::setToolsEnabled,
                )
            }
            item {
                SettingsToggleRow(
                    label = "AI Answers",
                    subtitle = "Ask questions and get concise AI answers inline",
                    checked = state.aiEnabled,
                    onCheckedChange = viewModel::setAiEnabled,
                )
            }
            item {
                SettingsToggleRow(
                    label = "Setting search",
                    subtitle = "Search Android device settings directly from Global Search",
                    checked = state.settingsSearchEnabled,
                    onCheckedChange = viewModel::setSettingsSearchEnabled,
                )
            }

            item { SettingsDivider() }
            item { SectionHeader("Default Web Search Engine") }
            WebSearchEngine.entries.forEach { engine ->
                item(key = "engine_${engine.name}") {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setWebSearchEngine(engine) }
                                .padding(horizontal = 24.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = state.webSearchEngine == engine,
                            onClick = { viewModel.setWebSearchEngine(engine) },
                        )
                        Text(
                            text = engine.displayName,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
            }

            item { SettingsDivider() }
            item { SectionHeader("AI Provider") }
            AiProviderType.entries.forEach { provider ->
                item(key = "provider_${provider.name}") {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setAiProvider(provider) }
                                .padding(horizontal = 24.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = state.aiProvider == provider,
                            onClick = { viewModel.setAiProvider(provider) },
                        )
                        Text(
                            text = provider.displayName,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                ) {
                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        label = { Text("API Key") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = modelDraft,
                        onValueChange = { modelDraft = it },
                        label = { Text("Model") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.aiProvider == AiProviderType.OPENAI_COMPATIBLE) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = baseUrlDraft,
                            onValueChange = { baseUrlDraft = it },
                            label = { Text("Base URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            viewModel.setAiApiKey(apiKeyDraft)
                            viewModel.setAiModel(modelDraft)
                            if (state.aiProvider == AiProviderType.OPENAI_COMPATIBLE) {
                                viewModel.setAiBaseUrl(baseUrlDraft)
                            }
                        },
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF38BDF8),
                                contentColor = Color.Black,
                            ),
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(
                            text = "Save AI Config",
                            color = Color.Black,
                        )
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}
