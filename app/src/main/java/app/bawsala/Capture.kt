package app.bawsala

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.util.Base64
import android.view.WindowManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import kotlin.math.abs

class CaptureService : Service() {
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private val handler = Handler(Looper.getMainLooper())
    private val ocr = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private var held: Bitmap? = null
    private var last: IntArray? = null
    private var done: IntArray? = null
    private var busy = false

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        if (i == null || i.action == "stop") { stopSelf(); return START_NOT_STICKY }
        if (projection != null) return START_NOT_STICKY
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("c", "الالتقاط", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 1, Intent(this, CaptureService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "c").setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("بوصلة النجاة تقرأ الشاشة")
            .addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?, "إيقاف", stop).build()).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        else startForeground(7, n)
        @Suppress("DEPRECATION") val data = i.getParcelableExtra<Intent>("data")!!
        val p = getSystemService(MediaProjectionManager::class.java).getMediaProjection(i.getIntExtra("code", 0), data)
            ?: run { stopSelf(); return START_NOT_STICKY }
        projection = p
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { stopSelf() }
            override fun onCapturedContentResize(width: Int, height: Int) { resize(width, height) }
        }, handler)
        var w = resources.displayMetrics.widthPixels
        var h = resources.displayMetrics.heightPixels
        if (Build.VERSION.SDK_INT >= 30) getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds.let { w = it.width(); h = it.height() }
        val r = ImageReader.newInstance(w, h, android.graphics.PixelFormat.RGBA_8888, 2)
        reader = r
        display = p.createVirtualDisplay("bawsala", w, h, resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, handler)
        handler.post(tick)
        return START_NOT_STICKY
    }

    private fun resize(w: Int, h: Int) {
        val old = reader ?: return
        if (old.width == w && old.height == h) return
        val r = ImageReader.newInstance(w, h, android.graphics.PixelFormat.RGBA_8888, 2)
        display?.resize(w, h, resources.displayMetrics.densityDpi)
        display?.surface = r.surface
        reader = r; old.close(); held = null; last = null
    }

    private val tick = object : Runnable {
        override fun run() { grab(); handler.postDelayed(this, 700) }
    }

    /** يقرأ فقط حين تستقر الشاشة وتكون مختلفة عن آخر ما قُرئ. */
    private fun grab() {
        if (busy) return
        val img = reader?.acquireLatestImage()
        if (img == null) { held?.let { read(it) }; return }
        val plane = img.planes[0]
        val full = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, img.height, Bitmap.Config.ARGB_8888)
        full.copyPixelsFromBuffer(plane.buffer)
        val b = Bitmap.createBitmap(full, 0, 0, img.width, img.height)
        img.close()
        val s = small(b)
        val stable = last?.let { diff(it, s) < 8 } == true
        last = s; held = b
        if (stable) read(b)
    }

    private fun small(b: Bitmap) = IntArray(512).also {
        Bitmap.createScaledBitmap(b, 16, 32, true).getPixels(it, 0, 16, 0, 0, 16, 32)
    }
    private fun diff(a: IntArray, b: IntArray) = a.indices.sumOf { abs(Color.green(a[it]) - Color.green(b[it])) } / a.size

    private fun read(b: Bitmap) {
        val s = small(b)
        if (done?.let { diff(it, s) < 3 } == true) return
        done = s; busy = true
        ocr.process(InputImage.fromBitmap(b, 0)).addOnSuccessListener { text ->
            for (line in text.textBlocks.flatMap { it.lines }) {
                val box = line.boundingBox ?: continue
                val area = nameArea(box.exactCenterX() / b.width, box.exactCenterY() / b.height) ?: continue
                val digits = line.text.filter { it.isDigit() }
                if (digits.length !in 6..8) continue
                val crop = Bitmap.createBitmap(b, (area[0] * b.width).toInt(), (area[1] * b.height).toInt(),
                    ((area[2] - area[0]) * b.width).toInt(), ((area[3] - area[1]) * b.height).toInt())
                val sig = signature(crop) ?: continue
                Heroes.seen(this, sig, crop, digits.toLong())
            }
        }.addOnCompleteListener { busy = false }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        display?.release(); reader?.close(); projection?.stop()
        super.onDestroy()
    }
}

/** بصمة اسم البطل كما يظهر على جهازك، دون أي أصول مضمنة. */
fun signature(b: Bitmap): String? {
    val px = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
    val lit = px.indices.filter { Color.green(px[it]) > 165 }
    if (lit.size < 30) return null
    val x0 = lit.minOf { it % b.width }; val x1 = lit.maxOf { it % b.width }
    val y0 = lit.first() / b.width; val y1 = lit.last() / b.width
    val t = Bitmap.createScaledBitmap(Bitmap.createBitmap(b, x0, y0, x1 - x0 + 1, y1 - y0 + 1), 48, 16, true)
    return buildString { for (y in 0 until 16) for (x in 0 until 48) append(if (Color.green(t.getPixel(x, y)) > 140) '1' else '0') }
}

object Heroes {
    private fun prefs(c: Context) = c.getSharedPreferences("cap", Context.MODE_PRIVATE)
    fun load(c: Context): List<JSONObject> = JSONArray(prefs(c).getString("heroes", "[]")).let { a -> List(a.length()) { a.getJSONObject(it) } }
    private fun store(c: Context, l: List<JSONObject>) = prefs(c).edit().putString("heroes", JSONArray(l).toString()).apply()
    private fun sigs(h: JSONObject) = h.getJSONArray("sigs").let { a -> List(a.length()) { a.getString(it) } }

    fun seen(c: Context, sig: String, crop: Bitmap, power: Long) {
        val all = load(c).toMutableList()
        val hit = all.firstOrNull { h -> sigs(h).any { s -> s.indices.count { s[it] != sig[it] } <= 60 } }
        if (hit == null) {
            val out = ByteArrayOutputStream().also { crop.compress(Bitmap.CompressFormat.PNG, 100, it) }
            all += JSONObject().put("sigs", JSONArray().put(sig)).put("name", "").put("power", 0L).put("pending", power)
                .put("img", Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP))
        } else hit.put("pending", if (hit.getLong("power") == power) 0L else power)
        store(c, all)
    }

    fun image(h: JSONObject): Bitmap = Base64.decode(h.getString("img"), Base64.NO_WRAP).let { BitmapFactory.decodeByteArray(it, 0, it.size) }

    fun approve(c: Context, key: String, name: String, power: Long) {
        val all = load(c).toMutableList()
        val me = all.firstOrNull { sigs(it)[0] == key } ?: return
        val same = all.firstOrNull { it !== me && it.getString("name") == name }
        if (same != null) { sigs(me).forEach { same.getJSONArray("sigs").put(it) }; all.remove(me) }
        (same ?: me).put("name", name).put("power", power).put("pending", 0L)
        store(c, all)
    }

    fun remove(c: Context, key: String) = store(c, load(c).filterNot { sigs(it)[0] == key })
}
