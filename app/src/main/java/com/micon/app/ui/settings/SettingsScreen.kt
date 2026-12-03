package com.micon.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.micon.app.AppContainer
import com.micon.app.ui.common.VoiceProblemCard
import com.micon.domain.settings.SpeechSpeed

/** The settings: for now only the speech speed. */
@Composable
fun SettingsScreen(container: AppContainer, onBack: () -> Unit) {
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
    val selected by viewModel.speechSpeed.collectAsStateWithLifecycle()
    val voiceTest by viewModel.voiceTest.collectAsStateWithLifecycle()

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Settings", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onBack) { Text("Back") }
            }

            Text("Speech speed", style = MaterialTheme.typography.titleMedium)
            Text("How fast the app speaks in the lessons.", style = MaterialTheme.typography.bodyMedium)

            Column {
                SpeechSpeed.entries.forEach { speed ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.selectSpeed(speed) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // onClick = null: the whole row is the button, not only the small circle.
                        RadioButton(selected = speed == selected, onClick = null)
                        Text(speed.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            OutlinedButton(onClick = viewModel::testVoice) { Text("Test the voice") }

            when (voiceTest) {
                VoiceTest.IDLE -> Unit
                VoiceTest.SPEAKING -> Text("Speaking…", color = MaterialTheme.colorScheme.primary)
                VoiceTest.FAILED -> VoiceProblemCard()
            }

            Text(
                "The setting is saved on this phone.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
