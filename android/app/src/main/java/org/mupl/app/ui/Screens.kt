package org.mupl.app.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import org.mupl.app.model.Playlist
import org.mupl.app.model.Track
import org.mupl.app.save.SaveStatus
import org.mupl.app.source.VipSource

private enum class Tab(val label: String, val icon: ImageVector) {
    Browse("탐색", Icons.Filled.Search),
    Library("라이브러리", Icons.Filled.LibraryMusic),
    Playlists("플레이리스트", Icons.AutoMirrored.Filled.QueueMusic),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MuplScreen(vm: MainViewModel) {
    var tab by rememberSaveable { mutableStateOf(Tab.Browse) }
    val toast by vm.toast.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    LaunchedEffect(toast) {
        toast?.let { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show(); vm.toastShown() }
    }
    val browse by vm.browse.collectAsStateWithLifecycle()
    LaunchedEffect(browse.loading) { if (browse.loading) tab = Tab.Browse }

    Scaffold(
        topBar = { TopAppBar(title = { Text("mupl · ${tab.label}") }) },
        bottomBar = {
            Column {
                MiniPlayer(vm)
                NavigationBar {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t, onClick = { tab = t },
                            icon = { Icon(t.icon, null) }, label = { Text(t.label) },
                        )
                    }
                }
            }
        },
    ) { pad ->
        Surface(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                Tab.Browse -> BrowseTab(vm)
                Tab.Library -> LibraryTab(vm)
                Tab.Playlists -> PlaylistsTab(vm)
            }
        }
    }
}

// ---------------- Mini player ----------------

@Composable
private fun MiniPlayer(vm: MainViewModel) {
    val now by vm.now.collectAsStateWithLifecycle()
    if (now.mediaId == null) return
    Surface(tonalElevation = 3.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(now.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            if (now.subtitle.isNotBlank()) {
                Text(now.subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
            }
            if (now.durationMs > 0) {
                Slider(
                    value = now.positionMs.coerceAtMost(now.durationMs).toFloat(),
                    onValueChange = { vm.seekTo(it.toLong()) },
                    valueRange = 0f..now.durationMs.toFloat(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = vm::toggleShuffle) {
                    Icon(Icons.Filled.Shuffle, "셔플", tint = if (now.shuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = vm::prev) { Icon(Icons.Filled.SkipPrevious, "이전") }
                IconButton(onClick = vm::togglePlay) {
                    Icon(if (now.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "재생/일시정지", Modifier.size(36.dp))
                }
                IconButton(onClick = vm::next) { Icon(Icons.Filled.SkipNext, "다음") }
                IconButton(onClick = vm::cycleRepeat) {
                    Icon(
                        if (now.repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat, "반복",
                        tint = if (now.repeatMode != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// ---------------- Browse ----------------

@Composable
private fun BrowseTab(vm: MainViewModel) {
    val state by vm.browse.collectAsStateWithLifecycle()
    val status by vm.saveStatus.collectAsStateWithLifecycle()
    val lib by vm.library.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val savedIds = remember(lib) { lib.tracks.filter { it.isSaved }.map { it.id }.toSet() }
    var addTarget by remember { mutableStateOf<List<Track>?>(null) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    // 불러오기 시작(검색 버튼, 칩, 공유 인텐트)하면 입력창 포커스와 키보드를 내린다
    LaunchedEffect(state.loading) {
        if (state.loading) { focusManager.clearFocus(); keyboard?.hide() }
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.input, onValueChange = vm::setInput,
            label = { Text("4chan 스레드 URL · 플레이리스트/오디오 URL · vip:VIP") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { vm.resolve() }),
            trailingIcon = { IconButton(onClick = { vm.resolve() }) { Icon(Icons.Filled.Search, "불러오기") } },
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                // 하드웨어 키보드 Enter는 IME action(onGo)을 거치지 않으므로 직접 처리
                .onPreviewKeyEvent { e ->
                    if (e.key == Key.Enter || e.key == Key.NumPadEnter) {
                        if (e.type == KeyEventType.KeyUp) {
                            focusManager.clearFocus(force = true)
                            keyboard?.hide()
                            vm.resolve()
                        }
                        true
                    } else false
                },
        )
        LazyRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(VipSource.ROSTERS.keys.toList()) { name ->
                AssistChip(onClick = { vm.resolve("vip:$name") }, label = { Text("VIP $name") })
            }
        }
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp))
        }
        val result = state.result
        if (result == null) {
            Text(
                "4chan 스레드 주소를 붙여넣거나 브라우저에서 \"공유 → mupl\"로 보내세요.\n" +
                    "예: https://boards.4chan.org/wsg/thread/123456 또는 /wsg/123456",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
            )
            return
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(result.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${result.tracks.size}곡" + (result.note?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                Button(onClick = { vm.play(result.tracks, 0) }, enabled = result.tracks.isNotEmpty()) { Text("전체 재생") }
                OutlinedButton(onClick = { vm.save(result.tracks) }, enabled = result.tracks.isNotEmpty()) { Text("전체 저장") }
                OutlinedButton(onClick = { addTarget = result.tracks }, enabled = result.tracks.isNotEmpty()) { Text("목록에 추가") }
            }
        }
        HorizontalDivider()
        LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(result.tracks, key = { _, t -> t.id }) { i, t ->
                TrackRow(
                    track = t, saved = t.id in savedIds, status = status[t.id], current = now.mediaId == t.id,
                    onClick = { vm.play(result.tracks, i) },
                    menu = { close ->
                        DropdownMenuItem(text = { Text("저장") }, leadingIcon = { Icon(Icons.Filled.Download, null) },
                            onClick = { vm.save(listOf(t)); close() })
                        DropdownMenuItem(text = { Text("플레이리스트에 추가") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null) },
                            onClick = { addTarget = listOf(t); close() })
                    },
                )
            }
        }
    }
    addTarget?.let { tracks ->
        AddToPlaylistDialog(lib.playlists, tracks.size,
            onPick = { vm.addToPlaylist(it.id, tracks); addTarget = null },
            onNew = { name -> vm.createPlaylist(name, tracks); addTarget = null },
            onDismiss = { addTarget = null })
    }
}

// ---------------- Library ----------------

@Composable
private fun LibraryTab(vm: MainViewModel) {
    val lib by vm.library.collectAsStateWithLifecycle()
    val status by vm.saveStatus.collectAsStateWithLifecycle()
    val stats by vm.saveStats.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var savedOnly by rememberSaveable { mutableStateOf(true) }
    var menuOpen by remember { mutableStateOf(false) }
    var exportDialog by remember { mutableStateOf(false) }
    var includeAudio by remember { mutableStateOf(true) }
    var addTarget by remember { mutableStateOf<List<Track>?>(null) }
    var confirmDelete by remember { mutableStateOf<Track?>(null) }

    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.addLocalFiles(uris)
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let { vm.exportBackup(it, includeAudio) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.importBackup(it) }
    }

    val tracks = if (savedOnly) lib.tracks.filter { it.isSaved } else lib.tracks

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = savedOnly, onClick = { savedOnly = true }, label = { Text("저장됨") })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = !savedOnly, onClick = { savedOnly = false }, label = { Text("전체") })
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { pickFiles.launch(arrayOf("audio/*", "video/webm", "video/mp4")) }) {
                Icon(Icons.Filled.Add, "기기 파일 추가")
            }
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, "메뉴") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("백업 내보내기") }, onClick = { menuOpen = false; exportDialog = true })
                    DropdownMenuItem(text = { Text("백업 가져오기") }, onClick = {
                        menuOpen = false; importLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                    })
                }
            }
        }
        if (stats.remuxed + stats.original + stats.noAudio + stats.failed > 0) {
            Text(
                "이번 세션 저장: 오디오 추출 ${stats.remuxed} · 원본 보관 ${stats.original} · 오디오 없음 ${stats.noAudio} · 실패 ${stats.failed}",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
        if (tracks.isNotEmpty()) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.play(tracks, 0) }) { Text("전체 재생 (${tracks.size})") }
            }
        } else {
            Text(
                if (savedOnly) "저장된 곡이 없습니다. 탐색 탭에서 곡을 저장하거나 + 로 기기 파일을 추가하세요." else "라이브러리가 비어 있습니다.",
                modifier = Modifier.padding(16.dp),
            )
        }
        HorizontalDivider()
        LazyColumn(Modifier.fillMaxSize()) {
            // key 없음: 새 곡이 맨 위(최근 추가 순)에 들어올 때 화면 밖으로 밀려나지 않게
            itemsIndexed(tracks) { i, t ->
                TrackRow(
                    track = t, saved = t.isSaved, status = status[t.id], current = now.mediaId == t.id,
                    onClick = { vm.play(tracks, i) },
                    menu = { close ->
                        if (!t.isSaved) DropdownMenuItem(text = { Text("저장") }, onClick = { vm.save(listOf(t)); close() })
                        DropdownMenuItem(text = { Text("플레이리스트에 추가") }, onClick = { addTarget = listOf(t); close() })
                        DropdownMenuItem(text = { Text("삭제") }, leadingIcon = { Icon(Icons.Filled.Delete, null) },
                            onClick = { confirmDelete = t; close() })
                    },
                )
            }
        }
    }

    if (exportDialog) {
        AlertDialog(
            onDismissRequest = { exportDialog = false },
            title = { Text("백업 내보내기") },
            text = {
                Column {
                    Text("라이브러리와 플레이리스트(JSON + M3U8)를 zip으로 저장합니다.")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeAudio, onCheckedChange = { includeAudio = it })
                        Text("저장된 오디오 파일 포함")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { exportDialog = false; exportLauncher.launch("mupl-backup.zip") }) { Text("내보내기") }
            },
            dismissButton = { TextButton(onClick = { exportDialog = false }) { Text("취소") } },
        )
    }
    confirmDelete?.let { t ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("삭제") },
            text = { Text("\"${t.title}\"을(를) 라이브러리와 모든 플레이리스트에서 지웁니다." + if (t.localFile != null) " 저장된 오디오 파일도 삭제되며 되돌릴 수 없습니다." else "") },
            confirmButton = { TextButton(onClick = { vm.deleteTrack(t.id); confirmDelete = null }) { Text("삭제") } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("취소") } },
        )
    }
    addTarget?.let { list ->
        AddToPlaylistDialog(lib.playlists, list.size,
            onPick = { vm.addToPlaylist(it.id, list); addTarget = null },
            onNew = { name -> vm.createPlaylist(name, list); addTarget = null },
            onDismiss = { addTarget = null })
    }
}

// ---------------- Playlists ----------------

@Composable
private fun PlaylistsTab(vm: MainViewModel) {
    val lib by vm.library.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var newDialog by remember { mutableStateOf(false) }
    val open = lib.playlists.firstOrNull { it.id == openId }

    if (open != null) {
        BackHandler { openId = null }
        PlaylistDetail(vm, open, onBack = { openId = null })
        return
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(12.dp)) {
            Button(onClick = { newDialog = true }) { Text("새 플레이리스트") }
        }
        if (lib.playlists.isEmpty()) {
            Text("플레이리스트가 없습니다. 탐색 탭의 \"목록에 추가\"로도 만들 수 있습니다.", Modifier.padding(16.dp))
        }
        LazyColumn {
            items(lib.playlists, key = { it.id }) { p ->
                ListItem(
                    headlineContent = { Text(p.name) },
                    supportingContent = { Text("${p.trackIds.size}곡") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.QueueMusic, null) },
                    modifier = Modifier.clickable { openId = p.id },
                )
            }
        }
    }
    if (newDialog) {
        NameDialog("새 플레이리스트", "", onDone = { vm.createPlaylist(it); newDialog = false }, onDismiss = { newDialog = false })
    }
}

@Composable
private fun PlaylistDetail(vm: MainViewModel, playlist: Playlist, onBack: () -> Unit) {
    val lib by vm.library.collectAsStateWithLifecycle()
    val status by vm.saveStatus.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val byId = remember(lib) { lib.tracks.associateBy { it.id } }
    val tracks = playlist.trackIds.mapNotNull { byId[it] }
    var rename by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(playlist.name, style = MaterialTheme.typography.titleLarge)
                val unsaved = tracks.count { !it.isSaved }
                Text("${tracks.size}곡" + if (unsaved > 0) " · 미저장 $unsaved (스레드가 지워지면 재생 불가)" else "",
                    style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onBack) { Text("닫기") }
        }
        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.play(tracks, 0) }, enabled = tracks.isNotEmpty()) { Text("재생") }
            OutlinedButton(onClick = { vm.save(tracks) }, enabled = tracks.any { !it.isSaved }) { Text("미저장곡 저장") }
            Box {
                var menu by remember { mutableStateOf(false) }
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "메뉴") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("이름 변경") }, onClick = { menu = false; rename = true })
                    DropdownMenuItem(text = { Text("플레이리스트 삭제") }, onClick = { menu = false; confirmDelete = true })
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 8.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            // key를 쓰지 않는다: key가 있으면 맨 위로 옮긴 곡이 스크롤 위치 유지 때문에 화면 밖으로 밀려난다
            itemsIndexed(tracks) { i, t ->
                TrackRow(
                    track = t, saved = t.isSaved, status = status[t.id], current = now.mediaId == t.id,
                    onClick = { vm.play(tracks, i) },
                    menu = { close ->
                        if (i > 0) DropdownMenuItem(text = { Text("위로") }, leadingIcon = { Icon(Icons.Filled.ArrowUpward, null) },
                            onClick = { vm.moveInPlaylist(playlist.id, i, i - 1); close() })
                        if (i < tracks.lastIndex) DropdownMenuItem(text = { Text("아래로") }, leadingIcon = { Icon(Icons.Filled.ArrowDownward, null) },
                            onClick = { vm.moveInPlaylist(playlist.id, i, i + 1); close() })
                        if (!t.isSaved) DropdownMenuItem(text = { Text("저장") }, onClick = { vm.save(listOf(t)); close() })
                        DropdownMenuItem(text = { Text("목록에서 빼기") }, onClick = { vm.removeFromPlaylist(playlist.id, t.id); close() })
                    },
                )
            }
        }
    }
    if (rename) {
        NameDialog("이름 변경", playlist.name, onDone = { vm.renamePlaylist(playlist.id, it); rename = false }, onDismiss = { rename = false })
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("플레이리스트 삭제") },
            text = { Text("\"${playlist.name}\" 목록만 지웁니다. 곡과 저장된 파일은 라이브러리에 남습니다.") },
            confirmButton = { TextButton(onClick = { vm.deletePlaylist(playlist.id); confirmDelete = false; onBack() }) { Text("삭제") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("취소") } },
        )
    }
}

// ---------------- Shared ----------------

@Composable
private fun TrackRow(
    track: Track,
    saved: Boolean,
    status: SaveStatus?,
    current: Boolean,
    onClick: () -> Unit,
    menu: @Composable (close: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = {
            Text(track.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                fontWeight = if (current) FontWeight.Bold else null,
                color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        },
        supportingContent = {
            val line = when (status) {
                SaveStatus.Queued -> "저장 대기"
                is SaveStatus.Downloading -> "다운로드 " + (status.fraction?.let { "${(it * 100).toInt()}%" } ?: "…")
                SaveStatus.Processing -> "오디오 추출 중"
                is SaveStatus.Done -> status.detail
                is SaveStatus.Failed -> "저장 실패: ${status.message}"
                null -> track.subtitle
            }
            Text(line, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        leadingContent = track.thumbnailUrl?.let { url ->
            { AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(56.dp)) }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                when {
                    status is SaveStatus.Downloading || status == SaveStatus.Processing ->
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    status is SaveStatus.Failed -> Icon(Icons.Filled.ErrorOutline, "실패", tint = MaterialTheme.colorScheme.error)
                    saved -> Icon(Icons.Filled.CheckCircle, "저장됨", tint = MaterialTheme.colorScheme.primary)
                }
                Box {
                    IconButton(onClick = { open = true }) { Icon(Icons.Filled.MoreVert, "메뉴") }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) { menu { open = false } }
                }
            }
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun AddToPlaylistDialog(
    playlists: List<Playlist>,
    count: Int,
    onPick: (Playlist) -> Unit,
    onNew: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${count}곡을 플레이리스트에 추가") },
        text = {
            Column {
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    items(playlists, key = { it.id }) { p ->
                        ListItem(headlineContent = { Text(p.name) }, supportingContent = { Text("${p.trackIds.size}곡") },
                            modifier = Modifier.clickable { onPick(p) })
                    }
                }
                OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true,
                    label = { Text("새 플레이리스트 이름") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = { onNew(newName) }, enabled = newName.isNotBlank()) { Text("새로 만들기") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}

@Composable
private fun NameDialog(title: String, initial: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onDone(name.trim()) }, enabled = name.isNotBlank()) { Text("확인") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}
