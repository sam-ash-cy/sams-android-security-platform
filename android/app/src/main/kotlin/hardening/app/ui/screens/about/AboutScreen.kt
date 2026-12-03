package hardening.app.ui.screens.about

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import hardening.app.BuildConfig
import hardening.app.ui.components.DetailRow
import hardening.app.ui.components.SectionHeader
import hardening.app.ui.navigation.AppScaffold
import hardening.app.ui.navigation.Navigator
import hardening.app.ui.navigation.Route
import hardening.app.ui.components.NavRow

/** Static page; no ViewModel. */
@Composable
fun AboutScreen(nav: Navigator) {
    AppScaffold(title = "About", nav = nav) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState())) {
            DetailRow("Version", BuildConfig.VERSION_NAME)
            NavRow("App settings", { nav.open(Route.Settings) })
            SectionHeader("Privacy")
            DetailRow("Network", "This app has no internet permission. Nothing it reads leaves the phone.")
            DetailRow("Telemetry", "None. No analytics, crash reporting or ads.")
            SectionHeader("Licences")
            DetailRow("Open source", "Built with AndroidX, Jetpack Compose and Kotlin, under the Apache License 2.0.")
        }
    }
}
