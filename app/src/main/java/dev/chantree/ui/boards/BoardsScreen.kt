package dev.chantree.ui.boards

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.chantree.app
import dev.chantree.data.ApiResult
import dev.chantree.data.Board
import dev.chantree.data.ChanApi
import dev.chantree.data.Settings
import androidx.compose.ui.res.stringResource
import dev.chantree.R
import dev.chantree.ui.common.UiText
import dev.chantree.ui.common.resolve
import dev.chantree.ui.common.ErrorBox
import dev.chantree.ui.common.Load
import dev.chantree.ui.common.LoadingBox
import dev.chantree.ui.common.htmlToPlain
import dev.chantree.ui.theme.LocalChanColors
import dev.chantree.ui.theme.Orange
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BoardsViewModel(private val api: ChanApi, private val settings: Settings) : ViewModel() {
    private val _boards = MutableStateFlow<Load<List<Board>>>(Load.Loading)
    val boards = _boards.asStateFlow()
    val favorites = settings.favorites.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    init { load() }

    fun load() {
        _boards.value = Load.Loading
        viewModelScope.launch {
            _boards.value = when (val r = api.boards()) {
                is ApiResult.Ok -> Load.Ready(r.value)
                is ApiResult.Failure -> Load.Error(UiText(R.string.error_boards_detail, listOf(r.message)))
                else -> Load.Error(UiText(R.string.error_boards))
            }
        }
    }

    fun toggleFavorite(board: String) = viewModelScope.launch { settings.toggleFavorite(board) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardsScreen(onOpenBoard: (String) -> Unit, onOpenSettings: () -> Unit) {
    val ctx = LocalContext.current
    val vm: BoardsViewModel = viewModel(factory = viewModelFactory {
        initializer { BoardsViewModel(ctx.app.api, ctx.app.settings) }
    })
    val state by vm.boards.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Long-chan", fontWeight = FontWeight.Bold, color = Orange) },
                actions = {
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, stringResource(R.string.settings)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        when (val s = state) {
            Load.Loading -> LoadingBox()
            is Load.Error -> ErrorBox(s.message.resolve(), vm::load)
            is Load.Ready -> {
                val favs = s.data.filter { it.board in favorites }
                LazyColumn(
                    Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (favs.isNotEmpty()) {
                        item { SectionTitle(stringResource(R.string.section_favorites)) }
                        items(favs, key = { "fav-" + it.board }) { b ->
                            BoardRow(b, true, { onOpenBoard(b.board) }, { vm.toggleFavorite(b.board) })
                        }
                        item { SectionTitle(stringResource(R.string.section_all_boards)) }
                    }
                    items(s.data, key = { it.board }) { b ->
                        BoardRow(b, b.board in favorites, { onOpenBoard(b.board) }, { vm.toggleFavorite(b.board) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) = Text(
    text,
    style = MaterialTheme.typography.labelLarge,
    color = LocalChanColors.current.secondaryText,
    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
)

@Composable
private fun BoardRow(board: Board, favorite: Boolean, onClick: () -> Unit, onStar: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("/${board.board}/", fontWeight = FontWeight.Bold)
                Text(
                    htmlToPlain(board.title) + if (board.worksafe == 0) "  · 18+" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalChanColors.current.secondaryText,
                )
            }
            IconButton(onClick = onStar) {
                Icon(
                    if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = stringResource(R.string.favorite),
                    tint = if (favorite) Orange else LocalChanColors.current.secondaryText,
                )
            }
        }
    }
}
