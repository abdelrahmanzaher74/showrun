package io.github.abdelrahmanzaher74.showrun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.abdelrahmanzaher74.showrun.R
import io.github.abdelrahmanzaher74.showrun.core.PortState
import io.github.abdelrahmanzaher74.showrun.data.Problem
import io.github.abdelrahmanzaher74.showrun.data.Router
import io.github.abdelrahmanzaher74.showrun.data.RouterRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [routers] is null until the database answers, so the welcome screen does not flash. */
data class HomeState(val routers: List<Router>? = null, val reading: Set<Long> = emptySet())

@HiltViewModel
class HomeViewModel @Inject constructor(private val repository: RouterRepository) : ViewModel() {
    val state = combine(repository.routers, repository.reading, ::HomeState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    fun openDemo(onReady: (Long) -> Unit) = viewModelScope.launch {
        val id = repository.addDemo()
        onReady(id)
        repository.refresh(id)
    }

    fun readAll() = viewModelScope.launch { repository.refreshAll() }
}

@Composable
fun HomeScreen(model: HomeViewModel, onRouter: (Long) -> Unit, onAdd: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val routers = state.routers ?: return
    if (routers.isEmpty()) WelcomeContent(onDemo = { model.openDemo(onRouter) }, onAdd = onAdd)
    else RoutersContent(routers, state.reading, onRouter, onAdd, onReadAll = { model.readAll() })
}

@Composable
fun WelcomeContent(onDemo: () -> Unit, onAdd: () -> Unit) {
    val ground = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxSize().background(ground).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(36.dp))
            Faceplate(
                "R1", "7206VXR · IOS 15.3", listOf(Socket("0/0", PortState.UP), Socket("1/0", PortState.UP), Socket("1/1", PortState.SHUT)),
                big = true, demo = true, cable = 250.dp,
            )
            // The cables go down behind the page
            Box(Modifier.fillMaxWidth().height(226.dp).background(Brush.verticalGradient(0.55f to ground.copy(alpha = 0f), 0.96f to ground)))
            Column(Modifier.background(ground).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.welcome_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
                Text(stringResource(R.string.welcome_text), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            }
            Column(Modifier.background(ground), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MainButton(stringResource(R.string.welcome_demo), onDemo)
                SecondButton(stringResource(R.string.welcome_add), onAdd)
                Text(
                    stringResource(R.string.welcome_note), Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
fun RoutersContent(routers: List<Router>, reading: Set<Long>, onRouter: (Long) -> Unit, onAdd: () -> Unit, onReadAll: () -> Unit) {
    Scaffold(
        topBar = {
            TopBar(stringResource(R.string.routers), onBack = null) {
                RefreshAction(reading.isNotEmpty(), stringResource(R.string.read_all), onReadAll)
            }
        },
        bottomBar = {
            Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                MainButton(stringResource(R.string.add_router), onAdd, Modifier.widthIn(max = 600.dp), icon = LineIcons.Add)
            }
        },
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(routers, key = { it.id }) { RouterUnit(it, it.id in reading, Modifier.widthIn(max = 600.dp).clickable { onRouter(it.id) }) }
        }
    }
}

@Composable
private fun RouterUnit(router: Router, reading: Boolean, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Faceplate(
            router.name, listOfNotNull(router.model, router.host.takeUnless { router.demo } ?: router.ios).joinToString(" · "),
            router.ports.toSockets(known = router.problem != Problem.NO_ANSWER), demo = router.demo, reading = reading,
        )
        Card(padding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)) {
            // The counts move to a second line when they do not fit next to the status
            FlowRow(
                Modifier.fillMaxWidth().heightIn(min = 21.dp), Arrangement.SpaceBetween, Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.padding(end = 8.dp)) { RouterStatus(router, reading) }
                val tally = router.tally
                if (router.problem != null && router.readAt != null) {
                    Text(
                        stringResource(R.string.last_read, router.readAt.short()), color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else if (tally != null) {
                    TallyLine(tally)
                }
            }
        }
    }
}

@Composable
private fun RouterStatus(router: Router, reading: Boolean) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val notUp = router.ports.filter { it.state != PortState.UP }
    when {
        reading -> IconLine(LineIcons.Refresh, stringResource(R.string.reading), color = soft, strong = true)
        router.problem != null -> IconLine(LineIcons.Warning, stringResource(router.problem.title()), color = MaterialTheme.panel.high, strong = true)
        router.readAt == null -> IconLine(LineIcons.Refresh, stringResource(R.string.never_read), color = soft)
        router.ports.isEmpty() -> IconLine(LineIcons.Check, stringResource(R.string.no_ports), color = soft)
        notUp.isEmpty() -> IconLine(LineIcons.Check, stringResource(R.string.all_ports_up), color = soft, strong = true)
        notUp.size > 1 -> IconLine(
            LineIcons.Warning, pluralStringResource(R.plurals.ports_not_up, notUp.size, notUp.size), color = MaterialTheme.panel.medium, strong = true,
        )
        else -> IconLine(
            LineIcons.Warning, color = MaterialTheme.panel.medium, strong = true,
            text = stringResource(if (notUp[0].state == PortState.SHUT) R.string.port_shut else R.string.port_down, notUp[0].number),
        )
    }
}

fun Problem.title() = when (this) {
    Problem.NO_ANSWER -> R.string.fail_no_answer
    Problem.OLD_ENCRYPTION -> R.string.fail_old
    Problem.KEY_CHANGED, Problem.KEY_UNKNOWN -> R.string.fail_key
    Problem.WRONG_LOGIN -> R.string.fail_login
    Problem.NEEDS_ENABLE -> R.string.fail_enable
    Problem.WRONG_ENABLE -> R.string.fail_enable_wrong
    Problem.REFUSED -> R.string.fail_refused
    Problem.OTHER -> R.string.fail_other
}

@Composable
fun problemText(problem: Problem, detail: String?, name: String): String = when (problem) {
    Problem.NO_ANSWER -> stringResource(R.string.fail_no_answer_text)
    Problem.OLD_ENCRYPTION -> stringResource(R.string.fail_old_text)
    Problem.KEY_CHANGED, Problem.KEY_UNKNOWN -> stringResource(R.string.changed_text, name)
    Problem.WRONG_LOGIN -> stringResource(R.string.fail_login_text)
    Problem.NEEDS_ENABLE -> stringResource(R.string.fail_enable_text)
    Problem.WRONG_ENABLE -> stringResource(R.string.fail_enable_wrong_text)
    Problem.REFUSED -> stringResource(R.string.fail_refused_text, detail.orEmpty())
    Problem.OTHER -> stringResource(R.string.fail_other_text, detail.orEmpty())
}
