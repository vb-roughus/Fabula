package app.fabula.ui.settings

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PeopleAlt
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.fabula.FabulaApp
import app.fabula.data.AppUpdateCheckDto
import app.fabula.data.AppUpdateConfigDto
import app.fabula.data.FabulaRepository
import app.fabula.data.formatFileSize
import app.fabula.data.installedVersion
import app.fabula.data.ServerUpdateCheckDto
import app.fabula.data.ServerUpdateInfoDto
import app.fabula.data.ServerUpdateState
import app.fabula.data.ServerUpdateStatusDto
import app.fabula.data.UpdateAppConfigRequest
import app.fabula.ui.LocalContentBottomInset
import java.io.File
import kotlinx.coroutines.launch

/** A settings sub-page. `null` = the top-level category menu. */
private enum class SettingsSection(val title: String) {
    Appearance("Darstellung"),
    Server("Server"),
    Playback("Wiedergabe"),
    Downloads("Downloads"),
    AppUpdate("App-Update"),
    Diagnostics("Diagnose")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    repository: FabulaRepository,
    onDone: () -> Unit,
    onManageSeries: () -> Unit,
    onOpenBook: (Int) -> Unit,
    onManageUsers: () -> Unit,
    /** Opens a sub-page straight away; used by the update banner. */
    initialSection: String? = null
) {
    // Cached flag, so the admin entries don't vanish while offline. The server
    // enforces the restriction; this only decides what is offered.
    val isAdmin by repository.isAdmin.collectAsState(initial = false)
    // Which sub-page is open; null shows the category menu. Survives rotation.
    var section by rememberSaveable {
        mutableStateOf(
            when (initialSection) {
                "update" -> SettingsSection.AppUpdate
                else -> null
            }
        )
    }

    // Hardware back inside a sub-page returns to the menu instead of leaving.
    BackHandler(enabled = section != null) { section = null }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(section?.title ?: "Einstellungen") },
                navigationIcon = {
                    IconButton(onClick = { if (section != null) section = null else onDone() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = Color.Transparent,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0.dp)
    ) { insets ->
        // Extend the scrollable content past the translucent bottom nav bar so
        // the last items can scroll fully into view.
        val bottomInset = LocalContentBottomInset.current.calculateBottomPadding()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(if (section == null) 4.dp else 16.dp)
        ) {
            when (section) {
                null -> {
                    SettingsMenuItem(Icons.Filled.Palette, "Darstellung", "Hell, Dunkel, System") {
                        section = SettingsSection.Appearance
                    }
                    SettingsMenuItem(
                        Icons.Filled.Dns,
                        "Server",
                        // The update lives on that page, for admins.
                        if (isAdmin) "Adresse & Server-Update" else "Server-URL"
                    ) {
                        section = SettingsSection.Server
                    }
                    SettingsMenuItem(Icons.Filled.Bedtime, "Wiedergabe", "Schlaf-Timer") {
                        section = SettingsSection.Playback
                    }
                    SettingsMenuItem(Icons.Filled.DownloadForOffline, "Downloads", "Offline verfügbare Hörbücher") {
                        section = SettingsSection.Downloads
                    }
                    // Admin-only: changing the catalogue affects every user.
                    if (isAdmin) {
                        SettingsMenuItem(
                            Icons.AutoMirrored.Filled.LibraryBooks,
                            "Serien verwalten",
                            "Reihenfolge & Zuordnung",
                            onManageSeries
                        )
                        SettingsMenuItem(
                            Icons.Filled.PeopleAlt,
                            "Benutzer verwalten",
                            "Konten, Rechte, Passwörter",
                            onManageUsers
                        )
                    }
                    SettingsMenuItem(Icons.Filled.SystemUpdate, "App-Update", "Version & Aktualisierung") {
                        section = SettingsSection.AppUpdate
                    }
                    SettingsMenuItem(Icons.Filled.BugReport, "Diagnose", "Fehlerprotokoll") {
                        section = SettingsSection.Diagnostics
                    }
                }
                SettingsSection.Appearance -> AppearanceSection(repository)
                SettingsSection.Server -> ServerSection(repository, isAdmin)
                SettingsSection.Playback -> PlaybackSection(repository)
                SettingsSection.Downloads -> DownloadsSection(repository, onOpenBook)
                SettingsSection.AppUpdate -> AppUpdateSection(repository)
                SettingsSection.Diagnostics -> DiagnoseSection(repository)
            }
        }
    }
}

@Composable
private fun SettingsMenuItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline
        )
    }
}

@Composable
private fun ServerSection(repository: FabulaRepository, isAdmin: Boolean) {
    val storedUrl by repository.baseUrlFlow.collectAsState(initial = "")
    var url by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(storedUrl) {
        if (url.isBlank() && storedUrl.isNotBlank()) url = storedUrl
    }

    OutlinedTextField(
        value = url,
        onValueChange = { url = it },
        label = { Text("Server-URL") },
        placeholder = { Text("http://192.168.1.20:5075") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Text(
        "Die URL, unter der dein Fabula-Server erreichbar ist. Wenn du den Port weglässt, wird 80 verwendet.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.outline
    )
    Button(
        enabled = url.isNotBlank(),
        onClick = {
            scope.launch {
                val normalised = FabulaRepository.normaliseBaseUrl(url) ?: return@launch
                repository.setBaseUrl(normalised)
            }
        }
    ) { Text("Server speichern") }

    // Admin-only: installing a new server version affects everyone. The server
    // enforces that; this only decides what is offered.
    if (isAdmin) {
        HorizontalDivider()
        Text("Server-Update", style = MaterialTheme.typography.titleMedium)
        ServerUpdateSection(repository)
    }
}

@Composable
private fun PlaybackSection(repository: FabulaRepository) {
    val sleepRepeatEnabled by repository.sleepRepeatEnabled.collectAsState(initial = true)
    val sleepWakeMinutes by repository.sleepRepeatUntilMinutes.collectAsState(initial = 7 * 60)
    val sleepTimerMinutes by repository.sleepTimerMinutes.collectAsState(initial = 30)
    var wakeText by remember { mutableStateOf("") }
    var wakeError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(sleepWakeMinutes) {
        // Only sync from prefs if the user isn't currently editing.
        if (wakeText.isBlank() || parseHhMm(wakeText) == sleepWakeMinutes) {
            wakeText = formatHhMm(sleepWakeMinutes)
        }
    }

    Text("Schlaf-Timer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

    // Duration picker in 5-minute steps.
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Dauer", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Wie lange der Timer läuft, wenn du ihn im Player startest.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
        OutlinedButton(
            enabled = sleepTimerMinutes > 5,
            onClick = { scope.launch { repository.setSleepTimerMinutes(sleepTimerMinutes - 5) } }
        ) { Text("−5") }
        Text(
            "$sleepTimerMinutes min",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.width(72.dp)
        )
        OutlinedButton(
            enabled = sleepTimerMinutes < 240,
            onClick = { scope.launch { repository.setSleepTimerMinutes(sleepTimerMinutes + 5) } }
        ) { Text("+5") }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Automatisch wiederholen", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Setzt den Timer beim Wiederaufnehmen der Wiedergabe neu, bis die Aufwach-Uhrzeit erreicht ist.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
        Switch(
            checked = sleepRepeatEnabled,
            onCheckedChange = { value ->
                scope.launch { repository.setSleepRepeatEnabled(value) }
            }
        )
    }

    OutlinedTextField(
        value = wakeText,
        onValueChange = {
            wakeText = it
            wakeError = null
        },
        label = { Text("Aufwach-Uhrzeit (HH:MM)") },
        singleLine = true,
        enabled = sleepRepeatEnabled,
        isError = wakeError != null,
        supportingText = {
            wakeError?.let { Text(it) }
                ?: Text(
                    "Standard: 07:00",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
        },
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedButton(
        enabled = sleepRepeatEnabled,
        onClick = {
            val parsed = parseHhMm(wakeText)
            if (parsed == null) {
                wakeError = "Format HH:MM, z. B. 07:00"
            } else {
                wakeError = null
                scope.launch { repository.setSleepRepeatUntilMinutes(parsed) }
            }
        }
    ) { Text("Aufwach-Uhrzeit speichern") }
}

/**
 * Server self-update.
 *
 * The awkward part is the middle: the server stops answering while the
 * installer swaps its files, and the first failed request sets the offline
 * latch, which refuses requests until its cooling-off period is up -- far
 * longer than the wait here should take. So the wait loop reconnects through
 * [FabulaRepository.probeServer], which is allowed past the latch, and treats a
 * failure as "restarting" rather than as lost connection.
 */
@Composable
private fun ServerUpdateSection(repository: FabulaRepository) {
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<ServerUpdateInfoDto?>(null) }
    var status by remember { mutableStateOf<ServerUpdateStatusDto?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var checkMessage by remember { mutableStateOf<ServerUpdateCheckDto?>(null) }
    var checking by remember { mutableStateOf(false) }
    var restarting by remember { mutableStateOf(false) }
    var confirmOpen by remember { mutableStateOf(false) }

    suspend fun loadInfo() {
        runCatching {
            val api = repository.apiOrNull() ?: error("Kein Server konfiguriert.")
            api.getServerUpdate()
        }.fold(
            onSuccess = { info = it; status = it.status; loadError = null },
            onFailure = { t ->
                if (t is kotlinx.coroutines.CancellationException) throw t
                repository.logFailure("ServerUpdate.info", t)
                loadError = t.message ?: "Abfrage fehlgeschlagen"
            }
        )
    }

    LaunchedEffect(Unit) { loadInfo() }

    val state = status?.state ?: ServerUpdateState.Idle
    val busy = state == ServerUpdateState.Downloading ||
        state == ServerUpdateState.Verifying ||
        state == ServerUpdateState.Installing

    // Follows an update to its end. Bounded rather than endless: the server
    // gives its own verdict after 15 minutes, and re-opening this page picks
    // that up -- a loop running forever behind the user's back would not.
    suspend fun followUntilSettled() {
        repeat(150) {  // 150 x 2 s = 5 minutes
            kotlinx.coroutines.delay(2000)
            val fresh = runCatching {
                val api = repository.apiOrNull() ?: return@runCatching null
                api.getServerUpdateStatus()
            }.getOrNull()

            if (fresh == null) {
                // Gone: this is the normal middle of a successful update. The
                // probe is what clears the latch the failure just set.
                restarting = true
                runCatching { repository.probeServer() }
                return@repeat
            }

            restarting = false
            status = fresh
            if (fresh.state == ServerUpdateState.Succeeded || fresh.state == ServerUpdateState.Failed) {
                loadInfo()
                return
            }
        }
    }

    Text(
        "Installiert den Windows-Installer aus den Releases direkt auf dem Server.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.outline
    )

    Text(
        "Installiert: ${info?.currentVersion ?: "unbekannt"}" +
            (info?.latestVersion?.let { " · Verfügbar: $it" } ?: ""),
        style = MaterialTheme.typography.bodyMedium
    )

    if (info?.available == true) {
        Text(
            "Update verfügbar.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
    }

    val notSupported = info?.let { !it.supported } == true
    if (notSupported) {
        Text(
            info?.unsupportedReason ?: "Selbst-Update hier nicht möglich.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline
        )
    } else {
        Text(
            "Der Dienst wird dabei gestoppt und neu gestartet – laufende Wiedergabe " +
                "bricht für etwa eine halbe Minute ab.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline
        )
        Button(
            onClick = { confirmOpen = true },
            enabled = !busy && info?.available == true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (busy) "Aktualisiert…" else "Jetzt aktualisieren")
        }
        OutlinedButton(
            onClick = {
                scope.launch {
                    checking = true
                    checkMessage = runCatching {
                        val api = repository.apiOrNull() ?: error("Kein Server konfiguriert.")
                        api.checkServerUpdateNow()
                    }.fold(
                        onSuccess = { it },
                        onFailure = { t ->
                            if (t is kotlinx.coroutines.CancellationException) throw t
                            repository.logFailure("ServerUpdate.check", t)
                            ServerUpdateCheckDto(
                                configured = true,
                                ok = false,
                                message = t.message ?: "Prüfung fehlgeschlagen"
                            )
                        }
                    )
                    loadInfo()
                    checking = false
                }
            },
            enabled = !checking && !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (checking) "Suche…" else "Nach Update suchen")
        }
    }

    if (restarting) {
        Text(
            "Server startet neu… Sobald er wieder antwortet, erscheint hier das Ergebnis.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline
        )
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    } else {
        status?.message?.let { message ->
            if (state != ServerUpdateState.Idle) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = when (state) {
                        ServerUpdateState.Failed -> MaterialTheme.colorScheme.error
                        ServerUpdateState.Succeeded -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outline
                    }
                )
            }
        }
    }

    checkMessage?.let { c ->
        Text(
            c.message,
            style = MaterialTheme.typography.bodySmall,
            color = if (c.ok) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.error
        )
    }

    loadError?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }

    if (confirmOpen) {
        AlertDialog(
            onDismissRequest = { confirmOpen = false },
            title = { Text("Server aktualisieren?") },
            text = {
                Text(
                    "Auf Version ${info?.latestVersion ?: "?"} aktualisieren. Der Dienst wird " +
                        "gestoppt und neu gestartet; laufende Wiedergabe bricht ab."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmOpen = false
                    scope.launch {
                        checkMessage = null
                        runCatching {
                            val api = repository.apiOrNull() ?: error("Kein Server konfiguriert.")
                            api.startServerUpdate()
                        }.fold(
                            onSuccess = { status = it },
                            onFailure = { t ->
                                if (t is kotlinx.coroutines.CancellationException) throw t
                                repository.logFailure("ServerUpdate.start", t)
                                loadError = t.message ?: "Start fehlgeschlagen"
                            }
                        )
                        if (loadError == null) followUntilSettled()
                    }
                }) { Text("Aktualisieren") }
            },
            dismissButton = {
                TextButton(onClick = { confirmOpen = false }) { Text("Abbrechen") }
            }
        )
    }
}

private sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val version: app.fabula.data.AppVersionDto) : UpdateUiState
    /** [total] is 0 when the server didn't report a length -- the bar is then
     *  indeterminate rather than stuck at zero. */
    data class Downloading(val done: Long, val total: Long) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

/**
 * The release description, collapsed until asked for.
 *
 * Collapsed by default because the interesting part of an update screen is the
 * button, not the changelog -- but the changelog is what answers "should I?",
 * so it belongs one tap away rather than on another screen.
 *
 * Rendered as plain text: the text arrives as Markdown from GitHub, and a
 * renderer for it would be a dependency and a whole class of layout bugs for
 * something read once per release. Draws nothing at all when the server sent no
 * notes -- an older server, or a release without a description.
 */
@Composable
private fun ReleaseNotes(notes: String?) {
    val text = notes?.trim().orEmpty()
    if (text.isEmpty()) return

    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Änderungen",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.KeyboardArrowUp
                else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (expanded) "Änderungen einklappen"
                else "Änderungen anzeigen",
                tint = MaterialTheme.colorScheme.outline
            )
        }
        if (expanded) {
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
    }
}

@Composable
private fun AppUpdateSection(repository: FabulaRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }

    val (ownCode, ownName) = remember(context) { installedVersion(context) }

    // The app already checked at startup, and the banner that brought the user
    // here was built from it. Adopting that result means the page opens with
    // the update and its notes in front of them rather than a button to press.
    val alreadyKnown by repository.appUpdateBanner.collectAsState(initial = null)
    LaunchedEffect(alreadyKnown) {
        val known = alreadyKnown
        if (known != null && state is UpdateUiState.Idle) {
            state = UpdateUiState.Available(known)
        }
    }

    // Admin-only server-side update configuration (repo + token) and tester.
    var isAdmin by remember { mutableStateOf(false) }
    var config by remember { mutableStateOf<AppUpdateConfigDto?>(null) }
    var repoText by remember { mutableStateOf("") }
    var tokenText by remember { mutableStateOf("") }
    var configSaving by remember { mutableStateOf(false) }
    var configMsg by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<AppUpdateCheckDto?>(null) }

    LaunchedEffect(Unit) {
        val api = repository.apiOrNull() ?: return@LaunchedEffect
        isAdmin = runCatching { repository.me()?.isAdmin == true }.getOrDefault(false)
        if (isAdmin) {
            runCatching { api.getUpdateConfig() }.onSuccess { c ->
                config = c
                repoText = c.repo ?: ""
            }
        }
    }

    Text(
        "Installiert: $ownName (Build $ownCode)",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.outline
    )

    when (val s = state) {
        is UpdateUiState.Available -> {
            Text(
                "Neue Version verfügbar: ${s.version.versionName} (Build ${s.version.versionCode})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
            ReleaseNotes(s.version.notes)
            Button(
                onClick = {
                    state = UpdateUiState.Downloading(0L, 0L)
                    scope.launch {
                        val result = runCatching {
                            val api = repository.apiOrNull()
                                ?: throw IllegalStateException("Kein Server konfiguriert.")
                            val apk = downloadApkToCache(context, api) { done, total ->
                                state = UpdateUiState.Downloading(done, total)
                            }
                            launchInstaller(context, apk)
                        }
                        state = result.fold(
                            onSuccess = { UpdateUiState.Available(s.version) },
                            onFailure = { t ->
                                if (t is kotlinx.coroutines.CancellationException) throw t
                                repository.logFailure("AppUpdate.download", t)
                                UpdateUiState.Error(t.message ?: "Download fehlgeschlagen")
                            }
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Herunterladen & installieren") }
        }
        is UpdateUiState.Downloading -> {
            Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                Text("Wird heruntergeladen…")
            }
            if (s.total > 0L) {
                LinearProgressIndicator(
                    progress = { (s.done.toFloat() / s.total).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "${formatFileSize(s.done)} von ${formatFileSize(s.total)}" +
                        " · ${(s.done * 100 / s.total).coerceIn(0, 100)} %",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    "${formatFileSize(s.done)} geladen",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
        else -> {
            OutlinedButton(
                enabled = state != UpdateUiState.Checking,
                onClick = {
                    state = UpdateUiState.Checking
                    scope.launch {
                        state = runCatching {
                            val api = repository.apiOrNull()
                                ?: throw IllegalStateException("Kein Server konfiguriert.")
                            api.getAppVersion()
                        }.fold(
                            onSuccess = { latest ->
                                if (latest.versionCode > ownCode) UpdateUiState.Available(latest)
                                else UpdateUiState.UpToDate
                            },
                            onFailure = { t ->
                                if (t is kotlinx.coroutines.CancellationException) throw t
                                if (t is retrofit2.HttpException && t.code() == 404) {
                                    UpdateUiState.Error("Der Server kennt noch keine App-Version (Update-Spiegel nicht konfiguriert oder noch kein Release).")
                                } else {
                                    repository.logFailure("AppUpdate.check", t)
                                    UpdateUiState.Error(t.message ?: "Prüfung fehlgeschlagen")
                                }
                            }
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (state == UpdateUiState.Checking) "Prüfe…" else "Auf Updates prüfen")
            }
            when (val st = state) {
                UpdateUiState.UpToDate -> Text(
                    "Du bist auf dem neuesten Stand.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
                is UpdateUiState.Error -> Text(
                    st.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                else -> Unit
            }
        }
    }

    if (isAdmin) {
        Spacer(Modifier.height(4.dp))
        Text(
            "Server-Konfiguration",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            "Legt fest, aus welchem GitHub-Repository der Server neue App-Versionen " +
                "spiegelt. Wird sofort übernommen (kein Neustart nötig).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline
        )
        OutlinedTextField(
            value = repoText,
            onValueChange = { repoText = it; configMsg = null },
            label = { Text("GitHub-Repository (owner/name)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = tokenText,
            onValueChange = { tokenText = it; configMsg = null },
            label = { Text("GitHub-Token") },
            placeholder = {
                Text(
                    if (config?.hasToken == true) "•••• gesetzt – leer lassen = unverändert"
                    else "nur für privates Repo"
                )
            },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                enabled = !configSaving,
                onClick = {
                    configSaving = true
                    configMsg = null
                    scope.launch {
                        val res = runCatching {
                            val api = repository.apiOrNull()
                                ?: throw IllegalStateException("Kein Server konfiguriert.")
                            api.setUpdateConfig(
                                UpdateAppConfigRequest(
                                    repo = repoText.trim().ifBlank { null },
                                    token = tokenText.trim().ifBlank { null }
                                )
                            )
                        }
                        configSaving = false
                        res.onSuccess { c ->
                            config = c
                            repoText = c.repo ?: ""
                            tokenText = ""
                            configMsg = "Gespeichert."
                        }.onFailure { t ->
                            if (t is kotlinx.coroutines.CancellationException) throw t
                            repository.logFailure("AppUpdate.setConfig", t)
                            configMsg = t.message ?: "Speichern fehlgeschlagen"
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            ) { Text(if (configSaving) "Speichere…" else "Speichern") }

            OutlinedButton(
                enabled = !testing,
                onClick = {
                    testing = true
                    testResult = null
                    scope.launch {
                        val res = runCatching {
                            val api = repository.apiOrNull()
                                ?: throw IllegalStateException("Kein Server konfiguriert.")
                            api.checkUpdateNow()
                        }
                        testing = false
                        res.onSuccess { testResult = it }
                            .onFailure { t ->
                                if (t is kotlinx.coroutines.CancellationException) throw t
                                repository.logFailure("AppUpdate.checkNow", t)
                                testResult = AppUpdateCheckDto(
                                    configured = true,
                                    ok = false,
                                    message = t.message ?: "Test fehlgeschlagen"
                                )
                            }
                    }
                },
                modifier = Modifier.weight(1f)
            ) { Text(if (testing) "Teste…" else "Verbindung testen") }
        }
        configMsg?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
        testResult?.let {
            Text(
                it.message,
                style = MaterialTheme.typography.bodySmall,
                color = if (it.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
        }
    }
}

/** Installed versionCode/versionName, robust across API levels (minSdk 26). */
/**
 * Streams the APK from the server into cacheDir/updates/fabula.apk, reporting
 * (bytesWritten, totalBytes) as it goes. `total` is 0 when the server didn't
 * report a length -- OkHttp also reports -1 if it had to decompress -- and the
 * caller then shows an indeterminate bar.
 *
 * Copies by hand rather than with copyTo, which reports nothing.
 */
private suspend fun downloadApkToCache(
    context: Context,
    api: app.fabula.data.FabulaApi,
    onProgress: (done: Long, total: Long) -> Unit
): File =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(dir, "fabula.apk")
        api.downloadApk().use { body ->
            val total = body.contentLength().coerceAtLeast(0L)
            onProgress(0L, total)
            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var written = 0L
                    var lastEmit = 0L
                    var lastBytes = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        written += read
                        // Throttled like the audio downloader: emitting per
                        // buffer would flood recomposition for no visible gain.
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 250L || written - lastBytes >= 512L * 1024L) {
                            lastEmit = now
                            lastBytes = written
                            onProgress(written, total)
                        }
                    }
                    output.flush()
                    onProgress(written, total)
                }
            }
        }
        target
    }

/** Hands the downloaded APK to the system package installer. Android asks for
 *  the "Install unknown apps" permission for Fabula on first use. */
private fun launchInstaller(context: Context, apk: File) {
    val uri = androidx.core.content.FileProvider.getUriForFile(
        context, "${context.packageName}.logs", apk
    )
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

@Composable
private fun AppearanceSection(repository: FabulaRepository) {
    val mode by repository.themeMode.collectAsState(initial = "system")
    val flipIntroEnabled by repository.chapterFlipIntroEnabled.collectAsState(initial = true)
    val scope = rememberCoroutineScope()

    Text(
        "Farbschema der App.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.outline
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ThemeChoice("System", mode == "system") { scope.launch { repository.setThemeMode("system") } }
        ThemeChoice("Hell", mode == "light") { scope.launch { repository.setThemeMode("light") } }
        ThemeChoice("Dunkel", mode == "dark") { scope.launch { repository.setThemeMode("dark") } }
    }

    Spacer(Modifier.height(20.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Blätter-Animation beim Öffnen", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Beim Öffnen eines Hörbuchs kurz durch die Kapitel blättern, bis zum aktuellen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
        Switch(
            checked = flipIntroEnabled,
            onCheckedChange = { value ->
                scope.launch { repository.setChapterFlipIntroEnabled(value) }
            }
        )
    }
}

@Composable
private fun RowScope.ThemeChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick, modifier = Modifier.weight(1f)) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick, modifier = Modifier.weight(1f)) { Text(label) }
    }
}

@Composable
private fun DownloadsSection(repository: FabulaRepository, onOpenBook: (Int) -> Unit) {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as FabulaApp }
    val offlineStore = app.offlineStore
    val downloads = app.downloadManager
    val wifiOnly by repository.downloadWifiOnly.collectAsState(initial = true)
    val revision by offlineStore.revision.collectAsState()
    val totalBytes by offlineStore.totalBytes.collectAsState()
    val scope = rememberCoroutineScope()
    var confirmDeleteAll by remember { mutableStateOf(false) }

    // Re-read the manifests whenever files appear or disappear.
    val books = remember(revision) { offlineStore.listDownloadedBooks() }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Nur über WLAN laden", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Downloads pausieren im Mobilnetz und laufen im WLAN weiter.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
        Switch(
            checked = wifiOnly,
            onCheckedChange = { value -> scope.launch { repository.setDownloadWifiOnly(value) } }
        )
    }

    Text(
        "Belegter Speicher: ${formatFileSize(totalBytes)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.outline
    )

    if (books.isEmpty()) {
        Text(
            "Noch keine Hörbücher heruntergeladen. Öffne ein Hörbuch und tippe " +
            "dort auf das Download-Symbol.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.outline
        )
        return
    }

    books.forEach { manifest ->
        val bytes = remember(revision, manifest.bookId) { offlineStore.bookBytes(manifest.bookId) }
        val doneCount = remember(revision, manifest.bookId) {
            offlineStore.downloadedFileIds(manifest.bookId).size
        }
        val trackCount = manifest.book.files.size
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenBook(manifest.bookId) }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    manifest.book.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2
                )
                Text(
                    buildString {
                        append(formatFileSize(bytes))
                        if (trackCount > 0) {
                            append(" · ")
                            append(
                                if (doneCount >= trackCount) "vollständig"
                                else "$doneCount von $trackCount Tracks"
                            )
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            IconButton(onClick = { downloads.remove(manifest.bookId) }) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Download löschen",
                    tint = MaterialTheme.colorScheme.outline
                )
            }
        }
    }

    OutlinedButton(
        onClick = { confirmDeleteAll = true },
        modifier = Modifier.fillMaxWidth()
    ) { Text("Alle Downloads löschen") }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Alle Downloads löschen?") },
            text = {
                Text(
                    "Alle offline gespeicherten Hörbücher werden vom Gerät entfernt. " +
                    "Auf dem Server bleiben sie erhalten."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteAll = false
                    downloads.removeAll()
                }) { Text("Löschen") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) { Text("Abbrechen") }
            }
        )
    }
}

@Composable
private fun DiagnoseSection(repository: FabulaRepository) {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as FabulaApp }
    val logStore = app.logStore
    val diagnosticsEnabled by repository.diagnosticsEnabled.collectAsState(initial = false)
    val logBytes by logStore.byteCount.collectAsState()
    val scope = rememberCoroutineScope()

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Fehler protokollieren", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Schreibt Warnungen und Fehler beim Server-Zugriff in eine lokale Logdatei. Aus, wenn nicht gebraucht.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
        Switch(
            checked = diagnosticsEnabled,
            onCheckedChange = { value ->
                scope.launch { repository.setDiagnosticsEnabled(value) }
            }
        )
    }
    Text(
        "Logdatei: ${formatFileSize(logBytes)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.outline
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            enabled = logBytes > 0L,
            onClick = { shareLog(context, logStore.fileForSharing()) },
            modifier = Modifier.weight(1f)
        ) { Text("Log teilen") }
        OutlinedButton(
            enabled = logBytes > 0L,
            onClick = { logStore.clear() },
            modifier = Modifier.weight(1f)
        ) { Text("Log löschen") }
    }
}

private fun shareLog(context: Context, file: File) {
    if (!file.exists() || file.length() == 0L) return
    val authority = "${context.packageName}.logs"
    val uri = androidx.core.content.FileProvider.getUriForFile(context, authority, file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "Fabula-Log")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Log teilen").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    })
}

private fun parseHhMm(text: String): Int? {
    val match = Regex("^\\s*(\\d{1,2})[:.](\\d{1,2})\\s*$").matchEntire(text) ?: return null
    val h = match.groupValues[1].toIntOrNull() ?: return null
    val m = match.groupValues[2].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}

private fun formatHhMm(minutes: Int): String =
    "%02d:%02d".format(minutes / 60, minutes % 60)
