package dev.chantree.ui.thread

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.chantree.R
import dev.chantree.app
import dev.chantree.ui.common.resolve
import dev.chantree.ui.common.ErrorBox
import dev.chantree.ui.common.LoadingBox
import dev.chantree.ui.theme.LocalChanColors
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadScreen(board: String, threadNo: Long, onBack: () -> Unit, onOpenMedia: (Long) -> Unit) {
    val app = LocalContext.current.app
    val vm: ThreadViewModel = viewModel(key = "thread-$board-$threadNo", factory = viewModelFactory {
        initializer {
            ThreadViewModel(app.api, board, threadNo, app.threadCache, app.translator) {
                app.settings.targetLanguage.first()
            }
        }
    })
    val translations by vm.translations.collectAsStateWithLifecycle()
    val shownTranslated by vm.shownTranslated.collectAsStateWithLifecycle()
    val data by vm.data.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val rows by vm.rows.collectAsStateWithLifecycle()
    val mode by vm.mode.collectAsStateWithLifecycle()
    val jumpTarget by vm.jumpTarget.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var highlighted by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    LaunchedEffect(jumpTarget) {
        val target = jumpTarget ?: return@LaunchedEffect
        vm.jumpHandled()
        // Run outside this effect so clearing jumpTarget cannot cancel the scroll.
        scope.launch {
            val index = if (target == OP_KEY) 0 else {
                val current = withTimeoutOrNull(2000) { vm.rows.first { rs -> rs.any { it.key == target } } }
                    ?: return@launch
                current.indexOfFirst { it.key == target } + 1
            }
            highlighted = target
            listState.animateScrollToItem(index)
            delay(1500)
            if (highlighted == target) highlighted = null
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("/$board/", fontWeight = FontWeight.Bold)
                        val replyCount = data?.posts?.size?.minus(1) ?: 0
                        Text("No.$threadNo · " + pluralStringResource(R.plurals.replies_count, replyCount, replyCount), style = MaterialTheme.typography.labelMedium,
                            color = LocalChanColors.current.secondaryText)
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                actions = {
                    IconButton(onClick = vm::toggleMode) {
                        if (mode == ViewMode.TREE) Icon(Icons.AutoMirrored.Filled.ViewList, stringResource(R.string.view_flat))
                        else Icon(Icons.Default.AccountTree, stringResource(R.string.view_tree))
                    }
                    IconButton(onClick = vm::load) { Icon(Icons.Default.Refresh, stringResource(R.string.refresh)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            val d = data
            when {
                d == null && error != null -> ErrorBox(error!!.resolve(), vm::load)
                d == null -> LoadingBox()
                else -> PullToRefreshBox(isRefreshing = refreshing, onRefresh = vm::load) {
                    val op = d.graph.op
                    val exists: (Long) -> Boolean = { d.graph.post(it) != null }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
                        contentPadding = PaddingValues(bottom = 48.dp),
                    ) {
                        item(key = OP_KEY) {
                            Column {
                                notice?.let {
                                    Text(it.resolve(), style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp))
                                }
                                PostItem(
                                    board = board, post = op, opNo = op.no, depth = 0, isOp = true,
                                    quotes = emptyList(), alsoUnder = emptyList(), collapsed = false, hiddenReplies = 0,
                                    highlighted = highlighted == OP_KEY, exists = exists,
                                    onToggle = {}, onJump = vm::jumpTo, onMedia = onOpenMedia,
                                    translation = translations[op.no], showTranslated = op.no in shownTranslated,
                                    onTranslate = { vm.toggleTranslation(op) },
                                )
                                HorizontalDivider(thickness = 6.dp, color = MaterialTheme.colorScheme.background)
                            }
                        }
                        items(rows, key = { it.key }) { row ->
                            Column {
                                if (row.depth == 0) HorizontalDivider(color = LocalChanColors.current.divider)
                                PostItem(
                                    board = board, post = row.post, opNo = op.no, depth = row.depth, isOp = false,
                                    quotes = row.quotes, alsoUnder = row.alsoUnder, collapsed = row.collapsed,
                                    hiddenReplies = row.hiddenReplies, highlighted = highlighted == row.key, exists = exists,
                                    onToggle = { vm.toggle(row) }, onJump = vm::jumpTo, onMedia = onOpenMedia,
                                    translation = translations[row.post.no],
                                    showTranslated = row.post.no in shownTranslated,
                                    onTranslate = { vm.toggleTranslation(row.post) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
