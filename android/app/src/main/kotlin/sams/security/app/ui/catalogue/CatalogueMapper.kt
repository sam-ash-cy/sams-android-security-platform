package sams.security.app.ui.catalogue

import sams.security.core.Finding
import sams.security.core.Mechanism

/** Picks how each audited control is shown in a list, from how the app reaches it. */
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
