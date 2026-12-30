package io.github.abdelrahmanzaher74.showrun.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.abdelrahmanzaher74.showrun.R
import io.github.abdelrahmanzaher74.showrun.core.HostKey
import io.github.abdelrahmanzaher74.showrun.data.Login
import io.github.abdelrahmanzaher74.showrun.data.Problem
import io.github.abdelrahmanzaher74.showrun.data.ReadFailed
import io.github.abdelrahmanzaher74.showrun.data.RouterRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EditState(
    val id: Long? = null,
    val name: String = "",
    val host: String = "",
    val port: String = "22",
    val username: String = "",
    val password: String = "",
    val enablePassword: String = "",
    val oldEncryption: Boolean = false,
    /** What the router offered when it had only old algorithms. */
    val oldOffer: String? = null,
    val problem: Problem? = null,
    val problemDetail: String? = null,
    val busy: Boolean = false,
    /** Set while the user decides whether to trust a new router. */
    val newKey: HostKey? = null,
    val savedId: Long? = null,
) {
    val isNew get() = id == null
    val asksForEnable get() = enablePassword.isNotEmpty() || problem == Problem.NEEDS_ENABLE || problem == Problem.WRONG_ENABLE
    val complete
        get() = name.isNotBlank() && host.isNotBlank() && username.isNotBlank() && (password.isNotEmpty() || !isNew) &&
            port.toIntOrNull() in 1..65535 && (oldOffer == null || oldEncryption)
}

@HiltViewModel
class EditViewModel @Inject constructor(private val repository: RouterRepository, saved: SavedStateHandle) : ViewModel() {
    private val id = saved.toRoute<EditRoute>().id
    private val mutable = MutableStateFlow(EditState(id))
    val state = mutable.asStateFlow()

    private var trusted: HostKey? = null

    init {
        if (id != null) viewModelScope.launch {
            val router = repository.router(id).first() ?: return@launch
            trusted = router.trustedKey
            mutable.update {
                it.copy(
                    name = router.name, host = router.host, port = router.port.toString(), username = router.username,
                    oldEncryption = router.oldEncryption, oldOffer = router.problemDetail.takeIf { router.problem == Problem.OLD_ENCRYPTION },
                )
            }
        }
    }

    fun change(edit: EditState.() -> EditState) = mutable.update { it.edit().copy(problem = it.problem.takeIf { p -> p == Problem.NEEDS_ENABLE || p == Problem.WRONG_ENABLE }) }

    /** Another address is another router, so the old key says nothing about it. */
    fun changeAddress(edit: EditState.() -> EditState) {
        trusted = null
        change { edit().copy(oldOffer = null) }
    }

    fun refuseKey() = mutable.update { it.copy(newKey = null) }

    fun trustKey() {
        trusted = mutable.value.newKey
        mutable.update { it.copy(newKey = null) }
        test()
    }

    fun test() {
        val form = mutable.value
        if (form.busy || !form.complete) return
        mutable.update { it.copy(busy = true, problem = null) }
        viewModelScope.launch {
            val login = Login(
                form.name.trim(), form.host.trim(), form.port.toInt(), form.username.trim(),
                form.password.ifEmpty { null }, form.enablePassword.ifEmpty { null }, form.oldEncryption,
            )
            try {
                val reading = repository.test(login, trusted, id)
                val savedId = repository.save(login, checkNotNull(trusted), reading, id)
                mutable.update { it.copy(busy = false, savedId = savedId) }
            } catch (e: ReadFailed) {
                mutable.update {
                    when (e.problem) {
                        Problem.KEY_UNKNOWN, Problem.KEY_CHANGED -> it.copy(busy = false, newKey = e.offeredKey)
                        Problem.OLD_ENCRYPTION -> it.copy(busy = false, oldOffer = e.detail.orEmpty(), problem = e.problem.takeIf { form.oldEncryption })
                        else -> it.copy(busy = false, problem = e.problem, problemDetail = e.detail)
                    }
                }
            }
        }
    }
}

@Composable
fun EditScreen(model: EditViewModel, onBack: () -> Unit, onSaved: (id: Long, isNew: Boolean) -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.savedId) { state.savedId?.let { onSaved(it, state.isNew) } }
    val key = state.newKey
    if (key != null) {
        BackHandler(onBack = model::refuseKey)
        TrustContent(state.name, state.host, key, onTrust = model::trustKey, onCancel = model::refuseKey)
    } else {
        EditContent(state, onBack, model::change, model::changeAddress, model::test)
    }
}

@Composable
fun EditContent(
    state: EditState, onBack: () -> Unit, change: (EditState.() -> EditState) -> Unit, changeAddress: (EditState.() -> EditState) -> Unit, onTest: () -> Unit,
) {
    val title = if (state.isNew) stringResource(R.string.add_router) else stringResource(R.string.edit_router, state.name)
    FormPage(title, onBack, buttons = {
        MainButton(stringResource(if (state.busy) R.string.testing else R.string.test_and_save), onTest, enabled = state.complete, busy = state.busy)
    }) {
        Field(stringResource(R.string.name), state.name, { change { copy(name = it) } })
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Field(stringResource(R.string.address), state.host, { changeAddress { copy(host = it) } }, Modifier.weight(1f), KeyboardType.Uri)
            Field(stringResource(R.string.port), state.port, { v -> changeAddress { copy(port = v.filter(Char::isDigit).take(5)) } }, Modifier.width(92.dp), KeyboardType.Number)
        }
        Field(stringResource(R.string.username), state.username, { change { copy(username = it) } })
        SecretField(stringResource(if (state.isNew) R.string.password else R.string.password_keep), state.password, last = !state.asksForEnable) { change { copy(password = it) } }
        if (state.asksForEnable) SecretField(stringResource(R.string.enable_password), state.enablePassword, last = true) { change { copy(enablePassword = it) } }
        IconLine(LineIcons.Lock, stringResource(R.string.password_note))
        if (state.oldOffer != null) OldEncryptionCard(state.oldOffer, state.oldEncryption) { change { copy(oldEncryption = it) } }
        if (state.problem != null) ProblemCard(state.problem, state.problemDetail, state.name)
    }
}

@Composable
private fun OldEncryptionCard(offer: String, allowed: Boolean, onAllow: (Boolean) -> Unit) {
    val amber = MaterialTheme.panel.medium
    Card(border = amber) {
        IconLine(LineIcons.Warning, stringResource(R.string.old_title), color = amber, strong = true)
        Text(
            stringResource(R.string.old_text, offer.split(",").joinToString(", ")), Modifier.padding(top = 6.dp, bottom = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
        )
        Row(
            Modifier.fillMaxWidth().toggleable(allowed, role = Role.Switch, onValueChange = onAllow).padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.old_allow), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Switch(allowed, onCheckedChange = null)
        }
    }
}

@Composable
fun ProblemCard(problem: Problem, detail: String?, name: String, action: (@Composable () -> Unit)? = null) {
    val red = MaterialTheme.panel.high
    Card(border = red, gap = 4.dp) {
        IconLine(LineIcons.Warning, stringResource(problem.title()), color = red, strong = true)
        Text(problemText(problem, detail, name), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        action?.invoke()
    }
}

@Composable
fun TrustContent(name: String, host: String, key: HostKey, onTrust: () -> Unit, onCancel: () -> Unit) {
    var whole by rememberSaveable { mutableStateOf(false) }
    val words = remember(key) { key.asRouterPrintsIt() }
    FormPage(stringResource(R.string.trust_title), onCancel, buttons = {
        MainButton(stringResource(R.string.trust_yes), onTrust)
        SecondButton(stringResource(R.string.cancel), onCancel, quiet = true)
    }) {
        val soft = MaterialTheme.colorScheme.onSurfaceVariant
        Text(stringResource(R.string.trust_text, name), color = soft, style = MaterialTheme.typography.bodyLarge)
        Card(gap = 8.dp) {
            SectionLabel("$name · $host")
            Fingerprint(key)
        }
        if (words != null) Card(gap = 8.dp) {
            Text(stringResource(R.string.trust_check), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.trust_command), color = soft, style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(KEY_COMMAND, Modifier.weight(1f), style = ShowRunType.commandStrong)
                CopyButton(KEY_COMMAND, stringResource(R.string.copy_command))
            }
            Text(stringResource(R.string.trust_compare), color = soft, style = MaterialTheme.typography.bodyMedium)
            CodeBlock(words.chunked(WORDS_IN_LINE).map { it.joinToString(" ") }.let { if (whole) it else it.take(3) })
            if (!whole) TextButton({ whole = true }) { Text(stringResource(R.string.trust_whole), style = MaterialTheme.typography.titleSmall) }
        }
    }
}

private const val KEY_COMMAND = "show crypto key mypubkey rsa"
private const val WORDS_IN_LINE = 4

/** Broken into two lines at a fixed place, so two fingerprints are easy to compare. */
@Composable
fun Fingerprint(key: HostKey) {
    val (kind, value) = key.fingerprint.split(":", limit = 2)
    Text("$kind:\n" + value.chunked(22).joinToString("\n"), style = ShowRunType.fingerprint)
}

/** A page that scrolls, with its buttons always in reach at the bottom. */
@Composable
fun FormPage(title: String, onBack: () -> Unit, buttons: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(
        Modifier.imePadding(),
        topBar = { TopBar(title, onBack) },
        bottomBar = {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally,
            ) { Column(Modifier.widthIn(max = 600.dp), Arrangement.spacedBy(10.dp), content = buttons) }
        },
    ) { inner ->
        Column(
            Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { Column(Modifier.widthIn(max = 600.dp).fillMaxWidth(), Arrangement.spacedBy(14.dp), content = content) }
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, type: KeyboardType = KeyboardType.Text) {
    OutlinedTextField(
        value, onChange, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, shape = MaterialTheme.shapes.small,
        textStyle = ShowRunType.command.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize), colors = fieldColors(),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = type, imeAction = ImeAction.Next),
    )
}

@Composable
private fun SecretField(label: String, value: String, last: Boolean, onChange: (String) -> Unit) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, shape = MaterialTheme.shapes.small,
        textStyle = ShowRunType.command.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize), colors = fieldColors(),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = if (last) ImeAction.Done else ImeAction.Next),
        trailingIcon = {
            IconButton({ visible = !visible }) {
                Icon(if (visible) LineIcons.EyeOff else LineIcons.Eye, stringResource(if (visible) R.string.hide_password else R.string.show_password))
            }
        },
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.panel.field, unfocusedContainerColor = MaterialTheme.panel.field,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
)
