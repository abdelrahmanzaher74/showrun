package io.github.abdelrahmanzaher74.showrun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data class EditRoute(val id: Long? = null)
@Serializable data class RouterRoute(val id: Long)
@Serializable data class FindingRoute(val routerId: Long, val index: Int)
@Serializable data class BackupRoute(val routerId: Long, val backupId: Long)
@Serializable data class KeyRoute(val id: Long)

@Composable
fun ShowRunNavigation() {
    val nav = rememberNavController()
    val back: () -> Unit = { nav.popBackStack() }
    NavHost(nav, HomeRoute, Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        composable<HomeRoute> {
            HomeScreen(hiltViewModel(), onRouter = { nav.navigate(RouterRoute(it)) }, onAdd = { nav.navigate(EditRoute()) })
        }
        composable<EditRoute> {
            EditScreen(
                hiltViewModel(), onBack = back,
                onSaved = { id, isNew -> if (isNew) nav.navigate(RouterRoute(id)) { popUpTo<HomeRoute>() } else nav.popBackStack() },
            )
        }
        composable<RouterRoute> {
            RouterScreen(
                hiltViewModel(), onBack = back,
                onEdit = { nav.navigate(EditRoute(it)) }, onKey = { nav.navigate(KeyRoute(it)) },
                onFinding = { id, index -> nav.navigate(FindingRoute(id, index)) }, onBackup = { id, backup -> nav.navigate(BackupRoute(id, backup)) },
            )
        }
        composable<FindingRoute> { FindingScreen(hiltViewModel(), back) }
        composable<BackupRoute> { BackupScreen(hiltViewModel(), back) }
        composable<KeyRoute> { KeyChangedScreen(hiltViewModel(), back) }
    }
}
