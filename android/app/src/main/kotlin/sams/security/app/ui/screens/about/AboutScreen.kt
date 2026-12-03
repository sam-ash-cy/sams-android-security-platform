package sams.security.app.ui.screens.about

import androidx.compose.ui.res.stringResource
import sams.security.app.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import sams.security.app.BuildConfig
import sams.security.app.ui.components.DetailRow
import sams.security.app.ui.components.SectionHeader
import sams.security.app.ui.navigation.AppScaffold
import sams.security.app.ui.navigation.Navigator
import sams.security.app.ui.navigation.Route
import sams.security.app.ui.components.NavRow

/** Static page; no ViewModel. */
@Composable
fun AboutScreen(nav: Navigator) {
    AppScaffold(title = stringResource(R.string.about_title), nav = nav) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState())) {
            DetailRow(stringResource(R.string.about_version), BuildConfig.VERSION_NAME)
            NavRow(stringResource(R.string.about_app_settings), { nav.open(Route.Settings) })
            SectionHeader(stringResource(R.string.about_privacy))
            DetailRow(stringResource(R.string.about_network), stringResource(R.string.about_network_body))
            DetailRow(stringResource(R.string.about_telemetry), stringResource(R.string.about_telemetry_body))
            SectionHeader(stringResource(R.string.about_licences))
            DetailRow(stringResource(R.string.about_open_source), stringResource(R.string.about_open_source_body))
        }
    }
}
