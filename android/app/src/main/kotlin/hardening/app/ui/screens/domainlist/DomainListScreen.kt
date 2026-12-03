package hardening.app.ui.screens.domainlist

import hardening.app.ui.components.PrimaryButton
import hardening.app.ui.components.SecondaryButton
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
import hardening.app.ui.startFirst
import hardening.app.ui.components.Paragraph
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import hardening.app.R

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
    val ui = list?.toUi(status)
    AppScaffold(title = ui?.title ?: stringResource(R.string.domain_list_fallback_title), nav = nav) { padding ->
        DomainListScreen(
            list = ui,
            contentPadding = padding,
            onShare = { if (!share(context, it)) container.log.report(LogLevel.WARNING, "Couldn't share the list", "No app on this phone accepts shared text") },
            onOpenDnsSettings = { if (!openNetworkSettings(context)) container.log.report(LogLevel.WARNING, "Couldn't open network settings") },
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
        EmptyState(stringResource(R.string.domain_list_missing_title), stringResource(R.string.domain_list_missing_body), modifier.padding(contentPadding))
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
                stringResource(R.string.domain_list_private_dns_conflict),
                actionLabel = stringResource(R.string.domain_list_open_network_settings),
                onAction = onOpenDnsSettings,
            )
        }
        SectionHeader(stringResource(R.string.domain_list_rethink_header))
        Paragraph(stringResource(R.string.domain_list_rethink_body))
        val blocklist = stringResource(R.string.domain_list_blocklist)
        list.providerLists.forEach { DetailRow(blocklist, it) }
        SectionHeader(pluralStringResource(R.plurals.domain_list_block_header, list.blockCount, list.blockCount))
        Paragraph(stringResource(R.string.domain_list_block_body))
        CommandBlock(list.blockText)
        PrimaryButton(stringResource(R.string.domain_list_share), { onShare(list.blockText) }, Modifier.padding(horizontal = spacing.gutter))
        list.allowText?.let { allow ->
            SectionHeader(stringResource(R.string.domain_list_allow_header))
            Paragraph(stringResource(R.string.domain_list_allow_body))
            CommandBlock(allow)
        }
        if (list.privateDns.isNotEmpty()) {
            SectionHeader(stringResource(R.string.domain_list_private_dns_header))
            Paragraph(stringResource(R.string.domain_list_private_dns_body))
            list.privateDns.forEach { p ->
                DetailRow(p.name, p.note)
                CommandBlock(p.hostname)
            }
            SecondaryButton(stringResource(R.string.domain_list_open_network_settings), onOpenDnsSettings, Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s))
        }
    }
}

/** Plain-text share sheet; the user picks where it goes. No permission and no network needed. False if nothing opened. */
private fun share(context: Context, text: String): Boolean {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    return startFirst(context, Intent.createChooser(send, context.getString(R.string.domain_list_share_chooser)))
}

private fun openNetworkSettings(context: Context): Boolean =
    startFirst(context, Intent(Settings.ACTION_WIRELESS_SETTINGS), Intent(Settings.ACTION_SETTINGS))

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
