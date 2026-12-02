package hardening.app.ui.catalogue

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import hardening.app.ui.components.StatusRow

/** Renders any catalogue row. [onOpen] opens the control's detail page. */
@Composable
fun ItemRenderer(item: ItemUi, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    when (item) {
        is ItemUi.Setting -> StatusRow(item.title, item.status, modifier, item.summary, onClick = { onOpen(item.id) })
        is ItemUi.SystemScreen -> StatusRow(item.title, item.status, modifier, item.summary, onClick = { onOpen(item.id) })
        is ItemUi.Fact -> StatusRow(item.title, item.status, modifier, item.summary, onClick = { onOpen(item.id) })
        is ItemUi.Privileged -> StatusRow(item.title, item.status, modifier, item.summary, onClick = { onOpen(item.id) })
        is ItemUi.Unknown -> StatusRow(item.title, item.status, modifier, item.summary, enabled = false)
    }
}
