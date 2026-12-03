package com.micon.app.ui.prototype

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.micon.app.AppContainer
import com.micon.domain.speech.SpeechError

/** Phase 1 test screen: one question, the microphone, the transcript. */
@Composable
fun PrototypeScreen(container: AppContainer) {
    val viewModel: PrototypeViewModel = viewModel(factory = PrototypeViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Shows Android's "Allow MicOn to record audio?" dialog and gets the answer.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.start() else viewModel.onPermissionDenied()
    }

    val onStart: () -> Unit = {
        val granted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) viewModel.start() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
    }

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Speaking test", style = MaterialTheme.typography.labelLarge)
            Text(PrototypeViewModel.QUESTION, style = MaterialTheme.typography.headlineSmall)

            Text(statusText(state.phase), style = MaterialTheme.typography.titleMedium)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val busy = state.phase != PrototypePhase.IDLE
                Button(onClick = onStart, enabled = !busy) {
                    Text(if (state.transcript == null && state.error == null) "Start" else "Try again")
                }
                OutlinedButton(onClick = viewModel::stop, enabled = busy) {
                    Text("Stop")
                }
            }

            if (state.speakFailed) {
                Text(
                    "The question could not be spoken. Check that the phone has a text-to-speech " +
                        "engine with an English voice (Settings > search for \"Text-to-speech\").",
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (state.partial.isNotEmpty()) {
                Text(state.partial, style = MaterialTheme.typography.bodyLarge)
            }

            state.transcript?.let { transcript ->
                Text("You said:", style = MaterialTheme.typography.labelLarge)
                Text(transcript, style = MaterialTheme.typography.bodyLarge)
                if (state.otherGuesses.isNotEmpty()) {
                    Text("Other guesses:", style = MaterialTheme.typography.labelLarge)
                    state.otherGuesses.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
            }

            state.error?.let { error ->
                Text(errorText(error), color = MaterialTheme.colorScheme.error)
                state.errorDetail?.let {
                    Text("Details: $it", style = MaterialTheme.typography.bodySmall)
                }
            }

            Text("MicOn ${version ?: ""}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun statusText(phase: PrototypePhase): String = when (phase) {
    PrototypePhase.IDLE -> "Tap the button. Listen to the question, then answer out loud."
    PrototypePhase.SPEAKING -> "Speaking…"
    PrototypePhase.OPENING_MIC -> "Opening the microphone…"
    PrototypePhase.LISTENING -> "Listening. Speak now."
}

private fun errorText(error: SpeechError): String = when (error) {
    SpeechError.NOTHING_HEARD -> "I did not hear anything. Try again and speak after the beep."
    SpeechError.NO_PERMISSION ->
        "MicOn needs the microphone. Tap the button again and allow it. If no dialog appears, " +
            "allow it in Settings > Apps > MicOn > Permissions."
    SpeechError.NO_NETWORK -> "Speech recognition needs the internet right now, and there is no connection."
    SpeechError.UNAVAILABLE -> "This phone has no speech recognition service. Install or turn on the Google app."
    SpeechError.BUSY -> "The speech recognizer is busy. Wait a moment and try again."
    SpeechError.OTHER -> "Speech recognition failed. Try again."
}
