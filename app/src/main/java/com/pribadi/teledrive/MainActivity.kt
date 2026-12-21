package com.pribadi.teledrive

import android.os.Bundle
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.key
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.filled.Check
import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.Crossfade
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.CompositionLocalProvider
import android.net.Uri
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var shared by mutableStateOf<List<Uri>>(emptyList())

    // File yang dikirim lewat menu Bagikan; hanya content:// dari aplikasi lain
    @Suppress("DEPRECATION")
    private fun receive(i: Intent) {
        if (i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val uris: List<Uri> = when (i.action) {
            Intent.ACTION_SEND -> listOfNotNull(i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
            Intent.ACTION_SEND_MULTIPLE -> i.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
            else -> return
        }
        shared = uris.filter { it.scheme == "content" && it.authority?.startsWith(packageName) != true }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val drive = Drive.of(applicationContext)
        if (savedInstanceState == null) receive(intent)
        val mode = mutableStateOf(drive.prefs.getString("theme", "system") ?: "system")
        setContent {
            TeleTheme(mode.value) {
                val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                SideEffect {
                    val bars = WindowCompat.getInsetsController(window, window.decorView)
                    bars.isAppearanceLightStatusBars = !dark
                    bars.isAppearanceLightNavigationBars = !dark
                }
                App(drive, lifecycleScope, shared, mode.value, { mode.value = it; drive.prefs.edit().putString("theme", it).apply() }) { shared = emptyList() }
            }
        }
    }
}

private fun depth(path: String) = if (path.isEmpty()) 0 else path.count { it == '/' } + 1
private fun parentOf(path: String) = path.substringBeforeLast('/', "")

fun formatSize(b: Long): String = when {
    b < 1024 -> "$b B"
    b < 1024 * 1024 -> "${b / 1024} KB"
    b < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", b / 1048576.0)
    else -> String.format(Locale.US, "%.2f GB", b / 1073741824.0)
}

private fun tintFor(ext: String): Color = when (ext.lowercase()) {
    "jpg", "jpeg", "png", "webp", "gif", "heic" -> Color(0xFF5B9A6B)
    "mp4", "mkv", "mov", "avi", "webm" -> Color(0xFF8B6BB5)
    "mp3", "m4a", "wav", "flac", "ogg" -> Color(0xFFC08A3E)
    "pdf" -> Color(0xFFC25450)
    "zip", "rar", "7z", "tar", "gz" -> Color(0xFF8A7F6C)
    "doc", "docx", "txt", "xls", "xlsx", "ppt", "pptx", "csv" -> Color(0xFF5A83B5)
    else -> Color(0xFF7A7870)
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun App(drive: Drive, scope: CoroutineScope, shared: List<Uri>, themeMode: String, onTheme: (String) -> Unit, onSharedDone: () -> Unit) {
    var moving by remember { mutableStateOf<List<Entry>?>(null) }
    val panelState = remember { SidePanelState() }
    val uiScope = rememberCoroutineScope() // butuh frame clock; lifecycleScope tidak punya
    var page by remember { mutableStateOf<String?>(null) }
    var lastPage by remember { mutableStateOf("about") }
    if (page != null) lastPage = page!!
    var deletingMany by remember { mutableStateOf(false) }
    val sel = remember { Selection() }
    var ready by remember { mutableStateOf(drive.prefs.contains("token")) }
    var unlocked by remember { mutableStateOf(drive.unlocked) }
    var files by remember { mutableStateOf(drive.list()) }
    var progress by remember { mutableStateOf<String?>(null) }
    var folder by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var target by remember { mutableStateOf<Entry?>(null) }
    var toDelete by remember { mutableStateOf<Entry?>(null) }
    var newFolderDialog by remember { mutableStateOf(false) }
    var renameFile by remember { mutableStateOf<Entry?>(null) }
    var viewing by remember { mutableStateOf<Entry?>(null) }
    var renameFolder by remember { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val busy = progress != null
    val activity = LocalContext.current as Activity
    val transfer by Transfers.status.collectAsState()
    var viewMode by remember { mutableStateOf(drive.prefs.getString("view", "list") ?: "list") }
    var sortKey by remember { mutableStateOf(drive.prefs.getString("sort", "name") ?: "name") }
    var sortAsc by remember { mutableStateOf(drive.prefs.getBoolean("asc", true)) }
    val notifPerm = rememberLauncherForActivityResult(RequestPermission()) { }
    var noteDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Entry?>(null) }
    var lastEditing by remember { mutableStateOf<Entry?>(null) }
    if (editing != null) lastEditing = editing
    var sessionUnlocked by remember { mutableStateOf(setOf<String>()) }
    var lockVersion by remember { mutableIntStateOf(0) }
    val lockedPaths = remember(lockVersion) { drive.lockedPaths() }
    var pinFor by remember { mutableStateOf<PinReq?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var vaultOpen by remember { mutableStateOf(false) }
    var pinBusy by remember { mutableStateOf(false) }
    var activeStore by remember { mutableIntStateOf(drive.activeStore) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        // folder terkunci dikunci lagi setiap aplikasi ke latar belakang
        val obs = LifecycleEventObserver { _, ev -> if (ev == Lifecycle.Event.ON_STOP) { sessionUnlocked = emptySet(); vaultOpen = false } }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    fun openFolder(path: String) {
        val pending = drive.lockOnPath(path).firstOrNull { it !in sessionUnlocked }
        if (pending == null) folder = path
        else { pinError = null; pinFor = PinReq(pending, PinMode.UNLOCK, path) }
    }
    fun toggleLock(path: String) {
        if (busy) return
        pinError = null
        pinFor = PinReq(path, if (path in lockedPaths) PinMode.REMOVE else PinMode.SET, null)
    }
    val visible: (String) -> Boolean = { f -> drive.lockOnPath(f).all { it in sessionUnlocked } }

    fun startUpload(uris: List<Uri>, to: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        Transfers.enqueue(activity, Transfers.Job.Up(uris, to))
    }

    fun run(first: String = "Memproses…", job: ((String) -> Unit) -> Unit) {
        if (progress != null) return
        progress = first
        scope.launch {
            val msg = try {
                withContext(Dispatchers.IO) { job { progress = it } }
                "Selesai"
            } catch (e: Exception) {
                "Gagal: ${e.message}"
            }
            files = drive.list()
            progress = null
            snackbar.showSnackbar(msg)
        }
    }

    val pick = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) startUpload(listOf(uri), folder)
    }
    val create = rememberLauncherForActivityResult(CreateDocument("*/*")) { uri ->
        val e = target
        if (uri != null && e != null) Transfers.enqueue(activity, Transfers.Job.Down(e, uri))
    }

    BackHandler(enabled = ready && (query.isNotEmpty() || folder.isNotEmpty())) {
        if (query.isNotEmpty()) query = "" else folder = parentOf(folder)
    }

    // Drag & drop dari aplikasi lain (mode layar terpisah / jendela mengambang): langsung unggah ke folder ini
    var dropping by remember { mutableStateOf(false) }
    val handleDrop = rememberUpdatedState<(DragAndDropEvent) -> Boolean>({ event ->
        val raw = event.toAndroidDragEvent()
        val clip = raw.clipData
        val uris = (0 until (clip?.itemCount ?: 0)).mapNotNull { clip!!.getItemAt(it).uri }
            .filter { it.scheme == "content" && it.authority?.startsWith(activity.packageName) != true }
        when {
            uris.isEmpty() -> false
            !ready || !unlocked -> false
            else -> {
                activity.requestDragAndDropPermissions(raw)
                startUpload(uris, folder)
                true
            }
        }
    })
    val dropTarget = remember {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) { dropping = true }
            override fun onExited(event: DragAndDropEvent) { dropping = false }
            override fun onEnded(event: DragAndDropEvent) { dropping = false }
            override fun onDrop(event: DragAndDropEvent): Boolean { dropping = false; return handleDrop.value(event) }
        }
    }

    BackHandler(enabled = sel.active) { sel.ids = emptySet() }
    LaunchedEffect(folder, query) { sel.ids = emptySet() }
    LaunchedEffect(Unit) { Transfers.tick.collect { files = drive.list() } }
    LaunchedEffect(Unit) { Transfers.messages.collect { snackbar.showSnackbar(it) } }

    // Bagikan / buka file di aplikasi lain (salinan terdekripsi sementara)
    fun external(e: Entry, openOnly: Boolean) {
        if (progress != null) return
        progress = "Menyiapkan ${e.name}…"
        scope.launch {
            val err = try {
                val i = withContext(Dispatchers.IO) { drive.externalIntent(activity, e, openOnly) { progress = it } }
                activity.startActivity(i)
                null
            } catch (x: ActivityNotFoundException) {
                "Tidak ada aplikasi yang bisa membuka file ini"
            } catch (x: Exception) {
                "Gagal: ${x.message}"
            }
            progress = null
            if (err != null) snackbar.showSnackbar(err)
        }
    }

    SidePanel(
        state = panelState,
        modifier = Modifier.dragAndDropTarget(shouldStartDragAndDrop = { it.mimeTypes().isNotEmpty() }, target = dropTarget),
        enabled = ready && unlocked,
        panel = { progress ->
            PanelContent(
                progress, files.size, files.sumOf { it.size }, themeMode, onTheme,
                onSettings = { uiScope.launch { panelState.close() }; page = "settings" },
                onAbout = { uiScope.launch { panelState.close() }; page = "about" },
            )
        },
    ) {
    CompositionLocalProvider(LocalSelection provides sel) {
    Scaffold(
        bottomBar = {
            if (sel.active) SelectionBar(
                sel,
                if (query.isBlank()) files.filter { it.folder == folder } else files.filter { it.name.contains(query, ignoreCase = true) },
                onMove = { if (!busy) moving = files.filter { it.id in sel.ids } },
                onDelete = { if (!busy) deletingMany = true },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (ready && unlocked && !sel.active) ExtendedFloatingActionButton(
                onClick = { if (!busy) pick.launch(arrayOf("*/*")) },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Unggah", fontWeight = FontWeight.Medium) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.alpha(if (busy) 0.5f else 1f),
            )
        },
    ) { pad ->
        AnimatedContent(
            targetState = if (!ready) 0 else if (!unlocked) 1 else 2,
            transitionSpec = { (fadeIn(tween(380)) + slideInVertically(tween(380)) { it / 14 }) togetherWith fadeOut(tween(200)) },
            modifier = Modifier.fillMaxSize(),
            label = "stage",
        ) { stage ->
        if (stage == 0) {
            Onboarding(pad, drive) { token, chat ->
                drive.prefs.edit().putString("token", token).putString("chat", chat).apply()
                ready = true
            }
        } else if (stage == 1) {
            PasswordScreen(pad, busy) { pw -> run("Menyiapkan enkripsi…") { drive.unlock(pw); unlocked = true } }
        } else {
            Explorer(
                pad = pad, files = files, folder = folder, query = query, progress = progress ?: transfer,
                view = viewMode, sortKey = sortKey, sortAsc = sortAsc,
                onView = { viewMode = it; drive.prefs.edit().putString("view", it).apply() },
                onSort = { k, asc -> sortKey = k; sortAsc = asc; drive.prefs.edit().putString("sort", k).putBoolean("asc", asc).apply() },
                onCancel = if (progress == null && transfer != null) ({ Transfers.cancel = true }) else null,
                onQuery = { query = it },
                onNewFolder = { newFolderDialog = true },
                onNote = { noteDialog = true },
                onMenu = { uiScope.launch { panelState.open() } },
                panelProgress = { panelState.progress.value },
                a = FileActions(
                    onDownload = { e -> target = e; create.launch(e.name) },
                    onDelete = { e -> if (!busy) toDelete = e },
                    onRename = { e -> if (!busy) renameFile = e },
                    onOpen = { e -> if (isTextFile(e.name)) editing = e else viewing = e },
                    onMove = { e -> if (!busy) moving = listOf(e) },
                    onShare = { e -> external(e, false) },
                    onOpenWith = { e -> external(e, true) },
                    onFolder = { openFolder(it) },
                    onRenameFolder = { p -> if (!busy) renameFolder = p },
                    locked = lockedPaths, visible = visible, onLockToggle = { p -> toggleLock(p) },
                    vaultOpen = vaultOpen,
                    onHideVault = { vaultOpen = false; sessionUnlocked = emptySet() },
                    onPullSecret = { if (!vaultOpen && lockedPaths.isNotEmpty()) { pinError = null; pinFor = PinReq("", PinMode.VAULT, null) } },
                    hasLocks = lockedPaths.isNotEmpty(),
                    hasSecond = drive.mirrorChat().isNotEmpty(),
                    activeStore = if (drive.mirrorChat().isNotEmpty()) activeStore else 0,
                    onToggleStore = { activeStore = 1 - activeStore; drive.activeStore = activeStore },
                ),
            )
        }
        }
    }

    }
    }

    AnimatedVisibility(dropping && ready && unlocked, enter = fadeIn(tween(150)), exit = fadeOut(tween(150))) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).safeDrawingPadding().padding(20.dp)) {
            Box(
                Modifier.fillMaxSize().border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Lepaskan untuk mengunggah", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Text("ke /$folder", color = Color.White.copy(alpha = 0.8f))
                }
            }
        }
    }

    AnimatedVisibility(page != null, enter = slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(220)), exit = slideOutHorizontally(tween(200)) { it / 3 } + fadeOut(tween(160))) {
        when (lastPage) {
            "settings" -> SettingsPage(drive, themeMode, onTheme, { page = null }) {
                page = null
                drive.resetConfig()
                ready = false; unlocked = false; files = emptyList(); folder = ""; query = ""
            }
            else -> AboutPage { page = null }
        }
    }

    AnimatedVisibility(
        editing != null,
        enter = fadeIn(tween(240)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 8 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(260)) { it / 8 },
    ) {
        lastEditing?.let { e -> key(e.id) { TextEditor(drive, e, onClose = { editing = null }, onChanged = { files = drive.list() }) } }
    }

    viewing?.let { e ->
        val gallery = (if (query.isBlank()) files.filter { it.folder == folder } else files.filter { it.name.contains(query, ignoreCase = true) })
            .filter { kindOf(it.name) == Kind.IMAGE }.let { sortFiles(it, sortKey, sortAsc) }
        MediaViewer(drive, e, gallery) { viewing = null }
    }

    toDelete?.let { e ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Hapus file?") },
            text = { Text("“${e.name}” akan dihapus dari daftar dan dari channel Telegram.") },
            confirmButton = {
                TextButton(onClick = { toDelete = null; run("Menghapus ${e.name}…") { drive.delete(e) } }) {
                    Text("Hapus", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Batal") } },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }

    if (newFolderDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newFolderDialog = false },
            title = { Text("Folder baru") },
            text = {
                Column {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it.replace("/", "") },
                        singleLine = true, label = { Text("Nama folder") },
                        shape = RoundedCornerShape(14.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Folder muncul di daftar setelah kamu mengunggah file ke dalamnya.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        folder = listOf(folder, name.trim()).filter { it.isNotEmpty() }.joinToString("/")
                        query = ""
                        newFolderDialog = false
                    },
                ) { Text("Buat") }
            },
            dismissButton = { TextButton(onClick = { newFolderDialog = false }) { Text("Batal") } },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }

    if (noteDialog) NoteDialog(
        taken = { n -> files.any { it.folder == folder && it.name == n } },
        onDismiss = { noteDialog = false },
        onSave = { name, text ->
            noteDialog = false
            Transfers.enqueue(activity, Transfers.Job.Text(name, text.toByteArray(Charsets.UTF_8), folder))
        },
    )

    pinFor?.let { req ->
        val nm = req.path.substringAfterLast('/')
        PinDialog(
            title = when (req.mode) {
                PinMode.SET -> "Kunci folder"; PinMode.UNLOCK -> "Folder terkunci"
                PinMode.REMOVE -> "Buka kunci folder"; PinMode.VAULT -> "Folder rahasia"
            },
            body = when (req.mode) {
                PinMode.SET -> "Buat PIN 4–8 angka untuk “$nm”. Folder akan disembunyikan. PIN disimpan di perangkat ini saja."
                PinMode.UNLOCK -> "Masukkan PIN untuk membuka “$nm”."
                PinMode.REMOVE -> "Masukkan PIN untuk menghapus kunci dari “$nm”."
                PinMode.VAULT -> "Masukkan PIN folder untuk menampilkan folder rahasia."
            },
            twoFields = req.mode == PinMode.SET,
            error = pinError,
            busy = pinBusy,
            onDismiss = { pinFor = null },
            onOk = { pin ->
                uiScope.launch {
                    pinBusy = true
                    pinError = null
                    try {
                        when (req.mode) {
                            PinMode.SET -> {
                                withContext(Dispatchers.IO) { drive.setLock(req.path, pin) }
                                lockVersion++
                                pinFor = null
                            }
                            PinMode.VAULT -> {
                                // PIN diperiksa paralel agar tidak menunggu satu per satu
                                val matched = coroutineScope {
                                    lockedPaths.map { p -> async(Dispatchers.Default) { p to drive.checkLock(p, pin) } }
                                        .awaitAll().filter { it.second }.map { it.first }
                                }
                                if (matched.isEmpty()) pinError = "PIN salah"
                                else { sessionUnlocked = sessionUnlocked + matched; vaultOpen = true; pinFor = null }
                            }
                            PinMode.UNLOCK, PinMode.REMOVE -> {
                                val ok = withContext(Dispatchers.Default) { drive.checkLock(req.path, pin) }
                                if (!ok) pinError = "PIN salah"
                                else if (req.mode == PinMode.REMOVE) {
                                    withContext(Dispatchers.IO) { drive.removeLock(req.path) }
                                    lockVersion++
                                    sessionUnlocked = sessionUnlocked - req.path
                                    pinFor = null
                                } else {
                                    pinFor = null
                                    sessionUnlocked = sessionUnlocked + req.path
                                    req.then?.let { openFolder(it) }
                                }
                            }
                        }
                    } finally {
                        pinBusy = false
                    }
                }
            },
        )
    }

    moving?.let { items ->
        FolderSheet(if (items.size == 1) "Pindahkan ${items[0].name}" else "Pindahkan ${items.size} file",
            "Pindahkan ke sini", files.filter { f -> vaultOpen || drive.lockOnPath(f.folder).all { it in sessionUnlocked } }, folder, { moving = null }) { to ->
            moving = null
            sel.ids = emptySet()
            run("Memindahkan…") { drive.move(items, to) }
        }
    }

    if (deletingMany) AlertDialog(
        onDismissRequest = { deletingMany = false },
        title = { Text("Hapus ${sel.ids.size} file?") },
        text = { Text("File juga akan dihapus dari channel Telegram.") },
        confirmButton = {
            TextButton(onClick = {
                val items = files.filter { it.id in sel.ids }
                deletingMany = false
                sel.ids = emptySet()
                run("Menghapus ${items.size} file…") { drive.delete(items) }
            }) { Text("Hapus") }
        },
        dismissButton = { TextButton(onClick = { deletingMany = false }) { Text("Batal") } },
    )

    if (shared.isNotEmpty() && ready && unlocked && !busy) {
        FolderSheet("Unggah ${shared.size} file ke", "Unggah", files, folder, onSharedDone) { to ->
            val uris = shared
            onSharedDone()
            folder = to
            startUpload(uris, to)
        }
    }


    renameFile?.let { e ->
        RenameDialog(
            title = "Ganti nama file", initial = e.name, selectBase = true,
            conflict = { n -> files.any { it.folder == e.folder && it.name == n } },
            onDismiss = { renameFile = null },
            onConfirm = { n -> renameFile = null; run("Mengganti nama…") { drive.rename(e, n) } },
        )
    }

    renameFolder?.let { path ->
        val parent = parentOf(path)
        val parentPrefix = if (parent.isEmpty()) "" else "$parent/"
        val siblings = files.map { it.folder }.filter { it != parent && it.startsWith(parentPrefix) }
            .map { it.removePrefix(parentPrefix).substringBefore('/') }.toSet()
        RenameDialog(
            title = "Ganti nama folder", initial = path.substringAfterLast('/'), selectBase = false,
            conflict = { n -> n in siblings },
            onDismiss = { renameFolder = null },
            onConfirm = { n -> renameFolder = null; run("Mengganti nama…") { drive.renameFolder(path, n) } },
        )
    }
}

@Composable
private fun RenameDialog(
    title: String, initial: String, selectBase: Boolean, conflict: (String) -> Boolean,
    onDismiss: () -> Unit, onConfirm: (String) -> Unit,
) {
    val end = if (selectBase && initial.lastIndexOf('.') > 0) initial.lastIndexOf('.') else initial.length
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, end))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val name = value.text.trim()
    val taken = name != initial && conflict(name)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value, onValueChange = { v -> value = v.copy(text = v.text.replace("/", "")) },
                singleLine = true, isError = taken,
                supportingText = { if (taken) Text("Nama ini sudah dipakai di sini") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotEmpty() && name != initial && !taken, onClick = { onConfirm(name) }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

@Composable
private fun Explorer(
    pad: PaddingValues, files: List<Entry>, folder: String, query: String, progress: String?,
    view: String, sortKey: String, sortAsc: Boolean, onView: (String) -> Unit, onSort: (String, Boolean) -> Unit,
    onCancel: (() -> Unit)?, onQuery: (String) -> Unit, onNewFolder: () -> Unit, onNote: () -> Unit, onMenu: () -> Unit, panelProgress: () -> Float, a: FileActions,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(pad)) {
        val atRoot = folder.isEmpty()
        val titleStart by animateDpAsState(48.dp, tween(260), label = "titleStart")
        val arrowAlpha by animateFloatAsState(if (atRoot) 0f else 1f, tween(260), label = "arrowAlpha")
        Box(Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 12.dp).height(48.dp)) {
            IconButton(
                onClick = { if (atRoot) onMenu() else a.onFolder(parentOf(folder)) },
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                Crossfade(atRoot, label = "navIcon") { root ->
                    if (root) MenuCloseIcon(panelProgress) else Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                }
            }
            AnimatedContent(
                targetState = if (atRoot) "TeleDrive" else folder.substringAfterLast('/'),
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
                modifier = Modifier.align(Alignment.CenterStart).padding(start = titleStart),
                label = "title",
            ) { t ->
                Text(t, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(4.dp))
        Breadcrumb(folder) { a.onFolder(it); onQuery("") }
        Spacer(Modifier.height(12.dp))
        SearchPill(query, onQuery)
        var sortMenu by remember { mutableStateOf(false) }
        var newMenu by remember { mutableStateOf(false) }
        val sortName = listOf("name" to "Nama", "date" to "Tanggal", "size" to "Ukuran").first { it.first == sortKey }.second
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                FilledTonalButton(
                    onClick = { newMenu = true }, shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Baru")
                }
                DropdownMenu(
                    expanded = newMenu, onDismissRequest = { newMenu = false },
                    shape = RoundedCornerShape(16.dp), containerColor = scheme.surface,
                ) {
                    DropdownMenuItem(text = { Text("Folder") }, onClick = { newMenu = false; onNewFolder() })
                    DropdownMenuItem(text = { Text("Catatan teks") }, onClick = { newMenu = false; onNote() })
                }
            }
            Spacer(Modifier.weight(1f))
            if (a.hasSecond) TextButton(onClick = a.onToggleStore) { Text(if (a.activeStore == 1) "Drive 2" else "Drive 1") }
            Box {
                TextButton(onClick = { sortMenu = true }) { Text(sortName + if (sortAsc) " ↑" else " ↓") }
                DropdownMenu(
                    expanded = sortMenu, onDismissRequest = { sortMenu = false },
                    shape = RoundedCornerShape(16.dp), containerColor = scheme.surface,
                ) {
                    listOf("name" to "Nama", "date" to "Tanggal", "size" to "Ukuran").forEach { (k, label) ->
                        DropdownMenuItem(
                            text = { Text(label, fontWeight = if (k == sortKey) FontWeight.SemiBold else null) },
                            onClick = { onSort(k, if (k == sortKey) !sortAsc else k == "name"); sortMenu = false },
                        )
                    }
                }
            }
            TextButton(onClick = { onView(if (view == "grid") "list" else "grid") }) { Text(if (view == "grid") "Daftar" else "Grid") }
        }
        AnimatedVisibility(
            progress != null,
            enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically(),
        ) {
            Surface(
                color = scheme.primaryContainer, shape = RoundedCornerShape(16.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(progress ?: "", style = MaterialTheme.typography.bodyMedium, color = scheme.onPrimaryContainer)
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().clip(CircleShape),
                        color = scheme.primary, trackColor = scheme.surface.copy(alpha = 0.6f),
                    )
                    if (onCancel != null) TextButton(onClick = onCancel) { Text("Batalkan") }
                }
            }
        }
        AnimatedContent(
            targetState = folder,
            transitionSpec = {
                val dir = if (depth(targetState) >= depth(initialState)) 1 else -1
                (slideInHorizontally(tween(280)) { it / 6 * dir } + fadeIn(tween(240))) togetherWith
                    (slideOutHorizontally(tween(200)) { -it / 6 * dir } + fadeOut(tween(140)))
            },
            label = "folder",
        ) { f -> FileList(files, f, query, view, sortKey, sortAsc, a) }
    }
}

@Composable
private fun SearchPill(query: String, onQuery: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    TextField(
        value = query, onValueChange = onQuery, singleLine = true,
        placeholder = { Text("Cari di semua file") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            AnimatedVisibility(query.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                IconButton(onClick = { onQuery("") }) { Icon(Icons.Default.Close, contentDescription = "Hapus pencarian") }
            }
        },
        shape = shape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = scheme.surface, unfocusedContainerColor = scheme.surface,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            cursorColor = scheme.primary,
        ),
        keyboardOptions = KeyboardOptions.Default,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().border(1.dp, scheme.outlineVariant, shape),
    )
}

@Composable
private fun Breadcrumb(folder: String, onOpen: (String) -> Unit) {
    val parts = if (folder.isEmpty()) emptyList() else folder.split('/')
    val scroll = rememberScrollState()
    LaunchedEffect(folder) { scroll.animateScrollTo(scroll.maxValue) }
    Row(Modifier.horizontalScroll(scroll).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Crumb("Drive", parts.isEmpty()) { onOpen("") }
        parts.forEachIndexed { i, p ->
            Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Crumb(p, i == parts.lastIndex) { onOpen(parts.take(i + 1).joinToString("/")) }
        }
    }
}

@Composable
private fun Crumb(label: String, current: Boolean, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
        color = if (current) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = !current, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

class FileActions(
    val onDownload: (Entry) -> Unit, val onDelete: (Entry) -> Unit, val onRename: (Entry) -> Unit,
    val onOpen: (Entry) -> Unit, val onMove: (Entry) -> Unit, val onShare: (Entry) -> Unit, val onOpenWith: (Entry) -> Unit,
    val onFolder: (String) -> Unit, val onRenameFolder: (String) -> Unit,
    val locked: Set<String>, val visible: (String) -> Boolean, val onLockToggle: (String) -> Unit,
    val vaultOpen: Boolean, val onHideVault: () -> Unit, val onPullSecret: () -> Unit, val hasLocks: Boolean,
    val hasSecond: Boolean, val activeStore: Int, val onToggleStore: () -> Unit,
)

fun sortFiles(list: List<Entry>, key: String, asc: Boolean): List<Entry> {
    val c: Comparator<Entry> = when (key) {
        "date" -> compareBy { it.created }
        "size" -> compareBy { it.size }
        else -> compareBy { it.name.lowercase() }
    }
    return list.sortedWith(if (asc) c else c.reversed())
}

private fun fileKey(e: Entry) = "f:${e.folder}/${e.name}/${e.id}"

@Composable
private fun VaultBanner(onHide: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text("Folder rahasia terbuka", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            TextButton(onClick = onHide) { Text("Sembunyikan") }
        }
    }
}

@Composable
private fun VaultSlot(visible: Boolean, onHide: () -> Unit) {
    AnimatedVisibility(
        visible,
        enter = fadeIn(tween(280)) + expandVertically(tween(280)),
        exit = fadeOut(tween(180)) + shrinkVertically(tween(220)),
    ) { VaultBanner(onHide) }
}

@Composable
private fun FileList(files: List<Entry>, folder: String, query: String, view: String, sortKey: String, sortAsc: Boolean, a: FileActions) {
    val searching = query.isNotBlank()
    val prefix = if (folder.isEmpty()) "" else "$folder/"
    // folder terkunci disembunyikan sampai folder rahasia dibuka
    val subs = if (searching) emptyList() else files.map { it.folder }
        .filter { it != folder && it.startsWith(prefix) }
        .map { it.removePrefix(prefix).substringBefore('/') }.distinct().sorted()
        .filter { a.vaultOpen || (prefix + it) !in a.locked }
    val pool = if (searching) files.filter { a.visible(it.folder) && it.name.contains(query, ignoreCase = true) }
        else files.filter { it.folder == folder }
    val shown = sortFiles(pool, sortKey, sortAsc)
    val rootView = folder.isEmpty() && !searching
    val canPull = rootView && a.hasLocks && !a.vaultOpen
    val header = if (rootView) 1 else 0  // slot banner selalu ada di root agar indeks tetap stabil
    val sel = LocalSelection.current
    val empty = subs.isEmpty() && shown.isEmpty()

    if (view == "grid" && !empty) {
        val grid = rememberLazyGridState()
        Box(Modifier.fillMaxSize().pullToSecret(canPull, { grid.firstVisibleItemIndex == 0 && grid.firstVisibleItemScrollOffset == 0 }, a.onPullSecret, { sel.active })) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(112.dp), state = grid,
                modifier = Modifier.fillMaxSize().twoFingerSelect(grid.adapter(), shown, subs.size + header, sel),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 104.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (rootView) item(span = { GridItemSpan(maxLineSpan) }) { VaultSlot(a.vaultOpen, a.onHideVault) }
                items(subs, key = { "d:$it" }) { s ->
                    val path = prefix + s
                    Box(Modifier.fillMaxWidth().animateItem()) {
                        FolderTile(s, countOf(files, path, a), path in a.locked, { a.onFolder(path) }, { a.onRenameFolder(path) }, { a.onLockToggle(path) })
                    }
                }
                items(shown, key = { fileKey(it) }) { e -> Box(Modifier.fillMaxWidth().animateItem()) { FileTile(e, a) } }
            }
        }
    } else {
        val list = rememberLazyListState()
        Box(Modifier.fillMaxSize().pullToSecret(canPull, { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0 }, a.onPullSecret, { sel.active })) {
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize().twoFingerSelect(list.adapter(), shown, subs.size + header, sel),
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 104.dp),
            ) {
                if (rootView) item { VaultSlot(a.vaultOpen, a.onHideVault) }
                if (empty) item {
                    Box(Modifier.fillParentMaxSize()) {
                        EmptyState(
                            title = if (searching) "Tidak ada hasil" else "Folder ini masih kosong",
                            hint = if (searching) "Tidak ada file bernama “$query”." else "Ketuk Baru untuk menambahkan folder atau catatan.",
                        )
                    }
                }
                items(subs, key = { "d:$it" }) { s ->
                    val path = prefix + s
                    Box(Modifier.fillMaxWidth().animateItem()) {
                        FolderRow(s, countOf(files, path, a), path in a.locked, { a.onFolder(path) }, { a.onRenameFolder(path) }, { a.onLockToggle(path) })
                    }
                }
                items(shown, key = { fileKey(it) }) { e -> Box(Modifier.fillMaxWidth().animateItem()) { FileRow(e, showPath = searching, a = a) } }
            }
        }
    }
}

// -1 = folder terkunci (jumlah file disembunyikan)
private fun countOf(files: List<Entry>, path: String, a: FileActions): Int =
    if (path in a.locked) -1 else files.count { it.folder == path || it.folder.startsWith("$path/") }

@Composable
private fun FolderRow(name: String, count: Int, locked: Boolean, onOpen: () -> Unit, onRename: () -> Unit, onLock: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onOpen)
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tile(MaterialTheme.colorScheme.primary) { FolderGlyph(MaterialTheme.colorScheme.primary, Modifier.size(24.dp)) }
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (count < 0) "Terkunci" else "$count file", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (locked) Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Opsi folder", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        FolderMenu(menu, { menu = false }, name, count, locked, onOpen, onRename, onLock)
    }
}

@Composable
private fun FolderTile(name: String, count: Int, locked: Boolean, onOpen: () -> Unit, onRename: () -> Unit, onLock: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    var menu by remember { mutableStateOf(false) }
    Box {
        Column(Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpen)) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(primary.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                FolderGlyph(primary, Modifier.size(48.dp))
                if (locked) Icon(Icons.Default.Lock, null, tint = primary, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(16.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (count < 0) "Terkunci" else "$count file", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { menu = true }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.MoreVert, "Opsi folder", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
        FolderMenu(menu, { menu = false }, name, count, locked, onOpen, onRename, onLock)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileTile(e: Entry, a: FileActions) {
    val sel = LocalSelection.current
    val checked = e.id in sel.ids
    val kind = kindOf(e.name)
    val ext = e.name.substringAfterLast('.', "").take(4).uppercase()
    val tint = tintFor(ext)
    val primary = MaterialTheme.colorScheme.primary
    var menu by remember { mutableStateOf(false) }
    Box {
        Column(
            Modifier.clip(RoundedCornerShape(14.dp)).combinedClickable(
                onLongClick = { sel.toggle(e.id) },
                onClick = { if (sel.active) sel.toggle(e.id) else if (!opensInApp(e.name)) menu = true else a.onOpen(e) },
            ),
        ) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = 0.12f))
                    .onGloballyPositioned { tileBounds[e.id] = it.boundsInRoot() },
                contentAlignment = Alignment.Center,
            ) {
                Thumb(e, Modifier.fillMaxSize()) {
                    Text(ext.ifEmpty { "FILE" }, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = tint)
                }
                if (checked) Box(Modifier.fillMaxSize().background(primary.copy(alpha = 0.35f)))
                if (checked) Icon(
                    Icons.Default.Check, null, tint = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).background(primary, CircleShape).padding(3.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(e.name, Modifier.weight(1f).padding(start = 4.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = { menu = true }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.MoreVert, "Opsi", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
        FileMenu(menu, { menu = false }, e, a)
    }
}

@Composable
private fun FolderMenu(
    expanded: Boolean, onDismiss: () -> Unit, name: String, count: Int, locked: Boolean,
    onOpen: () -> Unit, onRename: () -> Unit, onLock: () -> Unit,
) {
    if (!expanded) return
    ActionSheet(
        name, if (count < 0) "Terkunci" else "$count file",
        listOf(
            SheetAction("Buka", Icons.AutoMirrored.Filled.KeyboardArrowRight) { onOpen() },
            SheetAction("Ganti nama", Icons.Default.Edit) { onRename() },
            SheetAction(if (locked) "Buka kunci folder" else "Kunci folder", Icons.Default.Lock) { onLock() },
        ),
        onDismiss,
    )
}

@Composable
private fun FileMenu(expanded: Boolean, onDismiss: () -> Unit, e: Entry, a: FileActions) {
    if (!expanded) return
    val kind = kindOf(e.name)
    val text = isTextFile(e.name)
    val actions = buildList {
        if (kind != Kind.OTHER || text) add(
            SheetAction(
                if (text) "Buka dan edit" else if (kind == Kind.IMAGE) "Buka" else "Putar",
                if (text) Icons.Default.Edit else Icons.Default.PlayArrow,
            ) { a.onOpen(e) },
        )
        add(SheetAction("Buka dengan…", Icons.AutoMirrored.Filled.ExitToApp) { a.onOpenWith(e) })
        add(SheetAction("Bagikan…", Icons.Default.Share) { a.onShare(e) })
        add(SheetAction("Ganti nama", Icons.Default.Edit) { a.onRename(e) })
        add(SheetAction("Pindahkan", Icons.AutoMirrored.Filled.ArrowForward) { a.onMove(e) })
        add(SheetAction("Unduh", DownloadIcon) { a.onDownload(e) })
        add(SheetAction("Hapus", Icons.Default.Delete, true) { a.onDelete(e) })
    }
    ActionSheet(
        e.name,
        listOfNotNull(formatSize(e.size), formatDate(e.created), if (e.store == 1) "Drive 2" else null).joinToString(" · "),
        actions, onDismiss,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileRow(e: Entry, showPath: Boolean, a: FileActions) {
    var menu by remember { mutableStateOf(false) }
    val ext = e.name.substringAfterLast('.', "").take(4).uppercase()
    val tint = tintFor(ext)
    val kind = kindOf(e.name)
    val meta = listOfNotNull(formatDate(e.created), formatSize(e.size), if (e.store == 1) "Drive 2" else null).joinToString(" · ") + if (showPath) ", di /${e.folder}" else ""
    val sel = LocalSelection.current
    val checked = e.id in sel.ids
    Box {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .background(if (checked) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .combinedClickable(
                    onLongClick = { sel.toggle(e.id) },
                    onClick = { if (sel.active) sel.toggle(e.id) else if (!opensInApp(e.name)) menu = true else a.onOpen(e) },
                )
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.onGloballyPositioned { tileBounds[e.id] = it.boundsInRoot() }) {
                Tile(tint) { Thumb(e, Modifier.fillMaxSize()) { Text(ext.ifEmpty { "FILE" }, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = tint) } }
            }
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(e.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (sel.active) Checkbox(checked, onCheckedChange = { sel.toggle(e.id) }) else
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Opsi", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        FileMenu(menu, { menu = false }, e, a)
    }
}

@Composable
private fun Tile(tint: Color, content: @Composable () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun EmptyState(title: String, hint: String) {
    Column(
        Modifier.fillMaxSize().padding(bottom = 96.dp, start = 32.dp, end = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(72.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) { FolderGlyph(MaterialTheme.colorScheme.onSurfaceVariant, Modifier.size(34.dp)) }
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
fun FolderGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val r = CornerRadius(size.width * 0.12f)
        drawRoundRect(color, Offset(0f, size.height * 0.12f), Size(size.width * 0.45f, size.height * 0.3f), r)
        drawRoundRect(color, Offset(0f, size.height * 0.26f), Size(size.width, size.height * 0.62f), r)
    }
}
