package com.shimaniwa.game

import android.content.Context
import android.graphics.*
import android.media.*
import android.os.SystemClock
import android.view.*
import java.util.concurrent.Executors
import kotlin.math.*

private class Placed(val type: Int, val u: Int, val v: Int, val flip: Boolean = false)
private class Spot(val p: Placed, val x: Int, val y: Int, val z: Int)
private val NAMES = listOf("Sakura", "Shrine", "Torii", "Lentera", "Pinus", "Bambu", "Rumah", "Batu", "Jembatan", "Setapak", "Jalan", "Aspal")
private val SIZE = intArrayOf(2, 2, 1, 1, 1, 1, 2, 1, 2, 1, 1, 1)
private val ANCHOR = arrayOf(36 to 72, 48 to 68, 20 to 36, 8 to 22, 20 to 54, 16 to 43, 40 to 57, 11 to 11, 32 to 25, 16 to 8, 16 to 8, 16 to 8)
private const val BRIDGE = 8

private fun tile(type: Int, wx: Double, wy: Double, flip: Boolean = false): Placed {
    var l = 2
    while (l > 0 && level(wx, wy + l * LIFT) < l) l--
    val gy = wy + l * LIFT
    val half = SIZE[type] / 2.0
    return Placed(type, ((wx / 16 + gy / 8) / 2 - half).roundToInt(), ((gy / 8 - wx / 16) / 2 - half).roundToInt(), flip)
}

private fun spot(p: Placed): Spot {
    val half = SIZE[p.type] / 2.0
    val x = isoX(p.u + half, p.v + half)
    val y = isoY(p.u + half, p.v + half)
    return Spot(p, x, y - level(x.toDouble(), y.toDouble()) * LIFT, if (p.type > BRIDGE) y - 100000 else if (p.type == BRIDGE) y - 40 else y)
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
    private val paint = Paint().apply { isAntiAlias = false; isFilterBitmap = false }
    private val faded = Paint(paint).apply { alpha = 170 }
    private val petal = Paint().apply { color = PINK[3] }
    private val surf = Paint().apply { color = WATER[4]; strokeWidth = 1f; strokeCap = Paint.Cap.SQUARE }
    private val ui = Paint().apply { color = -1; textSize = 12 * dp; textAlign = Paint.Align.CENTER; isAntiAlias = true }
    private val bar = Paint()
    private val line = Paint().apply { color = 0x66FFFFFF }
    private val path = Path()
    private val art = listOf(List(3) { sakura(it) }, listOf(shrine()), listOf(torii()), listOf(lantern()),
        List(3) { pine(it) }, List(3) { bamboo(it) }, listOf(house()), listOf(rock()), listOf(bridge()), listOf(road(0)), listOf(road(1)), listOf(road(2)))
    private val blades = List(3) { tuft(it) }
    private val shade = cloud()
    private val putSound = tone(300.0, 700.0, 140)
    private val eraseSound = tone(500.0, 160.0, 160)
    private val denySound = tone(150.0, 120.0, 120)

    private val chunks = LinkedHashMap<Int, Chunk>(128, 0.75f, true)
    private val pending = HashSet<Int>()
    private val threads = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(2, 6)
    private val pool = Executors.newFixedThreadPool(threads)
    private var preview: Bitmap? = null

    private val store = context.getSharedPreferences("pulau", Context.MODE_PRIVATE)
    private var sound = store.getBoolean("sound", true)
    private var anim = store.getBoolean("anim", true)
    private var grid = store.getBoolean("grid", true)
    private var placed = load(store.getString("items4", null))
    private var spots = placed.map { spot(it) }.sortedBy { it.z }
    private val history = ArrayList<List<Placed>>()
    private val hits = ArrayList<Pair<RectF, () -> Unit>>()
    private var ghost: Placed? = null
    private var tool = 0
    private var settings = false
    private var confirmReset = false

    private var camX = (WORLD_W / 2).toFloat()
    private var camY = (WORLD_H / 2).toFloat()
    private var zoom = 2f
    private var pinch = 2f
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false
    private var multi = false
    private var onUi = false
    private var dragGhost = false
    private val start = SystemClock.uptimeMillis()
    private val scaler = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            pinch = (pinch * detector.scaleFactor).coerceIn(1f, 3f)
            zoom = (pinch * 2).roundToInt() / 2f
            return true
        }
    }).apply { isQuickScaleEnabled = false }

    init {
        pool.execute {
            val made = overview()
            post { preview = made; invalidate() }
        }
    }

    private fun load(saved: String?): List<Placed> {
        if (saved != null) return saved.split(";").mapNotNull {
            val n = it.split(",").mapNotNull { part -> part.toIntOrNull() }
            if (n.size == 4 && n[0] in NAMES.indices) Placed(n[0], n[1], n[2], n[3] == 1) else null
        }
        val out = ArrayList<Placed>()
        fun add(type: Int, a: Int, b: Int, flip: Boolean = false) = out.add(Placed(type, a + U0, b + V0, flip))
        fun many(type: Int, s: String) = s.split(" ").forEach {
            val (a, b) = it.split(",")
            add(type, a.toInt(), b.toInt())
        }
        many(0, "-11,-7 -11,0 -11,7 8,-7 8,-3 -6,12 2,12 30,-12 34,-12 -36,10 -32,10")
        many(1, "15,15")
        many(2, "26,10 -4,-28")
        many(4, "-50,30 -50,34 -48,44 -34,-30 -30,-33 48,-30 48,-36")
        many(5, "30,8 32,8 34,8 -20,30")
        many(6, "-18,-6 -14,10")
        many(7, "20,-8 -40,20")
        add(BRIDGE, -2, -17)
        add(BRIDGE, -29, 2, true)
        add(BRIDGE, 23, 2, true)
        for (a in -10..14) if (a < -2 || a >= 0) add(10, a, -16)
        return out
    }

    private fun commit(next: List<Placed>) {
        placed = next
        spots = next.map { spot(it) }.sortedBy { it.z }
        store.edit().putString("items4", next.joinToString(";") { "${it.type},${it.u},${it.v},${if (it.flip) 1 else 0}" }).apply()
    }

    private fun change(next: List<Placed>) {
        history.add(placed)
        commit(next)
    }

    private fun play(t: AudioTrack) {
        if (!sound) return
        t.stop()
        t.reloadStaticData()
        t.play()
    }

    private fun canPlace(p: Placed): Boolean {
        val n = SIZE[p.type]
        return placed.none {
            p.u < it.u + SIZE[it.type] && it.u < p.u + n && p.v < it.v + SIZE[it.type] && it.v < p.v + n
        } && fits(p.u, p.v, n, p.type == BRIDGE)
    }

    private fun worldX(sx: Float) = ((sx - width / 2f) / zoom + camX).toDouble()
    private fun worldY(sy: Float) = ((sy - height / 2f) / zoom + camY).toDouble()

    private fun tapWorld(sx: Float, sy: Float) {
        val g = ghost
        if (settings) settings = false
        else if (g != null) ghost = tile(g.type, worldX(sx), worldY(sy), g.flip)
        else if (tool == 2) {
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
                onUi = hits.any { it.first.contains(e.x, e.y) }
                dragGhost = ghost?.let {
                    val s = spot(it)
                    abs(worldX(e.x) - s.x) < 40 && worldY(e.y) - s.y > -70 && worldY(e.y) - s.y < 24
                } ?: false
            }
            MotionEvent.ACTION_POINTER_DOWN -> multi = true
            MotionEvent.ACTION_MOVE -> if (!multi && !onUi) {
                if (hypot(e.x - downX, e.y - downY) > ViewConfiguration.get(context).scaledTouchSlop) dragging = true
                if (dragging) {
                    val g = ghost
                    if (dragGhost && g != null) ghost = tile(g.type, worldX(e.x), worldY(e.y), g.flip)
                    else {
                        camX = (camX - (e.x - lastX) / zoom).coerceIn(0f, WORLD_W.toFloat())
                        camY = (camY - (e.y - lastY) / zoom).coerceIn(0f, WORLD_H.toFloat())
                    }
                }
                lastX = e.x
                lastY = e.y
            }
            MotionEvent.ACTION_UP -> if (!multi && !dragging) {
                val hit = hits.lastOrNull { it.first.contains(e.x, e.y) }
                if (hit != null) hit.second() else tapWorld(e.x, e.y)
            }
        }
        invalidate()
        return true
    }

    override fun onDetachedFromWindow() {
        pool.shutdownNow()
        super.onDetachedFromWindow()
    }

    private fun drawWorld(canvas: Canvas, t: Double) {
        val left = (camX * zoom - width / 2f).roundToInt()
        val top = (camY * zoom - height / 2f).roundToInt()
        val x0 = floor(left / zoom).toInt()
        val y0 = floor(top / zoom).toInt()
        val x1 = x0 + (width / zoom).toInt() + 1
        val y1 = y0 + (height / zoom).toInt() + 1
        fun draw(b: Bitmap, x: Int, y: Int, p: Paint = paint) = canvas.drawBitmap(b, x.toFloat(), y.toFloat(), p)
        fun wind(x: Int, y: Int): Int {
            val w = sin(t * 2 - (x + y) * 0.03)
            return if (!anim) 1 else if (w > 0.6) 2 else if (w > -0.2) 1 else 0
        }
        canvas.save()
        canvas.translate(-left.toFloat(), -top.toFloat())
        canvas.scale(zoom, zoom)
        preview?.let { canvas.drawBitmap(it, null, Rect(0, 0, WORLD_W, WORLD_H), paint) }

        val missing = ArrayList<Pair<Int, Int>>()
        for (cy in min(Math.floorDiv(y0, CHUNK), 0)..max(Math.floorDiv(y1, CHUNK), (WORLD_H - 1) / CHUNK))
            for (cx in min(Math.floorDiv(x0, CHUNK), 0)..max(Math.floorDiv(x1, CHUNK), (WORLD_W - 1) / CHUNK)) {
                val c = chunks[(cy + 100) * 1000 + cx + 100]
                if (c == null) {
                    missing.add(cx to cy)
                    continue
                }
                val ox = cx * CHUNK
                val oy = cy * CHUNK
                if (ox > x1 || oy > y1 || ox + CHUNK < x0 || oy + CHUNK < y0) continue
                draw(c.base, ox, oy)
                if (c.foam.isNotEmpty()) {
                    canvas.save()
                    canvas.translate(ox.toFloat(), oy.toFloat())
                    canvas.drawPoints(c.foam[if (anim) (t * 2).toInt() % 2 else 0], surf)
                    canvas.restore()
                }
                if (zoom >= 1.5f) for ((x, y) in c.tufts) draw(blades[wind(x, y)], x - 3, y - 5)
            }
        missing.sortBy { hypot((it.first + 0.5) * CHUNK - camX, (it.second + 0.5) * CHUNK - camY) }
        for ((cx, cy) in missing) {
            if (pending.size >= threads) break
            val key = (cy + 100) * 1000 + cx + 100
            if (pending.add(key)) pool.execute {
                val made = makeChunk(cx, cy)
                post {
                    chunks[key] = made
                    pending.remove(key)
                    invalidate()
                }
            }
        }

        val g = ghost
        if (g != null && grid) for (u in g.u - 3..g.u + SIZE[g.type] + 2) for (v in g.v - 3..g.v + SIZE[g.type] + 2) {
            if (!fits(u, v, 1, g.type == BRIDGE)) continue
            val x = isoX(u + 0.0, v + 0.0).toFloat()
            val mid = isoY(u + 0.5, v + 0.5)
            val y = (mid - 8 - level(isoX(u + 0.5, v + 0.5).toDouble(), mid.toDouble()) * LIFT).toFloat()
            canvas.drawLine(x, y, x + 16, y + 8, line)
            canvas.drawLine(x + 16, y + 8, x, y + 16, line)
            canvas.drawLine(x, y + 16, x - 16, y + 8, line)
            canvas.drawLine(x - 16, y + 8, x, y, line)
        }
        fun sprite(b: Bitmap, s: Spot, p: Paint = paint) {
            val (ax, ay) = ANCHOR[s.p.type]
            canvas.save()
            if (s.p.flip) canvas.scale(-1f, 1f, s.x.toFloat(), s.y.toFloat())
            draw(b, s.x - ax, s.y - ay, p)
            canvas.restore()
        }
        for (s in spots) {
            if (s.x < x0 - 60 || s.x > x1 + 60 || s.y < y0 - 20 || s.y > y1 + 90) continue
            val frames = art[s.p.type]
            sprite(frames[wind(s.x, s.y) % frames.size], s)
            if (anim && s.p.type == 0) for (i in 0 until 4) {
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
            sprite(art[g.type][0], s, faded)
        }
        if (anim) for (i in 0 until 14) {
            val x = ((i * 577 + t * 6) % (WORLD_W + 220)).toInt() - 220
            draw(shade, x, (i * 353) % WORLD_H)
        }
        canvas.restore()
    }

    private fun button(canvas: Canvas, r: RectF, color: Int, label: String, action: () -> Unit) {
        bar.color = color
        canvas.drawRect(r, bar)
        canvas.drawText(label, r.centerX(), r.bottom - (r.height() - ui.textSize * 0.7f) / 2, ui)
        hits.add(r to action)
    }

    private fun drawUi(canvas: Canvas) {
        hits.clear()
        val dark = 0xE6122F2A.toInt()
        val barTop = height - 48 * dp
        val cell = width / 5f
        listOf("Geser", "Objek", "Hapus", "Undo", "Atur").forEachIndexed { i, label ->
            val on = if (i == 4) settings else i == tool
            button(canvas, RectF(i * cell, barTop, (i + 1) * cell, height.toFloat()), if (on) GRASS[2] else dark, label) {
                confirmReset = false
                if (i == 3) history.removeLastOrNull()?.let { commit(it); play(eraseSound) }
                else if (i == 4) settings = !settings
                else {
                    tool = i
                    ghost = null
                    settings = false
                }
                Unit
            }
        }
        if (tool == 1) {
            val w = width / NAMES.size.toFloat()
            val top = barTop - 62 * dp
            NAMES.forEachIndexed { i, name ->
                val r = RectF(i * w, top, (i + 1) * w, barTop)
                button(canvas, r, if (ghost?.type == i) GRASS[1] else 0xCC122F2A.toInt(), "") {
                    ghost = tile(i, camX.toDouble(), camY.toDouble())
                }
                val b = art[i][0]
                val k = min((w - 8 * dp) / b.width, 42 * dp / b.height)
                val x = r.centerX() - b.width * k / 2
                canvas.drawBitmap(b, null, RectF(x, top + 2 * dp, x + b.width * k, top + 2 * dp + b.height * k), paint)
                canvas.drawText(name, r.centerX(), barTop - 5 * dp, ui)
            }
        }
        val g = ghost
        if (g != null) {
            val mid = width / 2f
            button(canvas, RectF(mid - 170 * dp, 8 * dp, mid - 60 * dp, 48 * dp), 0xEE2E7D46.toInt(), "Pasang") {
                if (canPlace(g)) {
                    change(placed + g)
                    ghost = if (g.type > BRIDGE) Placed(g.type, g.u + if (g.flip) 0 else 1, g.v + if (g.flip) 1 else 0, g.flip) else null
                    play(putSound)
                } else play(denySound)
            }
            button(canvas, RectF(mid - 55 * dp, 8 * dp, mid + 55 * dp, 48 * dp), 0xEE2D6F8C.toInt(), "Putar") {
                ghost = Placed(g.type, g.u, g.v, !g.flip)
            }
            button(canvas, RectF(mid + 60 * dp, 8 * dp, mid + 170 * dp, 48 * dp), 0xEE8A3030.toInt(), "Batal") { ghost = null }
        }
        if (settings) {
            fun row(i: Int, label: String, action: () -> Unit) = button(
                canvas, RectF(width - 210 * dp, (8 + i * 46) * dp, width - 8 * dp, (50 + i * 46) * dp), dark, label, action
            )
            fun flip(key: String, value: Boolean) = store.edit().putBoolean(key, value).apply()
            fun state(on: Boolean) = if (on) "Nyala" else "Mati"
            row(0, "Suara: ${state(sound)}") { sound = !sound; flip("sound", sound) }
            row(1, "Animasi: ${state(anim)}") { anim = !anim; flip("anim", anim) }
            row(2, "Grid: ${state(grid)}") { grid = !grid; flip("grid", grid) }
            row(3, if (confirmReset) "Tap lagi untuk reset" else "Reset pulau") {
                if (confirmReset) change(load(null))
                confirmReset = !confirmReset
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(WATER[0])
        drawWorld(canvas, (SystemClock.uptimeMillis() - start) / 1000.0)
        drawUi(canvas)
        if (anim) postInvalidateOnAnimation()
    }
}
