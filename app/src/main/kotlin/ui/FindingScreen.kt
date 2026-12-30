package io.github.abdelrahmanzaher74.showrun.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import io.github.abdelrahmanzaher74.showrun.core.maskSecrets
import io.github.abdelrahmanzaher74.showrun.data.RouterRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class FindingViewModel @Inject constructor(repository: RouterRepository, saved: SavedStateHandle) : ViewModel() {
    private val route = saved.toRoute<FindingRoute>()
    val finding = flow { emit(repository.securityCheck(route.routerId)?.findings?.getOrNull(route.index)) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

@Composable
fun FindingScreen(model: FindingViewModel, onBack: () -> Unit) {
    val finding by model.finding.collectAsStateWithLifecycle()
    finding?.let { FindingContent(it, onBack) }
}

@Composable
fun FindingContent(finding: Finding, onBack: () -> Unit) {
    val copy = rememberCopy()
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    FormPage(stringResource(finding.level.title()), onBack, buttons = {
        MainButton(stringResource(R.string.copy_fix), { copy(finding.commands.joinToString("\n")) }, icon = LineIcons.Copy)
    }) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            LevelMark(finding.level)
            Text(finding.where, color = soft, style = ShowRunType.commandStrong)
        }
        Text(finding.problem, style = MaterialTheme.typography.titleLarge)
        Text(finding.rule.why, color = soft, style = MaterialTheme.typography.bodyLarge)
        if (finding.evidence.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionLabel(stringResource(R.string.in_config))
            val shown = finding.evidence.map(::maskSecrets)
            CodeBlock(shown, marked = if (shown.size == 1) setOf(0) else shown.indices.drop(1).toSet())
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionLabel(stringResource(R.string.the_fix))
            CodeBlock(finding.commands)
        }
        finding.rule.careful?.let {
            Card(gap = 4.dp) {
                IconLine(LineIcons.Warning, stringResource(R.string.before_paste), color = MaterialTheme.panel.medium, strong = true)
                Text(it, color = soft, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text(stringResource(R.string.paste_yourself), Modifier.padding(bottom = 8.dp), color = soft, style = MaterialTheme.typography.bodyMedium)
    }
}
