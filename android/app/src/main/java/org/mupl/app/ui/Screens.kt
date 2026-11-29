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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import org.mupl.app.catalog.CatalogThread
import org.mupl.app.catalog.KeywordRanker
import org.mupl.app.catalog.MusicKeywords
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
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
        topBar = { TopAppBar(title = { Text("/mupl/ - ${tab.label}") }) },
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

/**
 * 대화상자가 닫히거나 창 포커스가 돌아올 때 Compose가 첫 입력창으로 포커스를 복원해
 * 키보드가 저절로 뜨는 문제가 있었다 (에뮬레이터 실측).
 * 입력창은 손가락이 닿은 뒤에만 포커스를 받을 수 있게 하고(canFocus), 포커스를 잃으면 다시 막는다.
 * onFocusChanged에서 clearFocus를 부르는 방식은 복원 → 해제가 반복되어 StackOverflow로 죽었다.
 * 대가: 하드웨어 키보드 Tab 이동으로는 이 입력창에 들어갈 수 없다.
 */
@Composable
private fun Modifier.focusOnlyOnTouch(): Modifier {
    var allow by remember { mutableStateOf(false) }
    return this
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                allow = true
            }
        }
        .focusProperties { canFocus = allow }
        .onFocusChanged { if (!it.hasFocus) allow = false }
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
    // 불러오기 시작(검색 버튼, 칩, 공유 인텐트, 카탈로그 탭)하면 입력창 포커스와 키보드를 내린다
    LaunchedEffect(state.loading) {
        if (state.loading) { focusManager.clearFocus(); keyboard?.hide() }
    }
    val result = state.result
    BackHandler(enabled = result != null) { vm.clearResult() }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.input, onValueChange = vm::setInput,
            label = { Text("스레드/플레이리스트 URL 또는 vip:VIP") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { vm.resolve() }),
            trailingIcon = { IconButton(onClick = { vm.resolve() }) { Icon(Icons.Filled.Search, "불러오기") } },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .focusOnlyOnTouch()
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
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
        }

        if (result == null) {
            CatalogPanel(vm)
            return@Column
        }

        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            TextButton(onClick = vm::clearResult, contentPadding = PaddingValues(0.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("스레드 목록으로")
            }
            Text(result.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${result.tracks.size}곡" + (result.note?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodySmall)
            if (result.tracks.any { it.source == "4chan" }) FourChanCredit()
            if (result.tracks.any { it.source == "vip" }) VipCredit()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                Button(onClick = { vm.play(result.tracks, 0) }, enabled = result.tracks.isNotEmpty()) { Text("전체 재생") }
                OutlinedButton(onClick = { vm.save(result.tracks) }, enabled = result.tracks.isNotEmpty()) { Text("전체 저장") }
                OutlinedButton(onClick = { addTarget = result.tracks }, enabled = result.tracks.isNotEmpty()) { Text("목록에 추가") }
            }
        }
        HorizontalDivider(Modifier.padding(top = 4.dp))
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

/**
 * 4chan API 약관: 앱이 보여 주는 정보의 출처가 4chan임을 밝히고 링크를 제공해야 한다
 * (https://github.com/4chan/4chan-API, API Terms of Service 3).
 */
@Composable
private fun FourChanCredit() = SourceCredit("출처: 4chan.org", "https://www.4chan.org/")

/** VIP는 표시 의무는 없지만, vip-html5-player처럼 관리자(Cats777)와 사이트를 밝힌다. */
@Composable
private fun VipCredit() = SourceCredit("출처: VIP (vipvgm.net) · Cats777", "https://www.vipvgm.net/")

@Composable
private fun SourceCredit(text: String, url: String) {
    val uriHandler = LocalUriHandler.current
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
        textDecoration = TextDecoration.Underline,
        modifier = Modifier.clickable { uriHandler.openUri(url) },
    )
}

/**
 * 보드 카탈로그 + 음악 키워드 추천.
 * 키워드 칩은 "지금 카탈로그에서 걸리는 스레드 수" 순으로 정렬되고, 0개인 기본 키워드는 숨긴다.
 */
@Composable
private fun CatalogPanel(vm: MainViewModel) {
    val cat by vm.catalog.collectAsStateWithLifecycle()
    val custom by vm.customKeywords.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.ensureCatalog() }

    val keywords = remember(custom) { custom.map(MusicKeywords::custom) + MusicKeywords.defaults }
    val hits = remember(cat.threads, keywords) { KeywordRanker.rank(keywords, cat.threads) }
    val recommended = remember(cat.threads, keywords) { KeywordRanker.recommended(keywords, cat.threads) }
    val base = when (cat.selected) {
        null -> recommended
        CatalogState.ALL -> remember(cat.threads) { KeywordRanker.sortThreads(cat.threads) }
        else -> hits.firstOrNull { it.keyword.id == cat.selected }?.threads ?: recommended
    }
    val shown = remember(base, cat.query) { KeywordRanker.filter(base, cat.query) }
    var boardEdit by remember(cat.board) { mutableStateOf(cat.board) }
    var keywordDialog by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val chipRow = rememberLazyListState()
    // 칩 순서: [음악 추천] + hits + [전체] + [키워드]. 선택이 바뀌면(예: 새 사용자 키워드) 그 칩이 보이게 스크롤
    LaunchedEffect(cat.selected, hits.size) {
        val idx = when (cat.selected) {
            null -> 0
            CatalogState.ALL -> hits.size + 1
            else -> hits.indexOfFirst { it.keyword.id == cat.selected }.let { if (it < 0) 0 else it + 1 }
        }
        chipRow.animateScrollToItem(idx)
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = boardEdit, onValueChange = { boardEdit = it.lowercase().filter(Char::isLetterOrDigit).take(6) },
                singleLine = true, prefix = { Text("/") }, suffix = { Text("/") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { vm.setBoard(boardEdit) }),
                modifier = Modifier.width(120.dp).focusOnlyOnTouch(),
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("카탈로그 ${cat.threads.size}개 스레드", style = MaterialTheme.typography.bodyMedium)
                Text("음악 추천 ${recommended.size}개", style = MaterialTheme.typography.bodySmall)
                FourChanCredit()
            }
            IconButton(onClick = { if (boardEdit != cat.board) vm.setBoard(boardEdit) else vm.loadCatalog(force = true) }) {
                Icon(Icons.Filled.Refresh, "새로고침")
            }
        }
        LazyRow(
            Modifier.padding(top = 6.dp),
            state = chipRow,
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                FilterChip(selected = cat.selected == null, onClick = { vm.selectKeyword(null) },
                    label = { Text("음악 추천 ${recommended.size}") },
                    leadingIcon = { Icon(Icons.Filled.MusicNote, null, Modifier.size(16.dp)) })
            }
            items(hits, key = { it.keyword.id }) { h ->
                FilterChip(
                    selected = cat.selected == h.keyword.id,
                    onClick = { vm.selectKeyword(h.keyword.id) },
                    label = { Text("${h.keyword.label} ${h.threads.size}") },
                    leadingIcon = if (h.keyword.custom) { { Icon(Icons.Filled.Star, null, Modifier.size(16.dp)) } } else null,
                )
            }
            item {
                FilterChip(selected = cat.selected == CatalogState.ALL, onClick = { vm.selectKeyword(CatalogState.ALL) },
                    label = { Text("전체 ${cat.threads.size}") })
            }
            item {
                AssistChip(onClick = { keywordDialog = true }, label = { Text("키워드") },
                    leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(16.dp)) })
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(VipSource.ROSTERS.keys.toList()) { name ->
                AssistChip(onClick = { vm.resolve("vip:$name") }, label = { Text("VIP $name") })
            }
        }
        OutlinedTextField(
            value = cat.query, onValueChange = vm::setCatalogQuery, singleLine = true,
            placeholder = { Text("이 목록에서 스레드 검색") },
            leadingIcon = { Icon(Icons.Filled.FilterList, null) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).focusOnlyOnTouch(),
        )
        if (cat.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        cat.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 12.dp))
        }
        if (!cat.loading && cat.error == null && shown.isEmpty()) {
            Text(
                if (cat.threads.isEmpty()) "카탈로그를 불러오지 못했습니다. 새로고침을 눌러 보세요."
                else "조건에 맞는 스레드가 없습니다. 다른 키워드를 고르거나 \"전체\"를 보세요.",
                modifier = Modifier.padding(16.dp),
            )
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(shown, key = { it.no }) { t ->
                CatalogRow(t, KeywordRanker.labelsFor(keywords, t), onClick = { vm.openThread(t) })
            }
        }
    }

    if (keywordDialog) {
        KeywordDialog(
            custom = custom,
            onAdd = { vm.addKeyword(it) },
            onRemove = { vm.removeKeyword(it) },
            onDismiss = { keywordDialog = false; focusManager.clearFocus(force = true) },
        )
    }
}

@Composable
private fun CatalogRow(t: CatalogThread, labels: List<String>, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(t.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold) },
        supportingContent = {
            Column {
                if (t.subject.isNotBlank() && t.teaser.isNotBlank()) {
                    Text(t.teaser, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                }
                val tags = if (labels.isEmpty()) "" else "  ·  " + labels.take(3).joinToString(" ") { "#$it" }
                Text("파일 ${t.images} · 답글 ${t.replies}$tags", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        leadingContent = t.thumbnailUrl?.let { url ->
            { AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(56.dp)) }
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun KeywordDialog(
    custom: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("내 키워드") },
        text = {
            Column {
                Text("스레드 제목과 첫 글에서 찾을 단어입니다 (대소문자 무시).", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = text, onValueChange = { text = it }, singleLine = true,
                    placeholder = { Text("예: touhou, city pop") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) { onAdd(text); text = "" } }),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                )
                custom.forEach { k ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Star, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(k, Modifier.weight(1f))
                        IconButton(onClick = { onRemove(k) }) { Icon(Icons.Filled.Delete, "삭제: $k") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) onAdd(text); onDismiss() }) { Text(if (text.isNotBlank()) "추가" else "닫기") }
        },
    )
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
