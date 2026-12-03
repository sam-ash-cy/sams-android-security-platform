package sams.security.app.ui.screens.lock

import androidx.compose.ui.res.stringResource
import sams.security.app.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import sams.security.app.ui.components.PrimaryButton
import sams.security.app.ui.theme.AppTheme
import sams.security.app.ui.theme.LocalSpacing

/**
 * Shown instead of the app while it is locked (ADR 0018). The screens behind it aren't composed, so nothing
 * they read is on screen or in the accessibility tree. The prompt opens once by itself; after a cancel the
 * button opens it again.
 */
@Composable
fun LockScreen(appName: String, method: String, message: String?, onUnlock: () -> Unit) {
    val spacing = LocalSpacing.current
    // Once per lock: a rotation keeps the open prompt, so it mustn't open a second one.
    var prompted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!prompted) { prompted = true; onUnlock() } }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(spacing.gutter),
            verticalArrangement = Arrangement.spacedBy(spacing.m, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.lock_title, appName), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(stringResource(R.string.lock_unlock_with, method), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            message?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            }
            PrimaryButton(stringResource(R.string.lock_unlock), onUnlock)
        }
    }
}

@Preview(name = "Lock light")
@Preview(name = "Lock dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LockPreview() = AppTheme { LockScreen("Device Guard", "your fingerprint or screen lock", null, onUnlock = {}) }
