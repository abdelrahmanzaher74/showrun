package io.github.abdelrahmanzaher74.showrun.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.abdelrahmanzaher74.showrun.R
import io.github.abdelrahmanzaher74.showrun.core.Finding
import io.github.abdelrahmanzaher74.showrun.core.Level
import io.github.abdelrahmanzaher74.showrun.core.PortState
import io.github.abdelrahmanzaher74.showrun.core.RouterInterface
import io.github.abdelrahmanzaher74.showrun.data.Backup
import io.github.abdelrahmanzaher74.showrun.data.Problem
import io.github.abdelrahmanzaher74.showrun.data.ReadFailed
import io.github.abdelrahmanzaher74.showrun.data.Router
import io.github.abdelrahmanzaher74.showrun.data.RouterRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RouterState(val router: Router? = null, val findings: List<Finding>? = null, val reading: Boolean = false)

/** What a read that worked has to say. [backup] is null when nothing changed. */
class ReadResult(val backup: Backup?)

@HiltViewModel
class RouterViewModel @Inject constructor(private val repository: RouterRepository, saved: SavedStateHandle) : ViewModel() {
    private val id = saved.toRoute<RouterRoute>().id
    private val router = repository.router(id)

    /** Checked again only when there is a new backup. */
    private val findings = router.map { it?.backups?.firstOrNull()?.id }.distinctUntilChanged().map { repository.securityCheck(id)?.findings }

    val state = combine(router, findings, repository.reading) { router, findings, reading -> RouterState(router, findings, id in reading) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RouterState())

    private val resultChannel = Channel<ReadResult>(Channel.BUFFERED)
    val results = resultChannel.receiveAsFlow()

    fun read() = viewModelScope.launch {
        try {
            resultChannel.send(ReadResult(repository.refresh(id)))
        } catch (_: ReadFailed) {
            // saved with the router, and shown from there
        }
    }

    fun delete() = viewModelScope.launch { repository.delete(id) }
}

@Composable
fun RouterScreen(
    model: RouterViewModel, onBack: () -> Unit, onEdit: (Long) -> Unit, onKey: (Long) -> Unit, onFinding: (Long, Int) -> Unit, onBackup: (Long, Long) -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(model) {
        model.results.collect { result ->
            val backup = result.backup
            if (backup == null) {
                snackbar.showSnackbar(resources.getString(R.string.no_change))
            } else if (!backup.isFirst) {
                val text = resources.getString(R.string.saved_change, backup.added, backup.removed)
                val answer = snackbar.showSnackbar(text, resources.getString(R.string.show))
                if (answer == SnackbarResult.ActionPerformed) state.router?.let { onBackup(it.id, backup.id) }
            }
        }
    }
    val router = state.router ?: return
    RouterContent(
        router, state.findings, state.reading, snackbar, onBack, onRead = { model.read() }, onEdit = { onEdit(router.id) }, onKey = { onKey(router.id) },
        onDelete = { model.delete(); onBack() }, onFinding = { onFinding(router.id, it) }, onBackup = { onBackup(router.id, it) },
    )
}

@Composable
fun RouterContent(
    router: Router, findings: List<Finding>?, reading: Boolean, snackbar: SnackbarHostState, onBack: () -> Unit, onRead: () -> Unit, onEdit: () -> Unit,
    onKey: () -> Unit, onDelete: () -> Unit, onFinding: (Int) -> Unit, onBackup: (Long) -> Unit, startTab: Int = 0,
) {
    var tab by rememberSaveable { mutableIntStateOf(startTab) }
    var lowOpen by rememberSaveable { mutableStateOf(false) }
    var asksDelete by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopBar(router.name, onBack) {
                RefreshAction(reading, stringResource(R.string.read_again), onRead)
                RouterMenu(router.demo, onEdit) { asksDelete = true }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            block(gap = 12) {
                Faceplate(
                    router.name, if (router.demo) router.ios.orEmpty() else router.host, router.ports.toSockets(known = router.problem != Problem.NO_ANSWER),
                    big = true, demo = router.demo, reading = reading, cable = 5.dp,
                )
            }
            if (router.problem != null) block(gap = 12) {
                ProblemCard(router.problem, router.problemDetail, router.name) {
                    when (router.problem) {
                        Problem.KEY_CHANGED, Problem.KEY_UNKNOWN -> if (router.offeredKey != null) TextButton(onKey) { Text(stringResource(R.string.changed_look)) }
                        Problem.OLD_ENCRYPTION, Problem.WRONG_LOGIN, Problem.NEEDS_ENABLE, Problem.WRONG_ENABLE -> TextButton(onEdit) { Text(stringResource(R.string.edit)) }
                        else -> Unit
                    }
                }
            }
            if (router.readAt != null) block(gap = 4) { Facts(router) }
            item {
                PrimaryTabRow(tab, containerColor = Color.Transparent) {
                    listOf(R.string.tab_ports, R.string.tab_security, R.string.tab_backups).forEachIndexed { i, title ->
                        Tab(tab == i, { tab = i }, text = { Text(stringResource(title), style = MaterialTheme.typography.titleSmall) }, unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            when (tab) {
                0 -> ports(router)
                1 -> security(findings, lowOpen, { lowOpen = !lowOpen }, onFinding)
                else -> backups(router, onBackup)
            }
        }
    }
    if (asksDelete) DeleteDialog(router.name, onCancel = { asksDelete = false }, onDelete = onDelete)
}

/** One full-width piece of the page, kept to a readable width on tablets. */
private fun LazyListScope.block(gap: Int = 0, content: @Composable () -> Unit) = item {
    Box(Modifier.widthIn(max = 632.dp).fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = gap.dp)) { content() }
}

@Composable
private fun RouterMenu(demo: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton({ open = true }) { Icon(LineIcons.More, stringResource(R.string.more)) }
        DropdownMenu(open, { open = false }) {
            if (!demo) DropdownMenuItem({ Text(stringResource(R.string.edit)) }, { open = false; onEdit() })
            DropdownMenuItem({ Text(stringResource(R.string.delete)) }, { open = false; onDelete() })
        }
    }
}

@Composable
private fun DeleteDialog(name: String, onCancel: () -> Unit, onDelete: () -> Unit) = AlertDialog(
    onDismissRequest = onCancel,
    title = { Text(stringResource(R.string.delete_title, name)) },
    text = { Text(stringResource(R.string.delete_text)) },
    confirmButton = { TextButton(onDelete) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
    dismissButton = { TextButton(onCancel) { Text(stringResource(R.string.cancel)) } },
)

@Composable
private fun Facts(router: Router) = Card {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((label, value) in listOf(R.string.model to router.model, R.string.ios to router.ios, R.string.running_for to router.uptime)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(label), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Text(value ?: stringResource(R.string.unknown), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

private fun LazyListScope.ports(router: Router) {
    val (ports, inside) = router.interfaces.partition { it.isPort }
    val known = router.problem == null
    if (!known && router.readAt != null) block {
        SectionLabel(stringResource(R.string.last_read, router.readAt.short()), Modifier.padding(top = 14.dp).offset(y = 6.dp))
    }
    if (ports.isNotEmpty()) block { InterfaceList(ports, known, Modifier.padding(top = 14.dp)) }
    if (inside.isNotEmpty()) block {
        SectionLabel(stringResource(R.string.inside_router), Modifier.padding(top = 14.dp, bottom = 8.dp))
    }
    if (inside.isNotEmpty()) block { InterfaceList(inside, known) }
    block {
        Column(Modifier.padding(top = 14.dp), Arrangement.spacedBy(8.dp)) {
            router.readAt?.takeIf { known }?.let {
                Text(stringResource(R.string.read_at, it.full()), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            if (router.oldEncryption) IconLine(LineIcons.Warning, stringResource(R.string.old_in_use), color = MaterialTheme.panel.medium)
        }
    }
}

@Composable
private fun InterfaceList(interfaces: List<RouterInterface>, known: Boolean, modifier: Modifier = Modifier) = Card(modifier, padding = PaddingValues()) {
    interfaces.forEachIndexed { i, port ->
        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        InterfaceLine(port, known)
    }
}

/** When the router did not answer now, [known] is false and the light stays off. The words tell the last known state. */
@Composable
private fun InterfaceLine(port: RouterInterface, known: Boolean) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val (word, color) = when (port.state) {
        PortState.UP -> R.string.state_up to soft
        PortState.DOWN -> R.string.state_down to MaterialTheme.panel.high
        PortState.SHUT -> R.string.state_shut to MaterialTheme.panel.medium
    }
    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        val lit = known && port.state != PortState.SHUT
        val light = if (!lit) soft else if (port.state == PortState.UP) Color(0xFF1F9D5B) else Color(0xFFD98200)
        Canvas(Modifier.size(15.dp, 9.dp)) {
            drawRoundRect(light, cornerRadius = CornerRadius(1.5.dp.toPx()), style = if (lit) Fill else Stroke(1.5.dp.toPx()))
        }
        Column(Modifier.weight(1f)) {
            Text(port.name, style = ShowRunType.portName)
            port.description?.let { Text(it, color = soft, style = MaterialTheme.typography.bodySmall) }
        }
        Column(horizontalAlignment = Alignment.End) {
            if (port.address != null) Text(port.address.orEmpty(), style = ShowRunType.commandStrong)
            else Text(stringResource(R.string.no_address), color = soft, style = MaterialTheme.typography.bodySmall)
            Text(stringResource(word), color = color, style = MaterialTheme.typography.bodySmall.copy(fontWeight = MaterialTheme.typography.titleSmall.fontWeight))
        }
    }
}

private fun LazyListScope.security(findings: List<Finding>?, lowOpen: Boolean, onLow: () -> Unit, onFinding: (Int) -> Unit) {
    if (findings.isNullOrEmpty()) {
        block {
            Card(Modifier.padding(top = 14.dp), gap = 4.dp) {
                if (findings == null) {
                    Text(stringResource(R.string.no_config), style = MaterialTheme.typography.bodyMedium)
                } else {
                    IconLine(LineIcons.Check, stringResource(R.string.nothing_found), color = MaterialTheme.colorScheme.onSurface, strong = true)
                    Text(stringResource(R.string.nothing_found_text), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        return
    }
    val numbered = findings.withIndex().toList()
    // Low findings stay folded while something more serious is waiting
    val foldLow = findings.any { it.level != Level.LOW }
    for (level in Level.entries) {
        val group = numbered.filter { it.value.level == level }
        if (group.isEmpty()) continue
        if (level == Level.LOW && foldLow) {
            block {
                Card(Modifier.padding(top = 14.dp).clickable(onClick = onLow), padding = PaddingValues(horizontal = 14.dp, vertical = 13.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        LevelMark(level)
                        Text(stringResource(R.string.count_low, group.size), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Icon(if (lowOpen) LineIcons.Down else LineIcons.Next, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (!lowOpen) continue
        } else {
            block { SectionLabel(stringResource(level.title()) + "  ${group.size}", Modifier.padding(top = 16.dp, bottom = 8.dp)) }
        }
        block { FindingList(group, Modifier.padding(top = if (level == Level.LOW && foldLow) 8.dp else 0.dp), onFinding) }
    }
}

fun Level.title() = when (this) {
    Level.HIGH -> R.string.level_high
    Level.MEDIUM -> R.string.level_medium
    Level.LOW -> R.string.level_low
}

@Composable
private fun FindingList(findings: List<IndexedValue<Finding>>, modifier: Modifier, onFinding: (Int) -> Unit) = Card(modifier, padding = PaddingValues()) {
    findings.forEachIndexed { i, (index, finding) ->
        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth().clickable { onFinding(index) }.padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            LevelMark(finding.level)
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Text(finding.problem, style = MaterialTheme.typography.titleSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium))
                Text(finding.where, color = MaterialTheme.colorScheme.onSurfaceVariant, style = ShowRunType.commandSmall)
            }
            Icon(LineIcons.Next, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun LazyListScope.backups(router: Router, onBackup: (Long) -> Unit) {
    if (router.backups.isEmpty()) {
        block { Card(Modifier.padding(top = 14.dp)) { Text(stringResource(R.string.no_config), style = MaterialTheme.typography.bodyMedium) } }
        return
    }
    val readAt = router.readAt
    if (readAt != null && readAt > router.backups.first().takenAt) block {
        Card(Modifier.padding(top = 14.dp), gap = 4.dp) {
            IconLine(LineIcons.Check, stringResource(R.string.unchanged), color = MaterialTheme.colorScheme.onSurface, strong = true)
            Text(
                stringResource(R.string.unchanged_text, readAt.short()), Modifier.padding(start = 27.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    block {
        Card(Modifier.padding(top = 14.dp), padding = PaddingValues()) {
            router.backups.forEachIndexed { i, backup ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth().clickable { onBackup(backup.id) }.padding(14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                        Text(backup.takenAt.full(), style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (backup.isFirst) stringResource(R.string.first_backup) else stringResource(R.string.lines_changed, backup.added, backup.removed),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                        )
                        TallyLine(backup.tally)
                    }
                    Icon(LineIcons.Next, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    block { IconLine(LineIcons.Lock, stringResource(R.string.backups_note), Modifier.padding(top = 16.dp)) }
}
