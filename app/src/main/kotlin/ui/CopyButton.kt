package io.github.abdelrahmanzaher74.showrun.ui

import android.content.ClipData
import android.os.Build
import android.widget.Toast
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import io.github.abdelrahmanzaher74.showrun.R
import kotlinx.coroutines.launch

@Composable
fun CopyButton(text: String, label: String) {
    val copy = rememberCopy()
    IconButton({ copy(text) }) { Icon(LineIcons.Copy, label) }
}

@Composable
fun rememberCopy(): (String) -> Unit {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val done = stringResource(R.string.copied)
    return { text ->
        scope.launch {
            clipboard.setClipEntry(ClipData.newPlainText("ShowRun", text).toClipEntry())
            // Android 13 and later shows its own message
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) Toast.makeText(context, done, Toast.LENGTH_SHORT).show()
        }
    }
}
