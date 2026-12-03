package com.micon.app.ui.lesson

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.micon.app.AppContainer
import com.micon.app.ui.common.ProblemCard
import com.micon.app.ui.common.VoiceProblemCard
import com.micon.app.ui.common.openAppSettings
import com.micon.app.ui.common.openGoogleAppSettings
import com.micon.domain.checker.CheckResult
import com.micon.domain.session.LessonSession
import com.micon.domain.session.PlayerActivity
import com.micon.domain.session.PlayerState
import com.micon.domain.session.SessionItem
import com.micon.domain.speech.SpeechError

/** Plays one lesson: all four step types, feedback, Try again and Continue. */
@Composable
fun LessonScreen(container: AppContainer, courseId: String, lessonId: String, onClose: () -> Unit) {
    val viewModel: LessonViewModel = viewModel(factory = LessonViewModel.factory(container, courseId, lessonId))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var microphoneGranted by remember {
        mutableStateOf(
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var microphoneDenied by remember { mutableStateOf(false) }

    // Shows Android's "Allow MicOn to record audio?" dialog and gets the answer.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        microphoneGranted = granted
        microphoneDenied = !granted
    }

    // Runs every time the app comes back to the front, for example after the
    // user has allowed the microphone in the phone's Settings app.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val granted =
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        microphoneGranted = granted
        if (granted) microphoneDenied = false
    }

    LaunchedEffect(microphoneGranted) {
        if (microphoneGranted) viewModel.onMicrophoneAllowed()
    }

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            val current = state
            when {
                !microphoneGranted -> MicrophonePanel(
                    denied = microphoneDenied,
                    onAllow = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    onClose = onClose,
                )
                current is LessonUiState.Loading -> Text("Loading the lesson…")
                current is LessonUiState.Failed ->
                    FailedPanel(current.message, onRetry = viewModel::restart, onClose = onClose)
                current is LessonUiState.Ready ->
                    if (current.player.session.finished) {
                        FinishedPanel(current.lessonTitle, onRestart = viewModel::restart, onClose = onClose)
                    } else {
                        LessonContent(
                            lessonTitle = current.lessonTitle,
                            player = current.player,
                            onPlay = viewModel::play,
                            onModelAnswer = viewModel::playModelAnswer,
                            onNext = viewModel::next,
                            onStop = viewModel::stop,
                            onClose = onClose,
                        )
                    }
            }
        }
    }
}

@Composable
private fun LessonContent(
    lessonTitle: String,
    player: PlayerState,
    onPlay: () -> Unit,
    onModelAnswer: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit,
    onClose: () -> Unit,
) {
    val session = player.session
    val item = session.item ?: return
    val busy = player.activity != PlayerActivity.IDLE

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(lessonTitle, style = MaterialTheme.typography.labelLarge)
                Text("Step ${session.position} of ${session.total}", style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onClose) { Text("Close") }
        }
        LinearProgressIndicator(
            progress = { (session.position - 1).toFloat() / session.total },
            modifier = Modifier.fillMaxWidth(),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ItemContent(item, player.speakingLine)

            val status = statusText(player.activity)
            if (status != null) {
                Text(status, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            if (player.partial.isNotEmpty()) {
                Text(player.partial, style = MaterialTheme.typography.bodyLarge)
            }

            if (player.speakFailed) VoiceProblemCard()

            player.speechError?.let { error -> SpeechProblemCard(error, player.errorDetail) }

            val result = session.lastResult
            val showFeedback = player.activity == PlayerActivity.IDLE || player.activity == PlayerActivity.PLAYING_ANSWER
            if (result != null && showFeedback) {
                FeedbackCard(
                    item = item,
                    result = result,
                    attempts = session.attempts,
                    onModelAnswer = onModelAnswer,
                    modelAnswerEnabled = !busy,
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (busy) {
                OutlinedButton(onClick = onStop) { Text("Stop") }
            } else {
                OutlinedButton(onClick = onPlay) { Text(playLabel(item, session.attempts, player.speechError)) }
            }
            Button(onClick = onNext, enabled = session.canContinue, modifier = Modifier.weight(1f)) {
                Text("Continue")
            }
        }
    }
}

/** The text of the current step. */
@Composable
private fun ItemContent(item: SessionItem, speakingLine: Int?) {
    when (item) {
        is SessionItem.Listen -> {
            Instruction("Listen to the dialogue.")
            item.step.title?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            item.step.lines.forEachIndexed { index, line ->
                val speaking = index == speakingLine
                Text(
                    text = "${line.speaker}: ${line.text}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (speaking) FontWeight.Bold else FontWeight.Normal,
                    color = if (speaking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        is SessionItem.Story -> {
            Instruction("Listen to the story. Questions come next.")
            item.step.title?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            Text(item.step.story, style = MaterialTheme.typography.bodyLarge)
        }
        is SessionItem.Repeat -> {
            Instruction("Listen and repeat.")
            Text(item.step.text, style = MaterialTheme.typography.headlineSmall)
        }
        is SessionItem.Question -> {
            Instruction(
                if (item.story != null) "Answer the question about the story." else "Answer in your own words.",
            )
            Text(item.question.question, style = MaterialTheme.typography.headlineSmall)
            item.question.hint?.let { Text("Hint: $it", style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun Instruction(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
}

/** What was good, what was missing, and the model answer. */
@Composable
private fun FeedbackCard(
    item: SessionItem,
    result: CheckResult,
    attempts: Int,
    onModelAnswer: () -> Unit,
    modelAnswerEnabled: Boolean,
) {
    val isRepeat = item is SessionItem.Repeat
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (result.passed) {
                Text("Correct!", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            } else {
                Text("Not yet.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                Text(
                    if (attempts >= LessonSession.MAX_ATTEMPTS) {
                        "Attempt $attempts. You can continue now, or try again."
                    } else {
                        "Attempt $attempts of ${LessonSession.MAX_ATTEMPTS}. Try again."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Text("You said:", style = MaterialTheme.typography.labelLarge)
            Text(result.transcript, style = MaterialTheme.typography.bodyLarge)

            if (result.good.isNotEmpty()) {
                Text("Good: ${result.good.joinToString(", ")}")
            }
            if (result.missing.isNotEmpty()) {
                val label = if (isRepeat) "Missing words" else "Missing"
                Text("$label: ${result.missing.joinToString(", ")}")
            }
            if (result.tooShort) {
                Text("Your answer is too short. Try to say more.")
            }

            Text(if (isRepeat) "The sentence:" else "Model answer:", style = MaterialTheme.typography.labelLarge)
            Text(result.modelAnswer, style = MaterialTheme.typography.bodyLarge)
            TextButton(onClick = onModelAnswer, enabled = modelAnswerEnabled) { Text("Hear it") }
        }
    }
}

@Composable
private fun MicrophonePanel(denied: Boolean, onAllow: () -> Unit, onClose: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("MicOn needs the microphone", style = MaterialTheme.typography.headlineSmall)
        Text("In every lesson you answer by voice. The app listens only while a step says \"Speak now\".")
        Button(onClick = onAllow) { Text("Allow microphone") }
        if (denied) {
            // After two refusals Android does not show its dialog again. Then
            // the permission can only be changed in the phone's Settings app.
            ProblemCard(
                title = "The microphone was not allowed",
                text = "Tap \"Allow microphone\" again. If no dialog appears, tap the button below, " +
                    "then Permissions > Microphone > Allow. When you come back, the lesson starts.",
                actionLabel = "Open app settings",
                action = ::openAppSettings,
            )
        }
        OutlinedButton(onClick = onClose) { Text("Back to the lessons") }
    }
}

/** A recognizer or microphone problem: what happened and what to do next. */
@Composable
private fun SpeechProblemCard(error: SpeechError, detail: String?) {
    when (error) {
        SpeechError.NOTHING_HEARD -> ProblemCard(
            title = "I did not hear you",
            text = "Tap \"Try again\", wait for \"Speak now\", then speak clearly and a little louder. " +
                "This did not count as an attempt.",
        )
        SpeechError.NO_PERMISSION -> ProblemCard(
            title = "The microphone is not allowed",
            text = "Tap the button, then Permissions > Microphone > Allow. Come back and tap \"Try again\".",
            actionLabel = "Open app settings",
            action = ::openAppSettings,
        )
        SpeechError.NO_NETWORK -> ProblemCard(
            title = "No internet connection",
            text = "Speech recognition on this phone needs the internet right now. Turn on Wi-Fi or " +
                "mobile data and tap \"Try again\". To practise without internet, download the English " +
                "language in the Google app: Settings > Voice > Offline speech recognition.",
            detail = detail,
        )
        SpeechError.UNAVAILABLE -> ProblemCard(
            title = "No speech recognition on this phone",
            text = "MicOn uses the phone's own speech recognition. On most phones it is part of the " +
                "Google app. Install the Google app or turn it on, then tap \"Try again\".",
            actionLabel = "Open Google app settings",
            action = ::openGoogleAppSettings,
            detail = detail,
        )
        SpeechError.BUSY -> ProblemCard(
            title = "The speech recognizer is busy",
            text = "Another app may be using it. Wait a few seconds and tap \"Try again\".",
            detail = detail,
        )
        SpeechError.OTHER -> ProblemCard(
            title = "Speech recognition failed",
            text = "Tap \"Try again\". If it fails again, check the internet connection.",
            detail = detail,
        )
    }
}

@Composable
private fun FinishedPanel(lessonTitle: String, onRestart: () -> Unit, onClose: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Lesson finished", style = MaterialTheme.typography.headlineMedium)
        Text(lessonTitle, style = MaterialTheme.typography.titleMedium)
        Text("Well done. You answered every step out loud. Your progress is saved.")
        Button(onClick = onClose) { Text("Back to the lessons") }
        OutlinedButton(onClick = onRestart) { Text("Practise this lesson again") }
    }
}

@Composable
private fun FailedPanel(message: String, onRetry: () -> Unit, onClose: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("The lesson could not be loaded", style = MaterialTheme.typography.headlineSmall)
        Text(message, color = MaterialTheme.colorScheme.error)
        Button(onClick = onRetry) { Text("Try again") }
        OutlinedButton(onClick = onClose) { Text("Back to the lessons") }
    }
}

private fun statusText(activity: PlayerActivity): String? = when (activity) {
    PlayerActivity.IDLE -> null
    PlayerActivity.SPEAKING -> "Listen…"
    PlayerActivity.OPENING_MIC -> "Opening the microphone…"
    PlayerActivity.LISTENING -> "Speak now."
    PlayerActivity.CHECKING -> "Checking…"
    PlayerActivity.PLAYING_ANSWER -> "Listen to the answer…"
}

private fun playLabel(item: SessionItem, attempts: Int, error: SpeechError?): String = when {
    !item.needsSpeech -> "Play again"
    attempts == 0 && error == null -> "Start"
    else -> "Try again"
}
