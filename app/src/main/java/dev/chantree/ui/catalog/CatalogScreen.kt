package dev.chantree.ui.catalog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil3.compose.AsyncImage
import dev.chantree.app
import dev.chantree.data.ApiResult
import dev.chantree.data.ChanApi
import dev.chantree.data.Post
import dev.chantree.data.thumbUrl
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import dev.chantree.R
import dev.chantree.ui.common.UiText
import dev.chantree.ui.common.resolve
import dev.chantree.ui.common.ErrorBox
import dev.chantree.ui.common.Load
import dev.chantree.ui.common.LoadingBox
import dev.chantree.ui.common.htmlToPlain
import dev.chantree.ui.common.relativeTime
import dev.chantree.ui.theme.LocalChanColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class CatalogSort(@StringRes val label: Int) { BUMP(R.string.sort_bump), REPLIES(R.string.sort_replies), NEWEST(R.string.sort_newest) }

class CatalogViewModel(private val api: ChanApi, private val board: String) : ViewModel() {
    private val _state = MutableStateFlow<Load<List<Post>>>(Load.Loading)
    val state = _state.asStateFlow()
    private val _refreshing = MutableStateFlow(false)
    val refreshing = _refreshing.asStateFlow()
    val sort = MutableStateFlow(CatalogSort.BUMP)

    init { load(initial = true) }

    fun load(initial: Boolean = false) {
        if (initial) _state.value = Load.Loading else _refreshing.value = true
        viewModelScope.launch {
            when (val r = api.catalog(board)) {
                is ApiResult.Ok -> _state.value = Load.Ready(r.value)
                is ApiResult.NotFound -> _state.value = Load.Error(UiText(R.string.error_board_not_found, listOf(board)))
                is ApiResult.Failure -> if (_state.value !is Load.Ready) _state.value = Load.Error(UiText(R.string.error_catalog, listOf(r.message)))
                ApiResult.NotModified -> Unit
            }
            _refreshing.value = false
        }
    }
}

fun sortThreads(threads: List<Post>, sort: CatalogSort): List<Post> = when (sort) {
    CatalogSort.BUMP -> threads
    CatalogSort.REPLIES -> threads.sortedByDescending { it.replies ?: 0 }
    CatalogSort.NEWEST -> threads.sortedByDescending { it.no }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(board: String, onBack: () -> Unit, onOpenThread: (Long) -> Unit) {
    val ctx = LocalContext.current
    val vm: CatalogViewModel = viewModel(key = "catalog-$board", factory = viewModelFactory {
        initializer { CatalogViewModel(ctx.app.api, board) }
    })
    val state by vm.state.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val sort by vm.sort.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("/$board/", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                actions = {
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.AutoMirrored.Filled.Sort, stringResource(R.string.sort)) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            CatalogSort.entries.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(s.label), fontWeight = if (s == sort) FontWeight.Bold else null) },
                                    onClick = { vm.sort.value = s; menu = false },
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (val s = state) {
                Load.Loading -> LoadingBox()
                is Load.Error -> ErrorBox(s.message.resolve()) { vm.load(initial = true) }
                is Load.Ready -> PullToRefreshBox(isRefreshing = refreshing, onRefresh = { vm.load() }) {
                    val threads = remember(s.data, sort) { sortThreads(s.data, sort) }
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(threads, key = { it.no }) { t -> ThreadCard(board, t) { onOpenThread(t.no) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreadCard(board: String, t: Post, onClick: () -> Unit) {
    val chan = LocalChanColors.current
    val subject = htmlToPlain(t.sub).trim()
    val body = htmlToPlain(t.com).trim()
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                "${htmlToPlain(t.name ?: "Anonymous")} · ${relativeTime(t.time)} · No.${t.no}",
                style = MaterialTheme.typography.labelMedium,
                color = chan.secondaryText,
            )
            Spacer(Modifier.size(6.dp))
            Row {
                Column(Modifier.weight(1f)) {
                    if (subject.isNotEmpty()) {
                        Text(subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (body.isNotEmpty()) {
                        Text(body, style = MaterialTheme.typography.bodyMedium, maxLines = if (subject.isEmpty()) 5 else 3,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
                val thumb = thumbUrl(board, t)
                if (thumb != null && t.spoiler != 1) {
                    Spacer(Modifier.width(10.dp))
                    AsyncImage(
                        model = thumb,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(96.dp).heightIn(max = 96.dp).clip(RoundedCornerShape(12.dp)),
                    )
                }
            }
            Spacer(Modifier.size(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.ChatBubbleOutline, null, Modifier.size(16.dp), tint = chan.secondaryText)
                Text(" ${t.replies ?: 0}", style = MaterialTheme.typography.labelLarge, color = chan.secondaryText)
                Spacer(Modifier.width(16.dp))
                Icon(Icons.Outlined.Image, null, Modifier.size(16.dp), tint = chan.secondaryText)
                Text(" ${t.images ?: 0}", style = MaterialTheme.typography.labelLarge, color = chan.secondaryText)
            }
        }
    }
}
