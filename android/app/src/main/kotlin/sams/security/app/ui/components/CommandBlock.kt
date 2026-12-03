package sams.security.app.ui.components

import androidx.compose.ui.res.stringResource
import sams.security.app.R
import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import sams.security.app.ui.theme.CodeStyle
import sams.security.app.ui.theme.LocalSpacing
import kotlinx.coroutines.launch

/** A command the user runs on a computer, with a Copy button that confirms politely. */
@Composable
fun CommandBlock(command: String, modifier: Modifier = Modifier) {
    val spacing = LocalSpacing.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.s),
    ) {
        Column(Modifier.padding(start = spacing.m, end = spacing.s, top = spacing.m)) {
            SelectionContainer { Text(command, style = CodeStyle, modifier = Modifier.padding(end = spacing.s)) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (copied) {
                    Text(
                        stringResource(R.string.command_copied),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                val copyDescription = stringResource(R.string.command_copy_description)
                LinkButton(
                    stringResource(R.string.command_copy),
                    onClick = {
                        scope.launch {
                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("command", command)))
                            copied = true
                        }
                    },
                    modifier = Modifier.semantics { contentDescription = copyDescription },
                )
            }
        }
    }
}
