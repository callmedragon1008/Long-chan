# Chan Tree (4chan reader) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A read-only Android app that browses 4chan boards → catalog → thread and shows a thread as a collapsible, Reddit-style reply tree, with light/dark theme.

**Architecture:** Single-module Android app. Pure-Kotlin core (models, HTML comment parser, reply graph + row flattening) is unit-tested on the JVM with no device. A thin data layer (OkHttp + kotlinx.serialization) talks to the read-only JSON API. Compose UI with one ViewModel per screen and Navigation Compose.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), Navigation Compose, OkHttp + MockWebServer, kotlinx.serialization, Coil 3 (images), Media3 ExoPlayer (webm/mp4), DataStore Preferences, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-12-4chan-reader-design.md`

## Global Constraints

- Package / applicationId: `dev.chantree`. App label: `Long-chan` (renamed by user).
- minSdk 26, target/compile SDK = latest stable platform installed in Task 1.
- Read-only: no posting, captcha, login, thread watching, archives (spec non-goals).
- API base `https://a.4cdn.org/`, media base `https://i.4cdn.org/{board}/{tim}{ext}`, thumbs `{tim}s.jpg`.
- At most ~1 API request per second; send `If-Modified-Since` on repeat fetches.
- Quotes to the OP never create a parent. A post quoting several in-thread posts appears under each.
- Indentation stops growing after depth 6.
- Theme: System (default) / Light / Dark.
- Build on Java 25 if the pinned Gradle/AGP accept it; otherwise install JDK 21 user-level alongside, never replacing Java 25.
- Device testing on the user's phone via `adb` (USB debugging is enabled).

## Review Focus

1. **Quote to a missing/deleted post or another thread** (`>>999` not in thread, `>>>/g/123`): post becomes top-level; chip renders but does nothing, no crash. → test in Task 3 (`missingQuoteIsTopLevel`), Task 2 (`crossThreadQuoteIsNotAQuote`).
2. **Heavy multi-quoting in a 300+ post thread**: duplicates must not explode row count; non-home copies stay collapsed. → test in Task 3 (`duplicateSubtreesStayCollapsed`, `bigThreadFlattensFast`).
3. **Refresh while reading**: collapse state survives, new posts appear in place. → test in Task 3 (`overridesSurviveRebuild`); Task 7 keeps state in ViewModel keyed by row key.
4. **Thread 404 (pruned) or offline**: error message with retry, no crash. → test in Task 4 (`thread404ReturnsNotFound`).
5. **Odd post bodies**: no `com` (image-only), entities `&#039; &amp; &gt;`, `<wbr>` inside long URLs, spoilers. → tests in Task 2.

---

### Task 1: Toolchain and app skeleton on the phone

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradlew*`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/dev/chantree/MainActivity.kt`, `.gitignore`, `local.properties` (git-ignored)

**Interfaces:**
- Produces: a buildable project; `./gradlew :app:testDebugUnitTest` and `:app:assembleDebug` work; `adb` on a known path.

- [ ] **Step 1:** `git init` in the project root; commit the existing `docs/`.
- [ ] **Step 2:** Download Android command-line tools to `%LOCALAPPDATA%\Android\Sdk\cmdline-tools\latest`; run `sdkmanager --licenses` (show the user the licenses are being accepted for the SDK) and install `platform-tools`, latest stable `platforms;android-XX`, matching `build-tools`. Set `sdk.dir` in `local.properties`.
- [ ] **Step 3:** Get the latest stable Gradle distribution, generate the wrapper. Pin latest stable AGP, Kotlin, Compose BOM in `libs.versions.toml`. If the build refuses Java 25, install JDK 21 (Temurin zip under `%LOCALAPPDATA%`) and set `org.gradle.java.home` in `gradle.properties`.
- [ ] **Step 4:** `MainActivity` shows a Compose `Text("Chan Tree")`. INTERNET permission in manifest.
- [ ] **Step 5:** Run `./gradlew :app:assembleDebug`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 6:** Run `adb devices`. Expected: one device `device` (if `unauthorized`, ask the user to tap Allow on the phone). Run `adb install -r app/build/outputs/apk/debug/app-debug.apk`; ask the user to confirm the app opens.
- [ ] **Step 7:** Commit `chore: android project skeleton`.

### Task 2: Models and comment parser

**Files:**
- Create: `app/src/main/java/dev/chantree/data/Models.kt`, `app/src/main/java/dev/chantree/text/CommentParser.kt`
- Test: `app/src/test/java/dev/chantree/text/CommentParserTest.kt`

**Interfaces:**
- Produces:
  - `@Serializable data class Board(val board: String, val title: String, @SerialName("ws_board") val worksafe: Int = 1)`
  - `@Serializable data class Post(val no: Long, val resto: Long = 0, val time: Long, val name: String? = null, val sub: String? = null, val com: String? = null, val tim: Long? = null, val ext: String? = null, val filename: String? = null, val w: Int? = null, val h: Int? = null, @SerialName("tn_w") val tnW: Int? = null, @SerialName("tn_h") val tnH: Int? = null, val spoiler: Int? = null, val id: String? = null, @SerialName("country_name") val countryName: String? = null, val replies: Int? = null, val images: Int? = null, @SerialName("last_modified") val lastModified: Long? = null)`
  - `@Serializable data class ThreadResponse(val posts: List<Post>)`, `@Serializable data class CatalogPage(val page: Int, val threads: List<Post>)`, `@Serializable data class BoardsResponse(val boards: List<Board>)`
  - `sealed interface Segment { data class Text(val text: String, val greentext: Boolean, val spoiler: Boolean); data class Quote(val no: Long); data class CrossLink(val text: String); data class Url(val url: String); data object LineBreak }`
  - `fun parseComment(com: String?): List<Segment>`
  - `fun quotedPostNumbers(com: String?): List<Long>` — in-thread quotes only, distinct, in order.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun nullCommentIsEmpty() = assertEquals(emptyList<Segment>(), parseComment(null))
@Test fun quoteLinkParsed() = assertEquals(listOf(111L, 222L),
    quotedPostNumbers("""<a href="#p111" class="quotelink">&gt;&gt;111</a><br><a href="#p222" class="quotelink">&gt;&gt;222</a> hi"""))
@Test fun duplicateQuotesDeduped() = assertEquals(listOf(111L),
    quotedPostNumbers("""<a href="#p111" class="quotelink">&gt;&gt;111</a> <a href="#p111" class="quotelink">&gt;&gt;111</a>"""))
@Test fun crossThreadQuoteIsNotAQuote() {
    val com = """<a href="/g/thread/123#p456" class="quotelink">&gt;&gt;&gt;/g/456</a>"""
    assertEquals(emptyList<Long>(), quotedPostNumbers(com))
    assertTrue(parseComment(com).single() is Segment.CrossLink)
}
@Test fun greentextAndEntities() = assertEquals(
    listOf(Segment.Text(">it's & ok", greentext = true, spoiler = false)),
    parseComment("""<span class="quote">&gt;it&#039;s &amp; ok</span>"""))
@Test fun spoiler() = assertEquals(listOf(Segment.Text("x", false, true)), parseComment("<s>x</s>"))
@Test fun wbrJoinsUrl() = assertEquals(listOf(Segment.Url("https://example.com/abcdef")),
    parseComment("https://example.com/abc<wbr>def"))
@Test fun brIsLineBreak() = assertEquals(
    listOf(Segment.Text("a", false, false), Segment.LineBreak, Segment.Text("b", false, false)),
    parseComment("a<br>b"))
```

- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests "*CommentParserTest*"`. Expected: FAIL (unresolved references).
- [ ] **Step 3:** Implement. Approach: small hand-written tag scanner over `com` (only `a`, `span.quote`, `s`, `br`, `wbr` matter; unknown tags dropped, text kept), entity decode for `&gt; &lt; &amp; &quot; &#039;` and numeric `&#NNN;`, URL detection on plain text with a `https?://\S+` regex after `<wbr>` removal. Adjacent Text segments with identical flags are merged.
- [ ] **Step 4:** Run tests. Expected: PASS.
- [ ] **Step 5:** Commit `feat: post models and comment parser`.

### Task 3: Reply graph and visible rows

**Files:**
- Create: `app/src/main/java/dev/chantree/tree/ReplyGraph.kt`, `app/src/main/java/dev/chantree/tree/Rows.kt`
- Test: `app/src/test/java/dev/chantree/tree/ReplyGraphTest.kt`

**Interfaces:**
- Consumes: `Post`, `quotedPostNumbers` (Task 2).
- Produces:
  - `class ReplyGraph(posts: List<Post>)` (first post is OP) with `val op: Post`, `fun post(no: Long): Post?`, `fun parents(no: Long): List<Long>` (in-thread, non-OP, ascending), `fun children(no: Long): List<Long>` (ascending; for OP use `topLevel`), `val topLevel: List<Long>`, `fun homeParent(no: Long): Long?` (= `parents(no).firstOrNull()`), `fun homeKey(no: Long): String?`, `fun descendantCount(no: Long): Int` (unique descendants, memoized).
  - Row key = post numbers from top-level down joined by `/`, e.g. `"3/4/6"`.
  - `data class Row(val key: String, val post: Post, val depth: Int, val isHome: Boolean, val collapsed: Boolean, val hiddenReplies: Int, val quotes: List<Long>, val alsoUnder: List<Long>)` — `depth` is the true depth (UI clamps indent at 6); `alsoUnder` = other parents when `isHome`, home parent when not; `hiddenReplies` = `descendantCount` when collapsed else 0.
  - `fun flattenRows(graph: ReplyGraph, overrides: Map<String, Boolean>): List<Row>` — `overrides[key] = true` means collapsed. Default: non-home rows with children collapsed, home rows expanded. Children of a collapsed row are not emitted.
  - `fun expandPathTo(graph: ReplyGraph, no: Long, overrides: Map<String, Boolean>): Map<String, Boolean>` — sets `false` for every ancestor key on the home path so the post's home row is visible.

Fixture used by tests: OP 1; 2 quotes 1; 3 quotes 2; 4 quotes 2 and 3; 5 quotes 1 and 3; 6 quotes 999; 7 quotes 4.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun opQuoteIsTopLevel() = assertEquals(listOf(2L, 6L), graph.topLevel)
@Test fun opPlusOtherGoesUnderOtherOnly() = assertEquals(listOf(3L), graph.parents(5))
@Test fun missingQuoteIsTopLevel() = assertTrue(6L in graph.topLevel)
@Test fun multiQuoteAppearsUnderEachParent() {
    val keys = flattenRows(graph, emptyMap()).map { it.key }
    assertEquals(listOf("2", "2/3", "2/3/4", "2/3/5", "2/4", "2/4/7", "6"), keys)
}
@Test fun homeIsLowestParent() {
    val rows = flattenRows(graph, emptyMap()).filter { it.post.no == 4L }
    assertEquals(listOf("2/4" to true, "2/3/4" to false).sortedBy { it.first },
                 rows.map { it.key to it.isHome }.sortedBy { it.first })
}
@Test fun duplicateSubtreesStayCollapsed() {
    val dup = flattenRows(graph, emptyMap()).single { it.key == "2/3/4" }
    assertTrue(dup.collapsed); assertEquals(1, dup.hiddenReplies)  // 7 hidden
}
@Test fun collapseHidesDescendants() =
    assertEquals(listOf("2", "6"), flattenRows(graph, mapOf("2" to true)).map { it.key })
@Test fun expandPathToShowsHome() {
    val o = expandPathTo(graph, 7, mapOf("2" to true))
    assertTrue(flattenRows(graph, o).any { it.key == "2/4/7" })
}
@Test fun overridesSurviveRebuild() {
    val bigger = ReplyGraph(fixture + post(8, quotes = listOf(3)))
    assertTrue(flattenRows(bigger, mapOf("2/3" to true)).none { it.key.startsWith("2/3/") })
}
@Test(timeout = 1000) fun bigThreadFlattensFast() {
    // 500 posts, each quotes the 3 previous posts
    val rows = flattenRows(ReplyGraph(chain(500, fanIn = 3)), emptyMap())
    assertTrue(rows.size < 2_000)
}
```

- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests "*ReplyGraphTest*"`. Expected: FAIL.
- [ ] **Step 3:** Implement. Build parent/child maps once in the constructor (quotes to OP, to self, to later or unknown posts ignored). `flattenRows` is an iterative DFS that emits rows lazily from the maps, never materialising a full tree, so non-home copies cost one row until expanded. `homeKey` walks `homeParent` up to a top-level post.
- [ ] **Step 4:** Run tests. Expected: PASS.
- [ ] **Step 5:** Commit `feat: reply graph and tree rows`.

### Task 4: API client

**Files:**
- Create: `app/src/main/java/dev/chantree/data/ChanApi.kt`
- Test: `app/src/test/java/dev/chantree/data/ChanApiTest.kt`

**Interfaces:**
- Consumes: models (Task 2).
- Produces:
  - `sealed interface ApiResult<out T> { data class Ok<T>(val value: T); data object NotModified; data object NotFound; data class Failure(val message: String) }`
  - `class ChanApi(baseUrl: String = "https://a.4cdn.org/", client: OkHttpClient = ...)` with `suspend fun boards(): ApiResult<List<Board>>`, `suspend fun catalog(board: String): ApiResult<List<Post>>` (pages flattened, bump order), `suspend fun thread(board: String, no: Long): ApiResult<List<Post>>`.
  - `fun mediaUrl(board: String, post: Post): String?`, `fun thumbUrl(board: String, post: Post): String?`.
  - Keeps last `Last-Modified` per URL and sends `If-Modified-Since`; a mutex spaces requests ≥1000 ms apart.

- [ ] **Step 1: Write failing tests** (MockWebServer)

```kotlin
@Test fun parsesThread()       // 200 with 2 posts → Ok with nos [1, 2]
@Test fun thread404ReturnsNotFound()   // 404 → NotFound
@Test fun sendsIfModifiedSince()       // 1st response has Last-Modified; 2nd request header equals it; 304 → NotModified
@Test fun networkErrorIsFailure()      // server shut down → Failure
@Test fun mediaUrls() = assertEquals("https://i.4cdn.org/g/123s.jpg", thumbUrl("g", Post(no = 1, time = 0, tim = 123, ext = ".png")))
```

- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests "*ChanApiTest*"`. Expected: FAIL.
- [ ] **Step 3:** Implement with OkHttp on `Dispatchers.IO`, `Json { ignoreUnknownKeys = true }`. Unknown JSON fields must not break parsing.
- [ ] **Step 4:** Run tests. Expected: PASS.
- [ ] **Step 5:** Commit `feat: 4chan API client`.

### Task 5: Theme, settings, navigation, Boards screen

**Files:**
- Create: `ui/theme/Theme.kt`, `data/Settings.kt`, `ui/AppNav.kt`, `ui/boards/BoardsScreen.kt`, `ui/boards/BoardsViewModel.kt`, `ui/settings/SettingsScreen.kt` (all under `app/src/main/java/dev/chantree/`)
- Modify: `MainActivity.kt`

**Interfaces:**
- Consumes: `ChanApi.boards()`.
- Produces: `enum class ThemeMode { SYSTEM, LIGHT, DARK }`; `class Settings(context)` with `val themeMode: Flow<ThemeMode>`, `suspend fun setThemeMode(m)`, `val favorites: Flow<Set<String>>`, `suspend fun toggleFavorite(board)`; `@Composable fun ChanTreeTheme(mode: ThemeMode, content)`; routes `boards`, `catalog/{board}`, `thread/{board}/{no}`, `media/{board}/{no}`, `settings`.

- [ ] **Step 1:** Theme: Reddit-like — dark surface near-black `#0B0B0B` with cards `#1A1A1B`, light surface `#DAE0E6` with white cards, accent orange `#FF4500`; rounded 16 dp cards; depth guide colors a fixed 6-color cycle.
- [ ] **Step 2:** Boards screen: favorites section on top (star toggle), then all boards `/{board}/ - {title}`; loading, error+retry states. Settings screen: three-way theme picker.
- [ ] **Step 3:** `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL; `adb install -r ...`; ask user to check boards list and theme toggle on the phone.
- [ ] **Step 4:** Commit `feat: boards screen, theme and settings`.

### Task 6: Catalog screen

**Files:**
- Create: `ui/catalog/CatalogScreen.kt`, `ui/catalog/CatalogViewModel.kt`

**Interfaces:**
- Consumes: `ChanApi.catalog`, `thumbUrl`, `parseComment` (for first line when no `sub`).
- Produces: navigation to `thread/{board}/{no}`.

- [ ] **Step 1:** Cards: thumbnail (Coil), subject or first ~3 lines of comment, `N replies · M images · <relative age>`. Pull-to-refresh. Sort menu: Bump (default) / Replies / Newest.
- [ ] **Step 2:** Build, install, user checks a busy board scrolls smoothly.
- [ ] **Step 3:** Commit `feat: catalog screen`.

### Task 7: Thread screen with the reply tree

**Files:**
- Create: `ui/thread/ThreadScreen.kt`, `ui/thread/PostItem.kt`, `ui/thread/ThreadViewModel.kt`

**Interfaces:**
- Consumes: `ChanApi.thread`, `ReplyGraph`, `flattenRows`, `expandPathTo`, `parseComment`, `Row`.
- Produces: navigation to `media/{board}/{no}`.

- [ ] **Step 1:** ViewModel holds `graph`, `overrides: Map<String, Boolean>`, `mode: Tree|Flat`, exposes `rows`. Refresh rebuilds the graph and keeps `overrides`; `NotModified` keeps current data; `NotFound` shows "Thread no longer exists".
- [ ] **Step 2:** UI: `LazyColumn` with `key = row.key`. OP card first. Each row: depth guide lines (indent `min(depth, 6) * 12.dp`), header (name, ID, flag, relative time, `No.`), "↪ >>111 >>222" chips (OP chip labelled `>>OP`), thumbnail, body from segments (greentext green, spoiler hidden until tapped, URLs clickable), "also under >>N" marker, "▸ N replies" when collapsed. Tap header or guide line toggles collapse.
- [ ] **Step 3:** Chip tap: `overrides = expandPathTo(...)`, then `listState.animateScrollToItem(index of homeKey)` and highlight that row for ~1.5 s. Chips to missing posts are shown greyed and do nothing.
- [ ] **Step 4:** Toolbar toggle Tree / Flat (Flat = all posts chronological, no indent, chips still jump).
- [ ] **Step 5:** Build, install. Ask user to open a busy thread and check: follow a branch, collapse, tap a multi-quote chip, refresh.
- [ ] **Step 6:** Commit `feat: thread reply tree`.

### Task 8: Media viewer

**Files:**
- Create: `ui/media/MediaViewer.kt`

**Interfaces:**
- Consumes: thread posts from `ThreadViewModel` (shared via the thread's back-stack entry), `mediaUrl`.

- [ ] **Step 1:** `HorizontalPager` over posts with media, starting at the tapped one. Images: Coil with pinch-zoom/pan (double-tap toggles 2×). `.webm`/`.mp4`: Media3 `PlayerView`, looping, released on page change and on leave.
- [ ] **Step 2:** Build, install, user checks an image and a webm.
- [ ] **Step 3:** Commit `feat: media viewer`.

### Task 9: Release APK

**Files:**
- Modify: `app/build.gradle.kts` (release signing from a local keystore, R8 enabled), `.gitignore` (keystore).

- [ ] **Step 1:** Generate `chantree.keystore` with `keytool` (user's own; not committed). Add R8 keep rules for kotlinx.serialization if needed.
- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest :app:assembleRelease` → tests pass, BUILD SUCCESSFUL.
- [ ] **Step 3:** `adb install -r app/build/outputs/apk/release/app-release.apk` (uninstall debug first if signatures clash — ask the user since it clears favorites). User does a final pass.
- [ ] **Step 4:** Commit `chore: release build`.
