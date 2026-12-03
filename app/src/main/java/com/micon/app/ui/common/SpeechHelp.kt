package com.micon.app.ui.common

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Help for speech problems: what went wrong, what to do, and a button that
 * opens the right screen of the phone's Settings app.
 *
 * An "Intent" is a message that asks Android to open a screen of another
 * app. If the phone has no such screen, startActivity fails; then the
 * functions below return false and the card says so.
 */

/** The Settings page of this app. The microphone permission is there. */
fun openAppSettings(context: Context): Boolean = openAppDetails(context, context.packageName)

/** The Settings page of the Google app, which contains the speech recognizer on most phones. */
fun openGoogleAppSettings(context: Context): Boolean = openAppDetails(context, GOOGLE_APP_PACKAGE)

/** The phone's text-to-speech settings: the engine, its language and its voice data. */
fun openTextToSpeechSettings(context: Context): Boolean =
    open(context, Intent(ACTION_TTS_SETTINGS))

private fun openAppDetails(context: Context, packageName: String): Boolean =
    open(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))

private fun open(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: Exception) {
    false
}

private const val GOOGLE_APP_PACKAGE = "com.google.android.googlequicksearchbox"

// Not a constant in the Android SDK, but the Settings app of Android has
// used this name for its text-to-speech screen for many versions.
private const val ACTION_TTS_SETTINGS = "com.android.settings.TTS_SETTINGS"

/**
 * A card for one problem.
 *
 * @param action opens a settings screen; returns false if that was not possible.
 * @param detail technical text for a bug report (the phone has no log we can read).
 */
@Composable
fun ProblemCard(
    title: String,
    text: String,
    actionLabel: String? = null,
    action: ((Context) -> Boolean)? = null,
    detail: String? = null,
) {
    val context = LocalContext.current
    var actionFailed by remember(title) { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodyMedium)
            if (actionLabel != null && action != null) {
                Button(onClick = { actionFailed = !action(context) }) { Text(actionLabel) }
            }
            if (actionFailed) {
                Text(
                    "This screen could not be opened. Please open the phone's Settings app yourself.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (detail != null) {
                Text("Details: $detail", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** The app could not speak: no text-to-speech engine, or no English voice. */
@Composable
fun VoiceProblemCard() {
    ProblemCard(
        title = "The app cannot speak",
        text = "The phone needs a text-to-speech engine with an English voice. " +
            "Tap the button, choose \"Speech Services by Google\" as the engine, and " +
            "install the voice data for English (United States). Then come back and " +
            "try again. Until then you can read the text on the screen.",
        actionLabel = "Open text-to-speech settings",
        action = ::openTextToSpeechSettings,
    )
}
