package sams.security.app.ui.catalogue

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import sams.security.app.R
import sams.security.app.ui.components.StatusRow

/** A catalogue item as a list row. [onOpen] opens the control's detail page. */
@Composable
fun CatalogueItemRow(item: ItemUi, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    // Exhaustive on purpose: a new item type must decide here whether it can be opened.
    when (item) {
        is ItemUi.Setting, is ItemUi.SystemScreen, is ItemUi.Fact, is ItemUi.Privileged ->
            StatusRow(item.title, item.status, modifier, item.summary, onClick = { onOpen(item.id) })
        is ItemUi.Unknown -> StatusRow(stringResource(R.string.catalogue_item_unavailable), item.status, modifier, item.summary, enabled = false)
    }
}
