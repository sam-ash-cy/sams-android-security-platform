package hardening.app.ui.screens.blocklist

import hardening.app.ui.components.PrimaryButton
import hardening.app.ui.components.SecondaryButton
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hardening.app.data.AuditLoad
import hardening.app.di.appContainer
import hardening.app.ui.components.CommandBlock
import hardening.app.ui.components.DetailRow
import hardening.app.ui.components.EmptyState
import hardening.app.ui.components.InfoBanner
import hardening.app.ui.components.SectionHeader
import hardening.app.ui.navigation.AppScaffold
import hardening.app.ui.navigation.Navigator
import hardening.app.ui.theme.AppTheme
import hardening.app.ui.theme.LocalSpacing
import hardening.core.DomainListFile
import hardening.core.DomainRules
import hardening.core.PrivateDnsProvider
import hardening.core.Status
import hardening.store.LogLevel

/** The Private DNS lint (ADR 0015 §9): a hostname set in Private DNS bypasses a DNS-filtering VPN. */
private const val PRIVATE_DNS_CONTROL = "dns.private-dns-mode"

@Immutable
data class DomainListUi(
    val title: String,
    val summary: String,
    val blockText: String,
    val blockCount: Int,
    val allowText: String?,
    val providerLists: List<String>,
    val privateDns: List<PrivateDnsProvider>,
    /** True when Private DNS is set to a hostname, which overrides RethinkDNS. */
    val privateDnsConflict: Boolean,
)

fun DomainListFile.toUi(privateDnsStatus: Status?) = DomainListUi(
    title = title,
    summary = summary,
    blockText = DomainRules.exportBlock(this),
    blockCount = block.size,
    allowText = if (allow.isEmpty()) null else DomainRules.exportAllow(this),
    providerLists = providerLists,
    privateDns = privateDns,
    privateDnsConflict = privateDnsStatus == Status.FAIL,
)

@Composable
fun DomainListRoute(listId: String, nav: Navigator) {
    val container = appContainer()
    val list = remember(listId) { container.catalogue.list(listId) }
    val audit by container.audit.state.collectAsStateWithLifecycle()
    val status = (audit as? AuditLoad.Ready)?.snapshot?.finding(PRIVATE_DNS_CONTROL)?.status
    val context = LocalContext.current
    AppScaffold(title = "Blocklists", nav = nav) { padding ->
        DomainListScreen(
            list = list?.toUi(status),
            contentPadding = padding,
            onShare = { if (!share(context, it)) container.report(LogLevel.WARNING, "Couldn't share the list", "No app on this phone accepts shared text") },
            onOpenDnsSettings = { if (!openNetworkSettings(context)) container.report(LogLevel.WARNING, "Couldn't open network settings") },
        )
    }
}

@Composable
fun DomainListScreen(
    list: DomainListUi?,
    contentPadding: PaddingValues,
    onShare: (String) -> Unit,
    onOpenDnsSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    if (list == null) {
        EmptyState("List not found", "This list isn't in the catalogue.", modifier.padding(contentPadding))
        return
    }
    Column(modifier.padding(contentPadding).verticalScroll(rememberScrollState())) {
        Text(
            list.summary,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.s),
        )
        if (list.privateDnsConflict) {
            InfoBanner(
                "Private DNS is set to a hostname. It overrides the DNS of a VPN such as RethinkDNS, so its blocklists " +
                    "stop working. Set Private DNS to Off or Automatic if you use RethinkDNS.",
                actionLabel = "Open network settings",
                onAction = onOpenDnsSettings,
            )
        }
        SectionHeader("With RethinkDNS")
        Text(
            "Turn on always-on VPN with \"Block connections without VPN\", keep Private DNS Off or Automatic, " +
                "then in RethinkDNS turn on these lists:",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s),
        )
        list.providerLists.forEach { DetailRow("Blocklist", it) }
        SectionHeader("Block these ${list.blockCount} domains")
        Text(
            "Add them as custom rules in your DNS or firewall app. The app has no internet access. This list ships with it.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s),
        )
        CommandBlock(list.blockText)
        PrimaryButton("Share list", { onShare(list.blockText) }, Modifier.padding(horizontal = spacing.gutter))
        list.allowText?.let { allow ->
            SectionHeader("Never block")
            Text(
                "Samsung updates stop if these are blocked. Add them as allow rules.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s),
            )
            CommandBlock(allow)
        }
        if (list.privateDns.isNotEmpty()) {
            SectionHeader("Without a VPN: Private DNS")
            Text(
                "Choose one provider and type its hostname in Settings › Private DNS. The app doesn't set it for you: " +
                    "a typo there stops all DNS.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s),
            )
            list.privateDns.forEach { p ->
                DetailRow(p.name, p.note)
                CommandBlock(p.hostname)
            }
            SecondaryButton("Open network settings", onOpenDnsSettings, Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s))
        }
    }
}

/** Plain-text share sheet; the user picks where it goes. No permission and no network needed. False if nothing opened. */
private fun share(context: Context, text: String): Boolean {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    return startFirst(context, Intent.createChooser(send, "Share blocklist"))
}

private fun openNetworkSettings(context: Context): Boolean =
    startFirst(context, Intent(Settings.ACTION_WIRELESS_SETTINGS), Intent(Settings.ACTION_SETTINGS))

/** Starts the first intent something can handle; false when none could be opened. */
private fun startFirst(context: Context, vararg intents: Intent): Boolean = intents.any { intent ->
    try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

@Preview(name = "Blocklist light")
@Preview(name = "Blocklist dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DomainListPreview() = AppTheme {
    DomainListScreen(
        list = DomainListFile(
            "l", "Samsung telemetry", "Hosts to block.", block = listOf("dc.dqa.samsung.com"), allow = listOf("*.ospserver.net"),
            providerLists = listOf("HaGeZi Pro"), privateDns = listOf(PrivateDnsProvider("Quad9", "dns.quad9.net", "Malware only.")),
        ).toUi(Status.FAIL),
        contentPadding = PaddingValues(), onShare = {}, onOpenDnsSettings = {},
    )
}
