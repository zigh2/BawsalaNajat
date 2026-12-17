package app.bawsala

import android.content.Context
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipInputStream

/** يفكّ الحزمة إلى مجلد خاص بالتطبيق، دون السماح بالخروج منه. */
fun importPack(c: Context, uri: Uri): Boolean = runCatching {
    val dir = File(c.filesDir, "pack_new").also { it.deleteRecursively(); it.mkdirs() }
    ZipInputStream(c.contentResolver.openInputStream(uri)!!).use { z ->
        generateSequence { z.nextEntry }.forEach { e ->
            val out = File(dir, e.name).canonicalFile
            if (!e.isDirectory && out.path.startsWith(dir.canonicalPath + File.separator)) {
                out.parentFile!!.mkdirs(); out.outputStream().use { z.copyTo(it) }
            }
        }
    }
    if (!File(dir, "data.json").exists()) false
    else { File(c.filesDir, "pack").deleteRecursively(); dir.renameTo(File(c.filesDir, "pack")) }
}.getOrDefault(false)

@Composable
fun Catalog(kind: String, prefs: SharedPreferences) {
    val c = LocalContext.current
    var rev by remember { mutableIntStateOf(0) }
    var msg by remember { mutableStateOf("") }
    var q by remember { mutableStateOf("") }
    var edit by remember { mutableStateOf<Int?>(null) }
    var typed by remember { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) { msg = if (importPack(c, u)) "تم الاستيراد" else "ملف غير صالح"; rev++ }
    }
    Button({ pick.launch(arrayOf("application/zip", "application/octet-stream")) }) { Text("استيراد الحزمة") }
    if (msg.isNotEmpty()) Text(msg)
    val file = File(c.filesDir, "pack/data.json")
    if (!file.exists()) Text("لم تستورد حزمة بيانات بعد.")
    else {
        val root = remember(rev) { JSONObject(file.readText()) }
        val names = remember(rev, edit) { prefs.items("names").associate { it.substringBefore('|') to it.substringAfter('|') } }
        val arr = root.getJSONArray(kind)
        Text("بيانات بتاريخ ${root.getString("date")} • ${arr.length()} عنصراً")
        OutlinedTextField(q, { q = it }, label = { Text("بحث") })
        var last = ""
        for (k in 0 until arr.length()) {
            val e = arr.getJSONObject(k)
            val name = names["$kind$k"] ?: e.getString("n")
            if (q.isNotBlank() && !(name + e.getString("v") + e.getString("s")).contains(q.trim(), true)) continue
            if (e.getString("g") != last) { last = e.getString("g"); Text(last, style = MaterialTheme.typography.titleMedium) }
            val icon = remember(rev, k) { File(c.filesDir, "pack/icons/${e.getString("i")}").takeIf { e.getString("i").isNotEmpty() && it.exists() }
                ?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() } }
            Row(Modifier.fillMaxWidth().clickable { edit = k; typed = name }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) Image(icon, null, Modifier.size(44.dp)) else Spacer(Modifier.size(44.dp))
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text(name)
                    if (e.getString("s").isNotEmpty()) Text(e.getString("s"), style = MaterialTheme.typography.bodySmall)
                }
                Text(e.getString("v"))
            }
        }
        edit?.let { k ->
            AlertDialog({ edit = null }, confirmButton = {
                TextButton({
                    prefs.edit().putStringSet("names", prefs.items("names").filterNot { it.startsWith("$kind$k|") }.toSet() + "$kind$k|${typed.trim()}").apply(); edit = null
                }) { Text("حفظ الاسم") }
            }, text = { OutlinedTextField(typed, { typed = it }, label = { Text("الاسم") }) })
        }
    }
}
