package sams.security.app.ui.catalogue

import androidx.compose.runtime.Immutable
import sams.security.core.Status

/**
 * One catalogue entry as a list row. Each mechanism family has its own case so [CatalogueItemRow]'s
 * `when` is exhaustive: a new case does not compile until that row handles it.
 */
@Immutable
sealed interface ItemUi {
    val id: String
    val title: String
    val summary: String
    val status: Status

    /** A Settings key the app reads and, with access, writes. */
    data class Setting(override val id: String, override val title: String, override val summary: String, override val status: Status) : ItemUi

    /** Changed by the user in a system Settings screen. */
    data class SystemScreen(override val id: String, override val title: String, override val summary: String, override val status: Status) : ItemUi

    /** A fact about the device that is reported, not changed. */
    data class Fact(override val id: String, override val title: String, override val summary: String, override val status: Status) : ItemUi

    /** Needs Shizuku to read or change (shell, app ops, permissions, packages, network policy, domain lists). */
    data class Privileged(override val id: String, override val title: String, override val summary: String, override val status: Status) : ItemUi

    /**
     * An entry the app can't show. Rendered disabled so a bad catalogue entry never crashes the app.
     * [title] is empty: [CatalogueItemRow] shows R.string.catalogue_item_unavailable instead.
     */
    data class Unknown(override val id: String) : ItemUi {
        override val title = ""
        override val summary = id
        override val status = Status.UNKNOWN
    }
}
