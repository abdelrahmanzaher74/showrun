package io.github.abdelrahmanzaher74.showrun.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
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
import io.github.abdelrahmanzaher74.showrun.core.HostKey
import io.github.abdelrahmanzaher74.showrun.data.ReadFailed
import io.github.abdelrahmanzaher74.showrun.data.Router
import io.github.abdelrahmanzaher74.showrun.data.RouterRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class KeyChangedViewModel @Inject constructor(private val repository: RouterRepository, saved: SavedStateHandle) : ViewModel() {
    private val id = saved.toRoute<KeyRoute>().id
    val router = repository.router(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun trust(key: HostKey, onDone: () -> Unit) = viewModelScope.launch {
        // Leaving this page must not stop the read that follows
        withContext(NonCancellable) {
            repository.trust(id, key)
            onDone()
            try {
                repository.refresh(id)
            } catch (_: ReadFailed) {
                // saved with the router, and shown on its page
            }
        }
    }
}

@Composable
fun KeyChangedScreen(model: KeyChangedViewModel, onBack: () -> Unit) {
    val router by model.router.collectAsStateWithLifecycle()
    router?.let { KeyChangedContent(it, onStop = onBack, onTrust = { key -> model.trust(key, onBack) }) }
}

@Composable
fun KeyChangedContent(router: Router, onStop: () -> Unit, onTrust: (HostKey) -> Unit) {
    val offered = router.offeredKey ?: return
    val red = MaterialTheme.panel.high
    FormPage(stringResource(R.string.changed_title), onStop, buttons = {
        MainButton(stringResource(R.string.changed_stop), onStop)
        SecondButton(stringResource(R.string.changed_trust), { onTrust(offered) }, quiet = true)
    }) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(LineIcons.Warning, null, Modifier.size(26.dp), tint = red)
            Text(stringResource(R.string.changed_warning), color = red, style = MaterialTheme.typography.titleMedium)
        }
        Text(stringResource(R.string.changed_text, router.name), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        if (router.trustedKey != null && router.trustedAt != null) Card(gap = 6.dp) {
            SectionLabel(stringResource(R.string.changed_trusted, router.trustedAt.day()))
            Fingerprint(router.trustedKey)
        }
        Card(border = red, gap = 6.dp) {
            SectionLabel(stringResource(R.string.changed_offered), color = red)
            Fingerprint(offered)
        }
        IconLine(LineIcons.Lock, stringResource(R.string.changed_not_sent))
    }
}
