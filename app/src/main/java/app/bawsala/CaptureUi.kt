package app.bawsala

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun CaptureSection() {
    val c = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) c.startForegroundService(
            Intent(c, CaptureService::class.java).putExtra("code", r.resultCode).putExtra("data", r.data))
    }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(1000); tick++ } }
    val heroes = remember(tick) { Heroes.load(c) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("أبطالي من اللعبة", style = MaterialTheme.typography.titleLarge)
        Text("ابدأ الالتقاط، واختر نافذة اللعبة، ثم تصفح الأبطال في «السمات» أو «المهارة».")
        Row {
            Button({ ask.launch(c.getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent()) }) { Text("ابدأ الالتقاط") }
            TextButton({ c.stopService(Intent(c, CaptureService::class.java)) }) { Text("إيقاف") }
        }
        for (h in heroes) {
            val id = h.getJSONArray("sigs").getString(0)
            key(id) {
                val saved = h.getLong("power")
                val pending = h.getLong("pending")
                var name by remember { mutableStateOf(h.getString("name")) }
                var power by remember(pending, saved) { mutableStateOf((if (pending > 0) pending else saved).toString()) }
                val value = power.toLongOrNull()
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Image(remember { Heroes.image(h).asImageBitmap() }, null, Modifier.height(32.dp))
                        if (pending == 0L) Text("${h.getString("name")}: $saved")
                        else {
                            OutlinedTextField(name, { name = it }, label = { Text("اسم البطل") })
                            OutlinedTextField(power, { power = it }, label = { Text("القوة") })
                            if (value != null && (value > 20_000_000 || (saved > 0 && abs(value - saved) > saved * 3 / 10)))
                                Text("قيمة غير معتادة، تحقّق منها", color = MaterialTheme.colorScheme.error)
                            Button({ Heroes.approve(c, id, name.trim(), value!!); tick++ }, enabled = name.isNotBlank() && value != null) { Text("اعتماد") }
                        }
                        TextButton({ Heroes.remove(c, id); tick++ }) { Text("حذف") }
                    }
                }
            }
        }
    }
}
