package org.mupl.app.ui

import android.app.Activity
import android.os.Build
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RawRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.mupl.app.BuildConfig
import org.mupl.app.R
import org.mupl.app.settings.AppLocales
import org.mupl.app.settings.ThemeMode

private const val REPO_URL = "https://github.com/g0nd0l4/mupl"

/** Third-party libraries bundled in the APK. Keep in sync with app/build.gradle.kts dependencies. */
private val OSS_LIBRARIES = listOf(
    "AndroidX Core, Activity, Lifecycle" to "https://developer.android.com/jetpack/androidx",
    "Jetpack Compose (UI, Material 3, Material Icons)" to "https://developer.android.com/jetpack/compose",
    "AndroidX Media3 (ExoPlayer, Session, OkHttp data source, Extractor)" to "https://github.com/androidx/media",
    "OkHttp" to "https://github.com/square/okhttp",
    "Kotlin standard library, kotlinx.coroutines, kotlinx.serialization" to "https://github.com/JetBrains/kotlin",
    "Coil" to "https://github.com/coil-kt/coil",
    "Guava (ListenableFuture, via Media3)" to "https://github.com/google/guava",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val settings = vm.settings
    val themeMode by settings.themeMode.collectAsStateWithLifecycle()
    val dynamic by settings.dynamicColor.collectAsStateWithLifecycle()
    val keepOriginal by settings.keepOriginal.collectAsStateWithLifecycle()
    val storage by vm.storage.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(Unit) { vm.refreshStorage() }

    var languageDialog by remember { mutableStateOf(false) }
    var themeDialog by remember { mutableStateOf(false) }
    var exportDialog by remember { mutableStateOf(false) }
    var includeAudio by remember { mutableStateOf(true) }
    var textDialog by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var ossDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let { vm.exportBackup(it, includeAudio) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.importBackup(it) }
    }

    val currentLocale = remember { AppLocales.current(ctx) }
    val themeLabel = stringResource(
        when (themeMode) {
            ThemeMode.SYSTEM -> R.string.theme_system
            ThemeMode.LIGHT -> R.string.theme_light
            ThemeMode.DARK -> R.string.theme_dark
        }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back)) }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState())) {
            // Language
            Section(stringResource(R.string.settings_language))
            ListItem(
                headlineContent = { Text(currentLocale?.let(AppLocales::displayName) ?: stringResource(R.string.settings_language_system)) },
                modifier = Modifier.clickable { languageDialog = true },
            )

            // Appearance
            Section(stringResource(R.string.settings_section_appearance))
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_theme)) },
                supportingContent = { Text(themeLabel) },
                modifier = Modifier.clickable { themeDialog = true },
            )
            val dynamicSupported = Build.VERSION.SDK_INT >= 31
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_dynamic_color)) },
                supportingContent = { Text(stringResource(R.string.settings_dynamic_color_desc)) },
                trailingContent = { Switch(checked = dynamic && dynamicSupported, onCheckedChange = null, enabled = dynamicSupported) },
                modifier = Modifier.clickable(enabled = dynamicSupported) { settings.setDynamicColor(!dynamic) },
            )

            // Saving and storage
            Section(stringResource(R.string.settings_section_saving))
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_keep_original)) },
                supportingContent = {
                    Text(stringResource(if (keepOriginal) R.string.settings_keep_original_on else R.string.settings_keep_original_off))
                },
                trailingContent = { Switch(checked = keepOriginal, onCheckedChange = null) },
                modifier = Modifier.clickable { settings.setKeepOriginal(!keepOriginal) },
            )
            val measuring = stringResource(R.string.settings_storage_measuring)
            fun size(bytes: Long) = if (bytes < 0) measuring else Formatter.formatShortFileSize(ctx, bytes)
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_storage_saved, size(storage.savedBytes))) },
                supportingContent = { Text(stringResource(R.string.settings_storage_cache, size(storage.cacheBytes))) },
                trailingContent = { OutlinedButton(onClick = vm::clearCache) { Text(stringResource(R.string.settings_clear_cache)) } },
            )

            // Backup
            Section(stringResource(R.string.settings_section_backup))
            Text(
                stringResource(R.string.settings_backup_desc),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { exportDialog = true }) { Text(stringResource(R.string.menu_export_backup)) }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream")) }) {
                    Text(stringResource(R.string.menu_import_backup))
                }
            }

            // About
            Section(stringResource(R.string.settings_section_about))
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_version)) },
                supportingContent = { Text(stringResource(R.string.version_format, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)) },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_source_code)) },
                supportingContent = { Text(REPO_URL) },
                modifier = Modifier.clickable { uriHandler.openUri(REPO_URL) },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_data_sources)) },
                supportingContent = {
                    Column {
                        Text(stringResource(R.string.credit_4chan), Modifier.clickable { uriHandler.openUri("https://www.4chan.org/") })
                        Text(stringResource(R.string.credit_vip), Modifier.clickable { uriHandler.openUri("https://www.vipvgm.net/") })
                    }
                },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_disclaimer)) },
                supportingContent = { Text(stringResource(R.string.disclaimer_text)) },
            )
            val licenseTitle = stringResource(R.string.settings_license)
            ListItem(
                headlineContent = { Text(licenseTitle) },
                supportingContent = { Text(stringResource(R.string.settings_license_value)) },
                modifier = Modifier.clickable { textDialog = licenseTitle to R.raw.license_mit },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_oss_licenses)) },
                supportingContent = { Text(stringResource(R.string.settings_oss_licenses_desc)) },
                modifier = Modifier.clickable { ossDialog = true },
            )
        }
    }

    if (languageDialog) {
        val options: List<String?> = listOf<String?>(null) + AppLocales.supported
        ChoiceDialog(
            title = stringResource(R.string.settings_language),
            options = options,
            selected = currentLocale?.let { cur -> options.firstOrNull { it != null && it.equals(cur, ignoreCase = true) } ?: cur },
            label = { it?.let(AppLocales::displayName) ?: stringResource(R.string.settings_language_system) },
            onPick = { tag ->
                languageDialog = false
                if (tag != currentLocale) (ctx as? Activity)?.let { AppLocales.set(it, tag) }
            },
            onDismiss = { languageDialog = false },
        )
    }
    if (themeDialog) {
        ChoiceDialog(
            title = stringResource(R.string.settings_theme),
            options = ThemeMode.entries,
            selected = themeMode,
            label = {
                stringResource(
                    when (it) {
                        ThemeMode.SYSTEM -> R.string.theme_system
                        ThemeMode.LIGHT -> R.string.theme_light
                        ThemeMode.DARK -> R.string.theme_dark
                    }
                )
            },
            onPick = { settings.setThemeMode(it); themeDialog = false },
            onDismiss = { themeDialog = false },
        )
    }
    if (exportDialog) {
        AlertDialog(
            onDismissRequest = { exportDialog = false },
            title = { Text(stringResource(R.string.menu_export_backup)) },
            text = {
                Column {
                    Text(stringResource(R.string.export_dialog_body))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeAudio, onCheckedChange = { includeAudio = it })
                        Text(stringResource(R.string.export_include_audio))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { exportDialog = false; exportLauncher.launch("mupl-backup.zip") }) {
                    Text(stringResource(R.string.action_export))
                }
            },
            dismissButton = { TextButton(onClick = { exportDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    textDialog?.let { (title, raw) -> RawTextDialog(title, raw, onDismiss = { textDialog = null }) }
    if (ossDialog) {
        AlertDialog(
            onDismissRequest = { ossDialog = false },
            title = { Text(stringResource(R.string.settings_oss_licenses)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OSS_LIBRARIES.forEach { (name, url) ->
                        ListItem(
                            headlineContent = { Text(name) },
                            supportingContent = { Text("Apache License 2.0") },
                            modifier = Modifier.clickable { uriHandler.openUri(url) },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { ossDialog = false; textDialog = "Apache License 2.0" to R.raw.license_apache_2_0 }) {
                    Text("Apache License 2.0")
                }
            },
            dismissButton = { TextButton(onClick = { ossDialog = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }
}

@Composable
private fun Section(title: String) {
    HorizontalDivider(Modifier.padding(top = 8.dp))
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = option == selected, role = Role.RadioButton) { onPick(option) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == selected, onClick = null)
                        Text(label(option), Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun RawTextDialog(title: String, @RawRes raw: Int, onDismiss: () -> Unit) {
    val res = LocalResources.current
    val text = remember(raw) { res.openRawResource(raw).bufferedReader().use { it.readText() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            SelectionContainer {
                // 라이선스 원문은 고정폭으로 줄바꿈되어 있어, 접지 않고 가로 스크롤로 보여 준다
                Text(
                    text.trimIndent(),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    softWrap = false,
                    modifier = Modifier.verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}
