package com.shimaniwa.game

import android.content.Context
import android.graphics.*
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONObject

private class Sheet(val bmp: Bitmap, val w: Int, val h: Int, val n: Int, val dirs: Int, val fps: Int, val ax: Int, val ay: Int, val k: Float)

class Gambar(private val context: Context) {
    private val meta = JSONObject(context.assets.open("art/manifest.json").bufferedReader().use { it.readText() })
    // aset buatan AI menimpa aset bawaan yang namanya sama
    private val custom = JSONObject(context.assets.open("art/manifest_ai.json").bufferedReader().use { it.readText() })
    private val src = Rect()
    private val dst = RectF()
    private val cache = ConcurrentHashMap<String, Sheet>()

    private fun sheet(name: String) = cache.getOrPut(name) {
        val own = custom.optJSONObject(name)
        val m = own ?: meta.getJSONObject(name)
        val f = m.getJSONArray("frame")
        val a = m.getJSONArray("anchor")
        val bmp = context.assets.open(if (own != null) "art/ai_$name.png" else "art/$name.png").use { BitmapFactory.decodeStream(it)!! }
        Sheet(bmp, f.getInt(0), f.getInt(1), m.getInt("frames"), m.getInt("dirs"), m.getInt("fps"), a.getInt(0), a.getInt(1), m.optDouble("k", 1.0).toFloat())
    }

    // Aset digambar 1/3 ukuran asli: satu petak = 32x16 satuan dunia
    fun draw(canvas: Canvas, name: String, x: Float, y: Float, time: Double, dir: Int, paint: Paint, mirror: Boolean = false) {
        val s = sheet(name)
        val frame = (time * s.fps).toInt().mod(s.n)
        val row = dir % s.dirs
        val k = s.k
        canvas.save()
        if (mirror) canvas.scale(-1f, 1f, x, y)
        src.set(frame * s.w, row * s.h, (frame + 1) * s.w, (row + 1) * s.h)
        dst.set(x - s.ax * k, y - s.ay * k, x + (s.w - s.ax) * k, y + (s.h - s.ay) * k)
        canvas.drawBitmap(s.bmp, src, dst, paint)
        canvas.restore()
    }
}

