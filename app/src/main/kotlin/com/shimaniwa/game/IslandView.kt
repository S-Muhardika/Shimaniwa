package com.shimaniwa.game

import android.content.Context
import android.graphics.*
import android.media.*
import android.os.SystemClock
import android.view.*
import java.util.concurrent.Executors
import kotlin.math.*

private class Placed(val type: Int, val u: Int, val v: Int)
private class Spot(val p: Placed, val x: Int, val y: Int, val z: Int)
private val SIZE = intArrayOf(2, 2, 1, 1)
private val ANCHOR = arrayOf(36 to 72, 48 to 68, 20 to 36, 8 to 22)
private val TOOLS = listOf("Geser", "Sakura", "Shrine", "Torii", "Lentera", "Hapus", "Undo")

private fun tile(type: Int, wx: Double, wy: Double): Placed {
    var l = 2
    while (l > 0 && level(wx, wy + l * LIFT) < l) l--
    val gy = wy + l * LIFT
    val half = SIZE[type] / 2.0
    return Placed(type, ((wx / 16 + gy / 8) / 2 - half).roundToInt(), ((gy / 8 - wx / 16) / 2 - half).roundToInt())
}

private fun spot(p: Placed): Spot {
    val half = SIZE[p.type] / 2.0
    val x = isoX(p.u + half, p.v + half)
    val y = isoY(p.u + half, p.v + half)
    return Spot(p, x, y - level(x.toDouble(), y.toDouble()) * LIFT, y)
}

private fun tone(from: Double, to: Double, ms: Int): AudioTrack {
    val n = 22050 * ms / 1000
    var phase = 0.0
    val data = ShortArray(n) {
        val k = it.toDouble() / n
        phase += 2 * PI * (from + (to - from) * k) / 22050
        (sin(phase) * (1 - k) * 12000).toInt().toShort()
    }
    return AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
        .setAudioFormat(AudioFormat.Builder().setSampleRate(22050)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setTransferMode(AudioTrack.MODE_STATIC)
        .setBufferSizeInBytes(n * 2).build()
        .also { it.write(data, 0, n) }
}

private fun play(t: AudioTrack) {
    t.stop()
    t.reloadStaticData()
    t.play()
}

private fun cloud(): Bitmap {
    val s = Px(220, 110)
    for (y in 0 until 110) for (x in 0 until 220) {
        val d = hypot((x - 110) / 110.0, (y - 55) / 55.0) + noise(x / 30.0, y / 20.0) * 0.5
        if (d < 0.95 + bayer(x, y) * 0.15) s.rect(x, y, 0x28203060)
    }
    return s.bmp()
}

class IslandView(context: Context) : View(context) {
    private val dp = resources.displayMetrics.density
    private val barH = 52 * dp
    private val paint = Paint().apply { isAntiAlias = false; isFilterBitmap = false }
    private val faded = Paint(paint).apply { alpha = 170 }
    private val petal = Paint().apply { color = PINK[3] }
    private val ui = Paint().apply { color = -1; textSize = 12 * dp; textAlign = Paint.Align.CENTER; isAntiAlias = true }
    private val bar = Paint()
    private val line = Paint().apply { color = 0x66FFFFFF }
    private val path = Path()
    private val art = listOf(List(3) { sakura(it) }, listOf(shrine()), listOf(torii()), listOf(lantern()))
    private val blades = List(3) { tuft(it) }
    private val shade = cloud()
    private val putSound = tone(300.0, 700.0, 140)
    private val eraseSound = tone(500.0, 160.0, 160)
    private val denySound = tone(150.0, 120.0, 120)

    private val chunks = LinkedHashMap<Int, Chunk>(64, 0.75f, true)
    private val pending = HashSet<Int>()
    private val pool = Executors.newFixedThreadPool((Runtime.getRuntime().availableProcessors() - 2).coerceIn(2, 4))

    private val store = context.getSharedPreferences("pulau", Context.MODE_PRIVATE)
    private var placed = load()
    private var spots = placed.map { spot(it) }.sortedBy { it.z }
    private val history = ArrayList<List<Placed>>()
    private var ghost: Placed? = null
    private var tool = 0

    private var camX = (WORLD_W / 2).toFloat()
    private var camY = (WORLD_H / 2).toFloat()
    private var minZoom = 2
    private var zoom = 3
    private var pinch = 3f
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false
    private var multi = false
    private var dragGhost = false
    private val start = SystemClock.uptimeMillis()
    private val scaler = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            pinch = (pinch * detector.scaleFactor).coerceIn(minZoom.toFloat(), minZoom + 4f)
            zoom = pinch.roundToInt()
            return true
        }
    }).apply { isQuickScaleEnabled = false }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        minZoom = max(2, ceil(w / 1200f).toInt())
        zoom = minZoom + 1
        pinch = zoom.toFloat()
    }

    private fun load(): List<Placed> {
        val saved = store.getString("items3", null)
        if (saved != null) return saved.split(";").mapNotNull {
            val n = it.split(",").mapNotNull { part -> part.toIntOrNull() }
            if (n.size == 3 && n[0] in 0..3) Placed(n[0], n[1], n[2]) else null
        }
        val trees = "380,98 405,102 432,98 575,95 600,100 845,120 880,124 888,102 675,178 733,170 765,182 773,207 900,230 946,228 1048,222 1124,222 1180,258 1207,242 1256,238 1315,220 1162,298 1245,320 270,333 318,355 362,338 378,358 290,380 322,378 553,343 597,327 634,326 682,335 715,347 576,380 645,393 681,383 550,438 600,440 642,470 890,462 950,440 983,462 835,514 872,520 786,560 1313,428 1270,478 382,494"
        fun list(type: Int, s: String) = s.split(" ").map {
            val (x, y) = it.split(",")
            tile(type, x.toInt() * S, y.toInt() * S)
        }
        return list(0, trees) + list(2, "786,110 482,452 963,495") + list(1, "905,330")
    }

    private fun commit(next: List<Placed>) {
        placed = next
        spots = next.map { spot(it) }.sortedBy { it.z }
        store.edit().putString("items3", next.joinToString(";") { "${it.type},${it.u},${it.v}" }).apply()
    }

    private fun change(next: List<Placed>) {
        history.add(placed)
        commit(next)
    }

    private fun canPlace(p: Placed): Boolean {
        val n = SIZE[p.type]
        return placed.none {
            p.u < it.u + SIZE[it.type] && it.u < p.u + n && p.v < it.v + SIZE[it.type] && it.v < p.v + n
        } && fits(p.u, p.v, n)
    }

    private fun worldX(sx: Float) = ((sx - width / 2f) / zoom + camX).toDouble()
    private fun worldY(sy: Float) = ((sy - height / 2f) / zoom + camY).toDouble()
    private fun ghostAt(sx: Float, sy: Float) = tile(tool - 1, worldX(sx), worldY(sy))

    private fun tap(sx: Float, sy: Float) {
        if (sy > height - barH) {
            val i = (sx / (width / TOOLS.size.toFloat())).toInt().coerceIn(0, TOOLS.lastIndex)
            if (i == 6) history.removeLastOrNull()?.let { commit(it); play(eraseSound) } else tool = i
            ghost = if (tool in 1..4) ghostAt(width / 2f, height / 2f) else null
            return
        }
        val g = ghost
        if (g != null && sy < 48 * dp && abs(sx - width / 2f) < 130 * dp) {
            if (sx > width / 2f) {
                ghost = null
                tool = 0
            } else if (canPlace(g)) {
                change(placed + g)
                ghost = null
                play(putSound)
            } else play(denySound)
        } else if (tool in 1..4) {
            ghost = ghostAt(sx, sy)
        } else if (tool == 5) {
            val t = tile(2, worldX(sx), worldY(sy))
            placed.lastOrNull { t.u - it.u in 0 until SIZE[it.type] && t.v - it.v in 0 until SIZE[it.type] }?.let {
                change(placed - it)
                play(eraseSound)
            }
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        scaler.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                multi = false
                dragging = false
                downX = e.x
                downY = e.y
                lastX = e.x
                lastY = e.y
                dragGhost = ghost?.let {
                    val s = spot(it)
                    abs(worldX(e.x) - s.x) < 40 && worldY(e.y) - s.y > -70 && worldY(e.y) - s.y < 24
                } ?: false
            }
            MotionEvent.ACTION_POINTER_DOWN -> multi = true
            MotionEvent.ACTION_MOVE -> if (!multi) {
                if (hypot(e.x - downX, e.y - downY) > ViewConfiguration.get(context).scaledTouchSlop) dragging = true
                if (dragging && downY < height - barH) {
                    if (dragGhost) ghost = ghostAt(e.x, e.y)
                    else {
                        camX = (camX - (e.x - lastX) / zoom).coerceIn(0f, WORLD_W.toFloat())
                        camY = (camY - (e.y - lastY) / zoom).coerceIn(0f, WORLD_H.toFloat())
                    }
                }
                lastX = e.x
                lastY = e.y
            }
            MotionEvent.ACTION_UP -> if (!multi && !dragging) tap(e.x, e.y)
        }
        return true
    }

    private fun chunk(cx: Int, cy: Int): Chunk? {
        val key = (cy + 100) * 1000 + cx + 100
        chunks[key]?.let { return it }
        if (pending.add(key)) pool.execute {
            val made = makeChunk(cx, cy)
            post {
                chunks[key] = made
                pending.remove(key)
                if (chunks.size > 40) chunks.remove(chunks.keys.first())
            }
        }
        return null
    }

    override fun onDetachedFromWindow() {
        pool.shutdownNow()
        super.onDetachedFromWindow()
    }

    private fun wind(t: Double, x: Int, y: Int): Int {
        val w = sin(t * 2 - (x + y) * 0.03)
        return if (w > 0.6) 2 else if (w > -0.2) 1 else 0
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(WATER[0])
        val t = (SystemClock.uptimeMillis() - start) / 1000.0
        val left = (camX * zoom - width / 2f).roundToInt()
        val top = (camY * zoom - height / 2f).roundToInt()
        val right = (left + width) / zoom
        val bottom = (top + height) / zoom
        fun draw(b: Bitmap, x: Int, y: Int, p: Paint = paint) = canvas.drawBitmap(b, x.toFloat(), y.toFloat(), p)
        canvas.save()
        canvas.translate(-left.toFloat(), -top.toFloat())
        canvas.scale(zoom.toFloat(), zoom.toFloat())
        for (cy in Math.floorDiv(top / zoom, CHUNK)..Math.floorDiv(bottom, CHUNK))
            for (cx in Math.floorDiv(left / zoom, CHUNK)..Math.floorDiv(right, CHUNK)) {
                val c = chunk(cx, cy) ?: continue
                draw(c.base, cx * CHUNK, cy * CHUNK)
                if (c.foam.isNotEmpty()) draw(c.foam[(t * 2).toInt() % 2], cx * CHUNK, cy * CHUNK)
                for ((x, y) in c.tufts) draw(blades[wind(t, x, y)], x - 3, y - 5)
            }
        val g = ghost
        if (g != null) for (u in g.u - 3..g.u + SIZE[g.type] + 2) for (v in g.v - 3..g.v + SIZE[g.type] + 2) {
            if (!fits(u, v, 1)) continue
            val x = isoX(u + 0.0, v + 0.0).toFloat()
            val mid = isoY(u + 0.5, v + 0.5)
            val y = (mid - 8 - level(isoX(u + 0.5, v + 0.5).toDouble(), mid.toDouble()) * LIFT).toFloat()
            canvas.drawLine(x, y, x + 16, y + 8, line)
            canvas.drawLine(x + 16, y + 8, x, y + 16, line)
            canvas.drawLine(x, y + 16, x - 16, y + 8, line)
            canvas.drawLine(x - 16, y + 8, x, y, line)
        }
        for (s in spots) {
            val (ax, ay) = ANCHOR[s.p.type]
            if (s.x < left / zoom - 60 || s.x > right + 60 || s.y < top / zoom - 20 || s.y > bottom + 90) continue
            val frames = art[s.p.type]
            draw(frames[wind(t, s.x, s.y) % frames.size], s.x - ax, s.y - ay)
            if (s.p.type == 0) for (i in 0 until 4) {
                val age = (t * 30 + i * 30) % 120
                val x = (s.x - 20 + age * 0.7 + sin(age / 8 + i) * 6).roundToInt().toFloat()
                val y = (s.y - 45 + age * 0.4 + i * 4).roundToInt().toFloat()
                canvas.drawRect(x, y, x + 2, y + 1, petal)
            }
        }
        if (g != null) {
            val s = spot(g)
            val r = 16f * SIZE[g.type]
            path.reset()
            path.moveTo(s.x.toFloat(), s.y - r / 2)
            path.lineTo(s.x + r, s.y.toFloat())
            path.lineTo(s.x.toFloat(), s.y + r / 2)
            path.lineTo(s.x - r, s.y.toFloat())
            path.close()
            bar.color = if (canPlace(g)) 0x9958D060.toInt() else 0x99E04040.toInt()
            canvas.drawPath(path, bar)
            val (ax, ay) = ANCHOR[g.type]
            draw(art[g.type][0], s.x - ax, s.y - ay, faded)
        }
        for (i in 0 until 14) {
            val x = ((i * 577 + t * 6) % (WORLD_W + 220)).toInt() - 220
            draw(shade, x, (i * 353) % WORLD_H)
        }
        canvas.restore()
        fun button(cx: Float, y: Float, w: Float, h: Float, color: Int, label: String) {
            bar.color = color
            canvas.drawRect(cx - w / 2, y, cx + w / 2, y + h, bar)
            canvas.drawText(label, cx, y + h / 2 + ui.textSize / 3, ui)
        }
        if (g != null) {
            button(width / 2f - 65 * dp, 8 * dp, 120 * dp, 40 * dp, 0xEE2E7D46.toInt(), "Pasang")
            button(width / 2f + 65 * dp, 8 * dp, 120 * dp, 40 * dp, 0xEE8A3030.toInt(), "Batal")
        }
        val cell = width / TOOLS.size.toFloat()
        TOOLS.forEachIndexed { i, label ->
            button((i + 0.5f) * cell, height - barH, cell, barH, if (i == tool) GRASS[2] else 0xE6122F2A.toInt(), label)
        }
        postInvalidateOnAnimation()
    }
}
