package app.bawsala

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.time.Instant

private class Found(val line: Bitmap, val seconds: Long)

/** وقت التقاط الصورة إن أتاحه المصدر خلال آخر 24 ساعة، وإلا الآن. */
private fun takenAt(c: Context, uri: Uri): Long {
    val now = Instant.now().epochSecond
    val at = runCatching {
        c.contentResolver.query(uri, null, null, null, null)?.use { q ->
            if (!q.moveToFirst()) return@use null
            fun col(n: String) = q.getColumnIndex(n).takeIf { it >= 0 }?.let { q.getLong(it) }?.takeIf { it > 0 }
            col("datetaken")?.div(1000) ?: col("date_added") ?: col("last_modified")?.div(1000)
        }
    }.getOrNull()
    return at?.takeIf { it in (now - 86400)..now } ?: now
}

@Composable
fun ShareScreen(uri: Uri, prefs: SharedPreferences, close: () -> Unit) {
    val c = LocalContext.current
    var found by remember(uri) { mutableStateOf<List<Found>?>(null) }
    val taken = remember(uri) { takenAt(c, uri) }
    LaunchedEffect(uri) {
        val bmp = runCatching { c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull()
        if (bmp == null) { found = emptyList(); return@LaunchedEffect }
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(InputImage.fromBitmap(bmp, 0))
            .addOnSuccessListener { text ->
                found = text.textBlocks.flatMap { it.lines }.flatMap { line ->
                    val box = line.boundingBox ?: return@flatMap emptyList<Found>()
                    val top = (box.top - box.height() * 2).coerceAtLeast(0)
                    val bottom = (box.bottom + box.height()).coerceAtMost(bmp.height)
                    findDurations(line.text).mapNotNull { d ->
                        val s = parseTimer(d.replace(" ", "").replace("d", "d ")) ?: return@mapNotNull null
                        Found(Bitmap.createBitmap(bmp, 0, top, bmp.width, bottom - top), s)
                    }
                }
            }.addOnFailureListener { found = emptyList() }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(close) { Text("تم") }
        val list = found
        if (list == null) Text("جارٍ قراءة المؤقتات…")
        else if (list.isEmpty()) Text("لم أجد مؤقتاً في هذه الصورة.")
        else list.forEach { f ->
            var slot by remember(f) { mutableIntStateOf(-1) }
            var name by remember(f) { mutableStateOf("") }
            var added by remember(f) { mutableStateOf(false) }
            val title = if (slot < 0) "" else if (SLOTS[slot] == "آخر") name.trim() else SLOTS[slot]
            val end = taken + f.seconds
            Image(f.line.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
            Text("المتبقي: ${fmt((end - Instant.now().epochSecond).coerceAtLeast(0))}")
            Chips(SLOTS, { it == slot }) { slot = it; added = false }
            if (slot >= 0 && SLOTS[slot] == "آخر") OutlinedTextField(name, { name = it; added = false }, label = { Text("الاسم") })
            Button({ putTimer(prefs, title, end); added = true; scheduleAlerts(c) }, enabled = title.isNotEmpty() && !added) {
                Text(if (added) "أُضيف" else "إضافة")
            }
            HorizontalDivider()
        }
    }
}
