package com.ttech.driverecord.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ttech.driverecord.DriveContainer
import com.ttech.driverecord.domain.DriveShare
import com.ttech.driverecord.domain.DriveSummary
import com.ttech.driverecord.domain.ShareOptions
import com.ttech.driverecord.map.ShareShape
import com.ttech.driverecord.share.Sns
import com.ttech.driverecord.share.SnsShare
import com.ttech.track.domain.TrackPoint
import java.io.IOException
import kotlinx.coroutines.launch

/** SNS への共有。載る画像と文章を見て、直してから、送り先を選ぶ */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShareSheet(container: DriveContainer, drive: DriveSummary, points: List<TrackPoint>, dark: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apps = remember { SnsShare.installed(context) }
    var options by remember { mutableStateOf(ShareOptions()) }
    var edited by remember { mutableStateOf<String?>(null) }
    var image by remember { mutableStateOf<Bitmap?>(null) }
    var rendering by remember { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }
    val text = edited ?: DriveShare.text(drive, options)

    LaunchedEffect(options, dark) {
        // 設定を変えた直後に、隠す前の画像を送れないよう、先に消す
        image = null
        rendering = true
        image = container.images.render(drive, points, dark, options)?.bitmap
        rendering = false
    }

    fun share(sns: Sns?) {
        val preview = image ?: return
        val shape = sns?.shape ?: ShareShape.Post
        val current = options
        sending = true
        scope.launch {
            try {
                val bitmap = if (shape == ShareShape.Post) preview else container.images.render(drive, points, dark, current, shape)?.bitmap ?: preview
                val uri = SnsShare.writeImage(context, bitmap)
                val needsPaste = sns != null && sns.pasteText && text.isNotBlank()
                if (needsPaste) SnsShare.copyText(context, text)
                val opened = SnsShare.open(context, uri, text, sns)
                val notice = when {
                    !opened -> "${sns?.label ?: "共有先"}を開けませんでした"
                    needsPaste -> "投稿文をコピーしました。${sns?.label}で貼り付けてください"
                    else -> null
                }
                if (notice != null) Toast.makeText(context, notice, Toast.LENGTH_LONG).show()
            } catch (_: IOException) {
                Toast.makeText(context, "画像を保存できませんでした。端末の空き容量を確かめてください", Toast.LENGTH_LONG).show()
            } finally {
                sending = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("SNSで共有", style = MaterialTheme.typography.titleLarge)
            Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
                val b = image
                when {
                    b != null -> Image(
                        b.asImageBitmap(),
                        contentDescription = "共有する画像",
                        modifier = Modifier.aspectRatio(ShareShape.Post.width.toFloat() / ShareShape.Post.height, matchHeightConstraintsFirst = true)
                            .clip(RoundedCornerShape(12.dp)).background(MapDark),
                    )
                    rendering -> CircularProgressIndicator()
                    else -> Text(
                        if (options.hideEnds) "出発・到着の付近を隠すと、地図に出せるルートが残りません" else "画像を作れませんでした",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            OptionRow("出発・到着の付近を隠す", "半径500mのルートと、地名・時刻を載せません", options.hideEnds) { options = options.copy(hideEnds = it) }
            OptionRow("最高速度を載せる", null, options.showMaxSpeed) { options = options.copy(showMaxSpeed = it) }
            OutlinedTextField(value = text, onValueChange = { edited = it }, label = { Text("投稿文") }, modifier = Modifier.fillMaxWidth())

            val enabled = image != null && !sending
            if (sending) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (apps.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    apps.forEach { sns -> FilledTonalButton(enabled = enabled, onClick = { share(sns) }) { Text(sns.label) } }
                }
            }
            Button(enabled = enabled, modifier = Modifier.fillMaxWidth(), onClick = { share(null) }) {
                Text(if (apps.isEmpty()) "共有先を選ぶ" else "その他のアプリ")
            }
        }
    }
}

@Composable
private fun OptionRow(title: String, note: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
