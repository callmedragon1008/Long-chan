package dev.chantree.ui.thread

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.chantree.data.ApiResult
import dev.chantree.data.ChanApi
import dev.chantree.data.Post
import dev.chantree.data.PostTranslator
import dev.chantree.text.Line
import dev.chantree.text.parseComment
import dev.chantree.text.translatableLines
import dev.chantree.tree.ReplyGraph
import dev.chantree.tree.Row
import dev.chantree.tree.expandPathTo
import dev.chantree.tree.flattenRows
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class ViewMode { TREE, FLAT }

sealed interface TrState {
    data object Loading : TrState
    data class Done(val lines: List<Line>, val target: String) : TrState
    data class Failed(val message: String) : TrState
}

data class ThreadData(val posts: List<Post>, val graph: ReplyGraph)

const val OP_KEY = "OP"

class ThreadViewModel(
    private val api: ChanApi,
    private val board: String,
    private val threadNo: Long,
    private val cache: MutableMap<Pair<String, Long>, List<Post>>,
    private val translator: PostTranslator,
    private val targetLang: suspend () -> String,
) : ViewModel() {
    private val _data = MutableStateFlow<ThreadData?>(null)
    val data = _data.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    private val _notice = MutableStateFlow<String?>(null)
    val notice = _notice.asStateFlow()
    private val _refreshing = MutableStateFlow(false)
    val refreshing = _refreshing.asStateFlow()
    private val overrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val mode = MutableStateFlow(ViewMode.TREE)

    /** Row key to scroll to once it is visible; cleared by the UI. */
    private val _jumpTarget = MutableStateFlow<String?>(null)
    val jumpTarget = _jumpTarget.asStateFlow()

    val rows: StateFlow<List<Row>> = combine(_data, overrides, mode) { d, o, m ->
        when {
            d == null -> emptyList()
            m == ViewMode.TREE -> flattenRows(d.graph, o)
            else -> d.posts.drop(1).map { p ->
                Row("${p.no}", p, 0, true, false, 0, d.graph.quotes(p.no), emptyList(), false)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        api.forget(board, threadNo)
        load()
    }

    fun load() {
        if (_data.value == null) _error.value = null else _refreshing.value = true
        viewModelScope.launch {
            when (val r = api.thread(board, threadNo)) {
                is ApiResult.Ok -> {
                    if (r.value.isNotEmpty()) {
                        cache[board to threadNo] = r.value
                        val graph = withContext(Dispatchers.Default) { ReplyGraph(r.value) }
                        _data.value = ThreadData(r.value, graph)
                        _notice.value = null
                    }
                }
                ApiResult.NotModified -> Unit
                ApiResult.NotFound ->
                    if (_data.value == null) _error.value = "Thread không còn tồn tại"
                    else _notice.value = "Thread đã bị xóa hoặc lưu trữ, đang hiện bản cũ"
                is ApiResult.Failure ->
                    if (_data.value == null) _error.value = "Không tải được thread\n${r.message}"
                    else _notice.value = "Không làm mới được: ${r.message}"
            }
            _refreshing.value = false
        }
    }

    fun toggle(row: Row) {
        if (!row.hasChildren) return
        overrides.value = overrides.value + (row.key to !row.collapsed)
    }

    fun jumpTo(no: Long) {
        val d = _data.value ?: return
        if (no == d.graph.op.no) { _jumpTarget.value = OP_KEY; return }
        if (d.graph.post(no) == null) return
        if (mode.value == ViewMode.FLAT) { _jumpTarget.value = "$no"; return }
        overrides.value = expandPathTo(d.graph, no, overrides.value)
        _jumpTarget.value = d.graph.homeKey(no)
    }

    fun jumpHandled() { _jumpTarget.value = null }

    private val _translations = MutableStateFlow<Map<Long, TrState>>(emptyMap())
    val translations = _translations.asStateFlow()
    private val _shownTranslated = MutableStateFlow<Set<Long>>(emptySet())
    val shownTranslated = _shownTranslated.asStateFlow()

    /** "Dịch" / "Xem bản gốc" for one post. */
    fun toggleTranslation(post: Post) {
        val no = post.no
        if (no in _shownTranslated.value) { _shownTranslated.value -= no; return }
        val previous = _translations.value[no]
        if (previous == TrState.Loading) return
        _translations.value += (no to TrState.Loading)
        viewModelScope.launch {
            val target = targetLang()
            if (previous is TrState.Done && previous.target == target) {
                _translations.value += (no to previous)
                _shownTranslated.value += no
                return@launch
            }
            _translations.value += (no to try {
                val lines = translator.translate(translatableLines(parseComment(post.com)), target)
                _shownTranslated.value += no
                TrState.Done(lines, target)
            } catch (e: Exception) {
                TrState.Failed(e.message ?: "lỗi không rõ")
            })
        }
    }

    fun toggleMode() {
        mode.value = if (mode.value == ViewMode.TREE) ViewMode.FLAT else ViewMode.TREE
    }
}
