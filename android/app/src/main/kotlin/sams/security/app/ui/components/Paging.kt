package sams.security.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import sams.security.app.R
import sams.security.app.ui.theme.LocalSpacing

/** One page of a long list, [index] counted from 0. [count] is at least 1, so an empty list has one empty page. */
data class Page<T>(val items: List<T>, val index: Int, val count: Int)

/** Splits the logs into pages, so a long history renders a page at a time and you can jump back through it. */
object Paging {
    const val PAGE_SIZE = 50

    /** [index] out of range is clamped, so a page that shrank (after clearing or trimming) still shows something. */
    fun <T> page(all: List<T>, index: Int, size: Int = PAGE_SIZE): Page<T> {
        val count = maxOf(1, (all.size + size - 1) / size)
        val i = index.coerceIn(0, count - 1)
        return Page(all.subList(i * size, minOf(all.size, (i + 1) * size)), i, count)
    }
}

/** "Newer", "Page 2 of 5", "Older". Hidden when everything fits on one page. */
@Composable
fun PageControls(page: Page<*>, onPage: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (page.count <= 1) return
    val spacing = LocalSpacing.current
    Row(
        modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.s),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SecondaryButton(stringResource(R.string.paging_newer), { onPage(page.index - 1) }, enabled = page.index > 0)
        Text(
            stringResource(R.string.paging_position, page.index + 1, page.count),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        SecondaryButton(stringResource(R.string.paging_older), { onPage(page.index + 1) }, enabled = page.index < page.count - 1)
    }
}
