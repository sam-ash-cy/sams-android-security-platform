package hardening.app.ui.catalogue

import androidx.compose.runtime.Immutable
import hardening.core.Finding
import hardening.core.Mechanism
import hardening.core.Status

/**
 * One catalogue entry as a list row. Each mechanism family has its own case so the renderer's
 * `when` is exhaustive: a new case does not compile until it has a renderer.
 */
@Immutable
sealed interface ItemUi {
    val id: String
    val title: String
    val summary: String
    val status: Status

    /** A Settings key the app can read; M2 adds writing. */
    data class Setting(override val id: String, override val title: String, override val summary: String, override val status: Status) : ItemUi

    /** Changed by the user in a system Settings screen. */
    data class SystemScreen(override val id: String, override val title: String, override val summary: String, override val status: Status) : ItemUi

    /** A fact about the device that is reported, not changed. */
    data class Fact(override val id: String, override val title: String, override val summary: String, override val status: Status) : ItemUi

    /** Needs Shizuku to read or change (shell, app ops, permissions, packages, network policy, domain lists). */
    data class Privileged(override val id: String, override val title: String, override val summary: String, override val status: Status) : ItemUi

    /** An entry the app can't show. Rendered disabled so a bad catalogue entry never crashes the app. */
    data class Unknown(override val id: String) : ItemUi {
        override val title = "This item can't be shown"
        override val summary = id
        override val status = Status.UNKNOWN
    }
}

object CatalogueMapper {
    fun toItem(f: Finding): ItemUi {
        val c = f.control
        if (c.title.isBlank()) return ItemUi.Unknown(c.id)
        return when (c.mechanism) {
            is Mechanism.Setting -> ItemUi.Setting(c.id, c.title, c.summary, f.status)
            is Mechanism.Intent -> ItemUi.SystemScreen(c.id, c.title, c.summary, f.status)
            is Mechanism.Info -> ItemUi.Fact(c.id, c.title, c.summary, f.status)
            is Mechanism.Shell, is Mechanism.AppOp, is Mechanism.Permission,
            is Mechanism.Package, is Mechanism.NetPolicy, is Mechanism.DomainList,
            -> ItemUi.Privileged(c.id, c.title, c.summary, f.status)
        }
    }
}
