# 4chan Reader (Android) — Design

Date: 2026-12-12

## Intent and why

The user reads 4chan on Android with KurobaEx. Threads there are a flat list
of posts linked by `>>12345678` quotes, so it is hard to follow who is
replying to whom. They want a read-only Android app (installable APK) that
shows replies as a **Reddit-style nested tree**, with a **light and dark
theme**. A Reddit-like look overall is welcome (the user shared a screenshot
of the Reddit app's dark feed as reference: card list, rounded cards, clear
metadata line, generous spacing).

Success: opening a busy thread and being able to follow a conversation by
reading down a branch, without jumping around.

## Goals

- Browse: board list → board catalog → thread.
- Thread view as a collapsible reply tree built from `>>` quotes.
- Light / dark theme (follow system by default, plus a manual toggle).
- Reddit-like visual style.
- View images (fullscreen, pinch-zoom) and videos (webm/mp4) attached to posts.

## Non-goals (v1)

- Posting, replying, captcha, login.
- Thread watching / notifications, archives, search across boards.
- iOS or any other platform.

## Anti-goals

- A tree that is harder to read than the flat list (e.g. indentation running
  off-screen, or duplicated posts flooding the view).
- Sluggish scrolling on threads with several hundred posts.

## Constraints

- Data comes from 4chan's public read-only JSON API:
  - boards: `https://a.4cdn.org/boards.json`
  - catalog: `https://a.4cdn.org/{board}/catalog.json`
  - thread: `https://a.4cdn.org/{board}/thread/{no}.json`
  - media: `https://i.4cdn.org/{board}/{tim}{ext}`, thumbs `{tim}s.jpg`
  - Respect API rules: at most ~1 request/second, use `If-Modified-Since`.
- Post body (`com`) is HTML: quotes appear as
  `<a href="#p123" class="quotelink">&gt;&gt;123</a>`, greentext as
  `<span class="quote">`, spoilers `<s>`, line breaks `<br>`.
- Build machine: Windows 11, Java 25 installed, no Android SDK yet (to be
  installed; ~60 GB free). Output: a debug-signed or self-signed release APK
  the user sideloads.
- Toolchain (builder's call): install the Android command-line tools + SDK
  under the user profile (no Android Studio needed). If the pinned Gradle/AGP
  versions don't run on Java 25, install a JDK 21 alongside it (user-level,
  not replacing Java 25) and point Gradle at it.
- Tree-building logic gets unit tests that run on the build machine (no
  device needed).
- Device testing (user's choice): on the user's own Android phone, no
  emulator. The plan has hand-off points where the user installs the APK and
  reports back (scrolling, media, look). If the user enables USB debugging,
  the builder installs via adb instead.

## Approaches

1. **Kotlin + Jetpack Compose — chosen.** Native, smooth long lists, small
   APK, built-in Material 3 light/dark theming, easy collapsible tree.
2. Flutter — also smooth, but extra SDK and larger APK; iOS not needed.
3. Web app wrapped with Capacitor — fast to iterate but weaker scrolling on
   long threads and needs Node installed.

The user picked 1.

## Reply tree — decided by the user

- A post's parents are the posts it quotes **within the same thread**.
- **A post quoting several posts (`>>111 >>222`) appears under each of them.**
- Every post shows a "replying to" line with chips for each post it quotes
  (`↪ >>111  >>222`). **Tapping a chip jumps to that post in the tree** and
  briefly highlights it.

## Reply tree — builder's calls (proposals, user may correct)

- Posts that quote nothing in the thread (or only quote the OP) are top-level
  replies under the OP. Quotes to OP count as top-level, not nested under OP
  card. Cross-thread / cross-board quotes (`>>>/g/123`) and quotes to deleted
  posts do not create parents; they render as plain links.
- Quotes to the OP never create a parent. A post quoting OP **and** >>222
  sits under >>222 only; the OP quote still shows as a chip.
- Since quotes only point to earlier posts, the graph has no cycles. Order
  siblings by post number (chronological).
- Duplicates: the first occurrence of a post (under its lowest-numbered
  parent) is its "home". Other occurrences render the post normally but
  with their children **collapsed by default** and a small "also under
  >>111" marker, to keep duplicated subtrees from flooding the view.
- A chip jumps to the target's home occurrence, expanding collapsed
  ancestors as needed.
- Indentation: thin colored vertical guide lines per depth (Reddit style);
  indentation stops growing after depth 6, deeper levels keep the depth
  color but no extra indent.
- Tap a post header (or its guide line) to collapse/expand its subtree;
  collapsed shows "▸ N replies".
- Optional toggle in the thread toolbar: Tree / Flat (chronological).

## Screens

1. **Boards** — list of boards (`/g/ - Technology`), favorites pinned on top
   (star toggle, stored locally).
2. **Catalog** — Reddit-style cards: thumbnail, subject/first line,
   replies/images counts, age. Pull to refresh. Sort: bump order (default),
   reply count, newest.
3. **Thread** — OP card at top, then the reply tree. Pull to refresh (keeps
   collapse state). Posts show name, ID/flag if present, relative time,
   post number, attached thumbnail, body with greentext, spoilers (tap to
   reveal), and clickable links.
4. **Media viewer** — fullscreen image with pinch-zoom; webm/mp4 via Media3
   ExoPlayer; swipe between media in the thread.
5. **Settings** — theme: System / Light / Dark.

## Left to the builder

Architecture inside the app (ViewModels, repository, caching), libraries
(e.g. Retrofit/Ktor/OkHttp, kotlinx.serialization, Coil for images, Media3),
HTML-to-AnnotatedString parsing approach, exact colors and typography
(within "Reddit-like"), min SDK (suggest 26), and how the APK is signed.

## Addendum (2026-12-12): translation — decided by the user

- Posts show the **original text by default**, with a **"Dịch" button below
  each post**; tapping shows the translation, tapping again shows the original.
- Builder's calls: on-device Google ML Kit Translation (free, no key, offline
  after a ~30 MB language model download), source language auto-detected with
  ML Kit Language ID; target language chosen in Settings, default Vietnamese.
  Translation keeps greentext lines and skips quote links/URLs.
