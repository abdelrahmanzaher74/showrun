package io.github.abdelrahmanzaher74.showrun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.abdelrahmanzaher74.showrun.R
import io.github.abdelrahmanzaher74.showrun.core.Change
import io.github.abdelrahmanzaher74.showrun.core.ChangeGroup
import io.github.abdelrahmanzaher74.showrun.core.ConfigDiff
import io.github.abdelrahmanzaher74.showrun.core.DiffLine
import io.github.abdelrahmanzaher74.showrun.core.HIDDEN
import io.github.abdelrahmanzaher74.showrun.data.Backup
import io.github.abdelrahmanzaher74.showrun.data.RouterRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** One backup next to the one before it. [previous] and [diff] are null for the first backup. */
data class BackupState(val router: String, val backup: Backup, val previous: Backup?, val diff: ConfigDiff?, val config: String)

@HiltViewModel
class BackupViewModel @Inject constructor(repository: RouterRepository, saved: SavedStateHandle) : ViewModel() {
    private val route = saved.toRoute<BackupRoute>()
    val state = flow {
        val router = repository.router(route.routerId).first() ?: return@flow
        val at = router.backups.indexOfFirst { it.id == route.backupId }.takeIf { it >= 0 } ?: return@flow
        val config = repository.configWithoutSecrets(route.backupId) ?: return@flow
        emit(BackupState(router.name, router.backups[at], router.backups.getOrNull(at + 1), repository.changes(route.backupId), config))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

@Composable
fun BackupScreen(model: BackupViewModel, onBack: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    state?.let { BackupContent(it, onBack) }
}

@Composable
fun BackupContent(state: BackupState, onBack: () -> Unit) {
    var whole by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(if (state.previous == null) R.string.backup_of else R.string.what_changed, state.router)
    Scaffold(topBar = { TopBar(title, onBack) }) { inner ->
        Column(
            Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 600.dp), Arrangement.spacedBy(12.dp)) {
                Text(
                    listOfNotNull(state.previous?.takenAt?.full(), state.backup.takenAt.full()).joinToString(" → "),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                )
                if (state.diff != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(stringResource(R.string.added, state.diff.added), color = MaterialTheme.panel.added, style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.removed, state.diff.removed), color = MaterialTheme.panel.removed, style = MaterialTheme.typography.titleSmall)
                    }
                    for (group in state.diff.groups) ChangeCard(group)
                }
                Card(gap = 6.dp) {
                    Text(stringResource(if (state.previous == null) R.string.check_first else R.string.check_then), style = MaterialTheme.typography.titleSmall)
                    TallyLine(state.backup.tally)
                }
                IconLine(LineIcons.Lock, stringResource(R.string.secrets_hidden))
                SecondButton(stringResource(if (whole) R.string.hide_config else R.string.show_config), { whole = !whole })
                if (whole) CodeBlock(state.config.trimEnd().lines())
            }
        }
    }
}

@Composable
private fun ChangeCard(group: ChangeGroup) = Card(padding = PaddingValues()) {
    Text(
        group.where, Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = ShowRunType.commandSmall,
    )
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    for (line in group.lines) ChangeLine(line)
}

@Composable
private fun ChangeLine(line: DiffLine) {
    val panel = MaterialTheme.panel
    val added = line.change == Change.ADDED
    Row(
        Modifier.fillMaxWidth().background(if (added) panel.addedGround else panel.removedGround).padding(horizontal = 10.dp, vertical = 3.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        Text(if (added) "+" else "−", Modifier.width(12.dp), color = if (added) panel.added else panel.removed, style = ShowRunType.commandStrong)
        Text(withHiddenWords(line.text), style = ShowRunType.commandSmall)
    }
}

/** Shows the hidden secrets as covered words, like a pen over paper. */
@Composable
private fun withHiddenWords(text: String) = buildAnnotatedString {
    val cover = SpanStyle(color = MaterialTheme.colorScheme.surfaceContainerLow, background = MaterialTheme.colorScheme.onSurface)
    val word = stringResource(R.string.hidden)
    text.split(HIDDEN).forEachIndexed { i, part ->
        if (i > 0) withStyle(cover) { append("\u00A0$word\u00A0") }
        append(part)
    }
}
