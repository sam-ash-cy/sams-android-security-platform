package hardening.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import hardening.catalogue.Catalogue

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val controls = loadCatalogue().visible("android", Build.VERSION.SDK_INT, Build.MANUFACTURER)
        setContent {
            MonoTheme {
                Surface(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.padding(16.dp)) {
                        item { Text(getString(R.string.app_name), style = MaterialTheme.typography.headlineMedium) }
                        items(controls, key = { it.id }) { c ->
                            Column(Modifier.padding(vertical = 12.dp)) {
                                Text(c.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    c.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }

    /** Reads the catalogue bundled in the APK assets only (ADR 0010). */
    private fun loadCatalogue(): Catalogue {
        fun read(dir: String) = assets.list(dir).orEmpty().filter { it.endsWith(".json") }.sorted()
            .map { name -> assets.open("$dir/$name").bufferedReader().use { it.readText() } }
        return Catalogue.parse(read("controls"), read("bundles"))
    }
}
