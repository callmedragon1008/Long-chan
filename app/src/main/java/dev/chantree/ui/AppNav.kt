package dev.chantree.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.chantree.ui.boards.BoardsScreen
import dev.chantree.ui.catalog.CatalogScreen
import dev.chantree.ui.media.MediaViewer
import dev.chantree.ui.settings.SettingsScreen
import dev.chantree.ui.thread.ThreadScreen
import kotlinx.serialization.Serializable

@Serializable data object BoardsRoute
@Serializable data object SettingsRoute
@Serializable data class CatalogRoute(val board: String)
@Serializable data class ThreadRoute(val board: String, val no: Long)
@Serializable data class MediaRoute(val board: String, val thread: Long, val startPost: Long)

@Composable
fun AppNav() {
    val nav = rememberNavController()
    NavHost(nav, startDestination = BoardsRoute) {
        composable<BoardsRoute> {
            BoardsScreen(onOpenBoard = { nav.navigate(CatalogRoute(it)) }, onOpenSettings = { nav.navigate(SettingsRoute) })
        }
        composable<SettingsRoute> { SettingsScreen(onBack = { nav.popBackStack() }) }
        composable<CatalogRoute> { entry ->
            val r = entry.toRoute<CatalogRoute>()
            CatalogScreen(r.board, onBack = { nav.popBackStack() }, onOpenThread = { nav.navigate(ThreadRoute(r.board, it)) })
        }
        composable<ThreadRoute> { entry ->
            val r = entry.toRoute<ThreadRoute>()
            ThreadScreen(r.board, r.no, onBack = { nav.popBackStack() }, onOpenMedia = { nav.navigate(MediaRoute(r.board, r.no, it)) })
        }
        composable<MediaRoute> { entry ->
            val r = entry.toRoute<MediaRoute>()
            MediaViewer(r.board, r.thread, r.startPost, onBack = { nav.popBackStack() })
        }
    }
}
