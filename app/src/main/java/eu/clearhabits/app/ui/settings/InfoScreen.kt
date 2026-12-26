package eu.clearhabits.app.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import eu.clearhabits.app.BuildConfig
import eu.clearhabits.app.R
import eu.clearhabits.app.ui.LinkRow
import eu.clearhabits.app.ui.SectionHeading
import eu.clearhabits.app.ui.Subscreen
import eu.clearhabits.app.ui.theme.clearColors

const val SOURCE_URL = "https://github.com/Unharmed1613/clearhabits"

/** Google Play wants the privacy policy linked in the app as well. */
const val PRIVACY_URL = "https://clearapps.eu/clearhabits/privacy.html"

private const val APACHE = "Apache License 2.0"

/** What the app is built with, as its release classpath has it, and under which licence. */
private val LIBRARIES = listOf(
    "Material Symbols" to APACHE,
    "Jetpack Compose, Material 3" to APACHE,
    "AndroidX Activity, Annotation, Arch Core, Autofill, Collection, Concurrent, Core, " +
        "CustomView, DataStore, Emoji2, Graphics, Interpolator, Lifecycle, Navigation, NavigationEvent, " +
        "ProfileInstaller, Room, SavedState, SQLite, Startup, Tracing, VersionedParcelable, " +
        "Window" to APACHE,
    "Kotlin Standard Library" to APACHE,
    "kotlinx.atomicfu, kotlinx.coroutines, kotlinx.serialization" to APACHE,
    "JetBrains Annotations" to APACHE,
    "Guava ListenableFuture" to APACHE,
    "JSpecify" to APACHE,
    "Okio" to APACHE,
    "Google Play services (sign-in to Google Drive)" to "Android Software Development Kit License",
    "Reorderable (Calvin Liang)" to APACHE,
    "Protocol Buffers (AndroidX DataStore)" to "BSD 3-Clause",
)

@Composable
fun InfoScreen(onBack: () -> Unit, onApacheLicense: () -> Unit, onBsdLicense: () -> Unit) {
    val context = LocalContext.current
    Subscreen(stringResource(R.string.info), onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item { Paragraph(stringResource(R.string.app_name)) }
            item { Paragraph(stringResource(R.string.version, BuildConfig.VERSION_NAME)) }
            item { SectionHeading(stringResource(R.string.your_data)) }
            item { Paragraph(stringResource(R.string.your_data_text)) }
            item { LinkRow(stringResource(R.string.privacy_policy), PRIVACY_URL) { openPage(context, PRIVACY_URL) } }
            item { SectionHeading(stringResource(R.string.license)) }
            item { Paragraph(stringResource(R.string.license_statement)) }
            item { LinkRow(stringResource(R.string.source_code), SOURCE_URL) { openPage(context, SOURCE_URL) } }
            item { SectionHeading(stringResource(R.string.libraries)) }
            items(LIBRARIES) { (name, licence) -> Paragraph("$name\n$licence") }
            item { LinkRow(stringResource(R.string.license_apache), onClick = onApacheLicense) }
            item { LinkRow(stringResource(R.string.license_bsd), onClick = onBsdLicense) }
        }
    }
}

/** A licence text that ships with the app, so that it can be read offline. */
@Composable
fun LicenseScreen(title: Int, text: Int, onBack: () -> Unit) {
    val resources = LocalResources.current
    val paragraphs = remember(text) {
        licenseParagraphs(resources.openRawResource(text).bufferedReader().use { it.readText() })
    }
    Subscreen(stringResource(title), onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) { items(paragraphs) { Paragraph(it) } }
    }
}

/**
 * The file breaks its lines for a wide page; the screen breaks them anew. Only a bullet keeps the
 * line to itself.
 */
private fun licenseParagraphs(raw: String): List<String> = raw
    .split(Regex("\\r?\\n\\s*\\n"))
    .map {
        it.trim()
            .replace(Regex("\\s*\\n\\s*(?=\\* )"), "\n")
            .replace(Regex("[ \\t\\r]*\\n(?!\\* )\\s*"), " ")
    }
    .filter { it.isNotEmpty() }

/** Nothing happens without a browser; the address is there to read. */
private fun openPage(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        // Not a fault of the app, and nothing it could put right.
    }
}

@Composable
private fun Paragraph(text: String) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = clearColors.body,
    )
}
