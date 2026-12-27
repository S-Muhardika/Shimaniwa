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
private val NAMES = listOf("Sakura", "Shrine", "Torii", "Lentera", "Pinus", "Bambu", "Rumah", "Batu", "Jembatan", "Setapak", "Jalan", "Aspal", "Batu Besar")
private val SIZE = intArrayOf(2, 2, 1, 1, 1, 1, 2, 1, 2, 1, 1, 1, 2)
private val ANCHOR = arrayOf(36 to 72, 48 to 68, 20 to 36, 8 to 22, 20 to 54, 16 to 43, 40 to 57, 11 to 11, 40 to 34, 16 to 8, 16 to 8, 16 to 8, 32 to 34)
private const val BRIDGE = 8
private val ROADS = 9..11
private val CATS = listOf(intArrayOf(0, 4, 5, 7, 12), intArrayOf(1, 6, 2, 3), intArrayOf(8, 9, 10, 11))
private val CAT_NAMES = listOf("Alam", "Bangunan", "Jalan")
private fun spanU(type: Int, flip: Boolean) = if (type == BRIDGE) (if (flip) 1 else 2) else SIZE[type]
private fun spanV(type: Int, flip: Boolean) = if (type == BRIDGE) (if (flip) 2 else 1) else SIZE[type]
private val Placed.w get() = spanU(type, flip)
private val Placed.h get() = spanV(type, flip)

private fun tile(type: Int, wx: Double, wy: Double, flip: Boolean = false): Placed {
    var l = 2
    while (l > 0 && level(wx, wy + l * LIFT) < l) l--
    val gy = wy + l * LIFT
    return Placed(type, ((wx / 16 + gy / 8) / 2 - spanU(type, flip) / 2.0).roundToInt(),
        ((gy / 8 - wx / 16) / 2 - spanV(type, flip) / 2.0).roundToInt(), flip)
}

private fun spot(p: Placed): Spot {
    val x = isoX(p.u + p.w / 2.0, p.v + p.h / 2.0)
    val y = isoY(p.u + p.w / 2.0, p.v + p.h / 2.0)
    return Spot(p, x, y - level(x.toDouble(), y.toDouble()) * LIFT, if (p.type in ROADS) y - 100000 else if (p.type == BRIDGE) y - 40 else y)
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
        List(3) { pine(it) }, List(3) { bamboo(it) }, listOf(house()), listOf(rock()), listOf(bridge()), listOf(road(0)), listOf(road(1)), listOf(road(2)), listOf(boulder()))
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
    private var placed = load(store.getString("items6", null))
    private var spots = placed.map { spot(it) }.sortedBy { it.z }
    private val history = ArrayList<List<Placed>>()
    private val hits = ArrayList<Pair<RectF, () -> Unit>>()
    private var ghost: Placed? = null
    private var tool = 0
    private var screen = 0 // 0 splash, 1 loading, 2 main, 3 pengaturan
    private val cover = splashArt()
    private val heading = Paint().apply {
        color = -1; textAlign = Paint.Align.CENTER; isAntiAlias = true; isFakeBoldText = true
        setShadowLayer(4 * dp, 0f, 2 * dp, 0xAA2F2038.toInt())
    }
    private var confirmReset = false
    private var category = 0
    private val stroke2 = Paint().apply { color = -1; style = Paint.Style.STROKE; strokeWidth = 2.5f * dp; strokeCap = Paint.Cap.ROUND; isAntiAlias = true }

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
        fun add(p: Placed) {
            val free = out.none { p.u < it.u + it.w && it.u < p.u + p.w && p.v < it.v + it.h && it.v < p.v + p.h }
            if (free && fits(p.u, p.v, p.w, p.h, p.type == BRIDGE)) out.add(p)
        }
        fun many(type: Int, s: String) = s.split(" ").forEach {
            val (x, y) = it.split(",")
            val p = tile(type, x.toInt() * 4.5, y.toInt() * 4.5)
            add(p)
            if (type == 0 || type == 4 || type == 5) {
                add(Placed(type, p.u + 3, p.v))
                add(Placed(type, p.u, p.v + 3))
            }
        }
        add(Placed(BRIDGE, -4 + U0, -36 + V0))
        add(Placed(BRIDGE, -55 + U0, 31 + V0, true))
        add(Placed(BRIDGE, 37 + U0, 31 + V0, true))
        many(1, "905,330")
        many(12, "700,545 815,550 1325,425 1300,478 745,560")
        many(2, "786,110 482,452 963,495")
        many(0, "380,98 405,102 432,98 575,95 600,100 845,120 880,124 675,178 733,170 773,207 900,230 946,228 1048,222 1124,222 1180,258 1256,238 1315,220 1162,298 270,333 318,355 362,338 290,380 553,343 597,327 634,326 682,335 715,347 576,380 681,383 550,438 642,470 890,462 950,440 835,514 786,540 1270,478 382,494")
        many(4, "150,250 160,270 145,285 135,232 215,112 235,105 435,80 465,75 490,72 1290,110 1305,122 1260,105")
        many(5, "180,400 200,408 260,525 285,522 340,545 385,548 1050,455 1080,462 1105,458 1200,300 1295,345")
        many(6, "700,330 420,385")
        many(7, "300,95 930,130 560,330 1290,420 440,570 665,580")
        return out
    }

    private fun commit(next: List<Placed>) {
        placed = next
        spots = next.map { spot(it) }.sortedBy { it.z }
        store.edit().putString("items6", next.joinToString(";") { "${it.type},${it.u},${it.v},${if (it.flip) 1 else 0}" }).apply()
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

    private fun canPlace(p: Placed) = placed.none {
        p.u < it.u + it.w && it.u < p.u + p.w && p.v < it.v + it.h && it.v < p.v + p.h
    } && fits(p.u, p.v, p.w, p.h, p.type == BRIDGE)

    private fun worldX(sx: Float) = ((sx - width / 2f) / zoom + camX).toDouble()
    private fun worldY(sy: Float) = ((sy - height / 2f) / zoom + camY).toDouble()

    private var stroke: Placed? = null
    private var painted = false

    private fun save() {
        store.edit().putString("items6", placed.joinToString(";") { "${it.type},${it.u},${it.v},${if (it.flip) 1 else 0}" }).apply()
    }

    private fun lay(p: Placed) {
        val others = placed.filterNot { it.type in ROADS && it.u == p.u && it.v == p.v }
        if (others.any { p.u - it.u in 0 until it.w && p.v - it.v in 0 until it.h }) return
        if (!fits(p.u, p.v, 1, 1)) return
        if (!painted) {
            history.add(placed)
            painted = true
            play(putSound)
        }
        placed = others + p
        spots = (spots.filterNot { it.p.type in ROADS && it.p.u == p.u && it.p.v == p.v } + spot(p)).sortedBy { it.z }
    }

    private fun paintTo(type: Int, sx: Float, sy: Float) {
        val end = tile(type, worldX(sx), worldY(sy))
        val last = stroke ?: end.also { lay(it) }
        var u = last.u
        var v = last.v
        while (u != end.u || v != end.v) {
            val alongV = abs(end.v - v) > abs(end.u - u)
            if (alongV) v += (end.v - v).sign else u += (end.u - u).sign
            lay(Placed(type, u, v, alongV))
        }
        stroke = end
        ghost = end
    }

    private fun tapWorld(sx: Float, sy: Float) {
        val g = ghost
        if (g != null) ghost = tile(g.type, worldX(sx), worldY(sy), g.flip)
        else if (tool == 2) {
            val t = tile(2, worldX(sx), worldY(sy))
            placed.lastOrNull { t.u - it.u in 0 until it.w && t.v - it.v in 0 until it.h }?.let {
                change(placed - it)
                play(eraseSound)
            }
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (screen != 2) {
            if (e.actionMasked == MotionEvent.ACTION_UP) hits.lastOrNull { it.first.contains(e.x, e.y) }?.second?.invoke()
            invalidate()
            return true
        }
        scaler.onTouchEvent(e)
        val road = ghost?.type?.takeIf { it in ROADS }
        val fx = if (e.pointerCount > 1) (e.getX(0) + e.getX(1)) / 2 else e.x
        val fy = if (e.pointerCount > 1) (e.getY(0) + e.getY(1)) / 2 else e.y
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                multi = false
                dragging = false
                stroke = null
                painted = false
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
            MotionEvent.ACTION_POINTER_DOWN -> {
                multi = true
                lastX = fx
                lastY = fy
            }
            MotionEvent.ACTION_MOVE -> if (!onUi) {
                if (hypot(e.x - downX, e.y - downY) > ViewConfiguration.get(context).scaledTouchSlop) dragging = true
                val g = ghost
                if (!multi && dragging && road != null) {
                    if (stroke == null) paintTo(road, downX, downY)
                    paintTo(road, e.x, e.y)
                } else if (!multi && dragging && dragGhost && g != null) {
                    ghost = tile(g.type, worldX(e.x), worldY(e.y), g.flip)
                } else if ((multi && e.pointerCount > 1) || (!multi && dragging)) {
                    camX = (camX - (fx - lastX) / zoom).coerceIn(0f, WORLD_W.toFloat())
                    camY = (camY - (fy - lastY) / zoom).coerceIn(0f, WORLD_H.toFloat())
                }
                lastX = fx
                lastY = fy
            }
            MotionEvent.ACTION_UP -> {
                if (!multi && !dragging) {
                    val hit = hits.lastOrNull { it.first.contains(e.x, e.y) }
                    if (hit != null) hit.second()
                    else if (road != null) paintTo(road, e.x, e.y)
                    else tapWorld(e.x, e.y)
                }
                if (painted) save()
            }
            MotionEvent.ACTION_CANCEL -> if (painted) save()
        }
        invalidate()
        return true
    }

    override fun onDetachedFromWindow() {
        pool.shutdownNow()
        super.onDetachedFromWindow()
    }

    private fun request(missing: MutableList<Pair<Int, Int>>) {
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
    }

    fun back(): Boolean {
        if (screen == 3) screen = 2
        else if (screen == 2 && tool != 0) {
            tool = 0
            ghost = null
        } else return false
        confirmReset = false
        invalidate()
        return true
    }

    private fun drawIntro(canvas: Canvas) {
        hits.clear()
        val k = max(width / 320f, height / 180f)
        val x = (width - 320 * k) / 2
        val y = (height - 180 * k) / 2
        canvas.drawBitmap(cover, null, RectF(x, y, x + 320 * k, y + 180 * k), paint)
        heading.textSize = 46 * dp
        canvas.drawText("Shimaniwa", width / 2f, height * 0.22f, heading)
        if (screen == 0) {
            if (SystemClock.uptimeMillis() - start > 1800) screen = 1
        } else {
            val missing = ArrayList<Pair<Int, Int>>()
            var total = 0
            for (cy in 0..(WORLD_H - 1) / CHUNK) for (cx in 0..(WORLD_W - 1) / CHUNK) {
                total++
                if (chunks[(cy + 100) * 1000 + cx + 100] == null) missing.add(cx to cy)
            }
            val done = total - missing.size
            request(missing)
            val track = RectF(width * 0.25f, height - 34 * dp, width * 0.75f, height - 20 * dp)
            bar.color = 0xCC122F2A.toInt()
            canvas.drawRoundRect(track, 7 * dp, 7 * dp, bar)
            bar.color = PINK[3]
            canvas.drawRoundRect(RectF(track.left, track.top, track.left + track.width() * done / total, track.bottom), 7 * dp, 7 * dp, bar)
            canvas.drawText("${done * 100 / total}%", width / 2f, track.top - 6 * dp, ui)
            if (done == total) screen = 2
            else if (done >= 40) icon(canvas, 7, width * 0.75f + 34 * dp, track.centerY(), 0xEE2E7D46.toInt()) { screen = 2 }
        }
        postInvalidateOnAnimation()
    }

    private fun drawSettings(canvas: Canvas) {
        hits.clear()
        canvas.drawColor(0xFF122F2A.toInt())
        heading.textSize = 24 * dp
        canvas.drawText("Pengaturan", width / 2f, 44 * dp, heading)
        icon(canvas, 8, 34 * dp, 34 * dp, 0x33FFFFFF) { back() }
        fun row(i: Int, kind: Int, label: String, on: Boolean?, action: () -> Unit) {
            val top = (66 + i * 58) * dp
            val r = RectF(width / 2f - 180 * dp, top, width / 2f + 180 * dp, top + 50 * dp)
            bar.color = 0x22FFFFFF
            canvas.drawRoundRect(r, 12 * dp, 12 * dp, bar)
            icon(canvas, kind, r.left + 30 * dp, r.centerY(), 0x33FFFFFF) {}
            canvas.drawText(label, r.centerX(), r.centerY() + ui.textSize / 3, ui)
            if (on != null) {
                val x = r.right - 40 * dp
                bar.color = if (on) GRASS[3] else 0x55FFFFFF
                canvas.drawRoundRect(RectF(x - 24 * dp, r.centerY() - 12 * dp, x + 24 * dp, r.centerY() + 12 * dp), 12 * dp, 12 * dp, bar)
                bar.color = -1
                canvas.drawCircle(x + (if (on) 12 else -12) * dp, r.centerY(), 10 * dp, bar)
            }
            hits.add(r to action)
        }
        fun keep(key: String, value: Boolean) = store.edit().putBoolean(key, value).apply()
        row(0, 9, "Suara", sound) { sound = !sound; keep("sound", sound) }
        row(1, 10, "Animasi", anim) { anim = !anim; keep("anim", anim) }
        row(2, 11, "Grid", grid) { grid = !grid; keep("grid", grid) }
        row(3, 5, if (confirmReset) "Tap lagi untuk reset" else "Reset pulau", null) {
            if (confirmReset) change(load(null))
            confirmReset = !confirmReset
        }
        canvas.drawText("Shimaniwa 0.9.0", width / 2f, height - 12 * dp, ui)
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
        request(missing)

        val g = ghost
        if (g != null && grid) for (u in g.u - 3..g.u + g.w + 2) for (v in g.v - 3..g.v + g.h + 2) {
            if (!fits(u, v, 1, 1, g.type == BRIDGE)) continue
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
            val lift = isoY(g.u + g.w / 2.0, g.v + g.h / 2.0) - s.y
            fun px(u: Int, v: Int) = isoX(u.toDouble(), v.toDouble()).toFloat()
            fun py(u: Int, v: Int) = (isoY(u.toDouble(), v.toDouble()) - lift).toFloat()
            path.reset()
            path.moveTo(px(g.u, g.v), py(g.u, g.v))
            path.lineTo(px(g.u + g.w, g.v), py(g.u + g.w, g.v))
            path.lineTo(px(g.u + g.w, g.v + g.h), py(g.u + g.w, g.v + g.h))
            path.lineTo(px(g.u, g.v + g.h), py(g.u, g.v + g.h))
            path.close()
            bar.color = if (canPlace(g)) 0x9958D060.toInt() else 0x99E04040.toInt()
            canvas.drawPath(path, bar)
            sprite(art[g.type][0], s, faded)
        }
        if (anim) for (i in 0 until 40) {
            val x = ((i * 577 + t * 6) % (WORLD_W + 220)).toInt() - 220
            draw(shade, x, (i * 353) % WORLD_H)
        }
        canvas.restore()
    }

    private fun button(canvas: Canvas, r: RectF, color: Int, label: String, action: () -> Unit) {
        bar.color = color
        canvas.drawRoundRect(r, 10 * dp, 10 * dp, bar)
        canvas.drawText(label, r.centerX(), r.bottom - (r.height() - ui.textSize * 0.7f) / 2, ui)
        hits.add(r to action)
    }

    // 0 tambah, 1 hapus, 2 undo, 3 gear, 4 pasang, 5 putar, 6 batal
    private fun icon(canvas: Canvas, kind: Int, x: Float, y: Float, color: Int, action: () -> Unit) {
        val r = 22 * dp
        val k = r * 0.45f
        bar.color = color
        canvas.drawCircle(x, y, r, bar)
        fun line(a: Float, b: Float, c: Float, e: Float) = canvas.drawLine(x + a * k, y + b * k, x + c * k, y + e * k, stroke2)
        val oval = RectF(x - k, y - k, x + k, y + k)
        when (kind) {
            0 -> { line(-1f, 0f, 1f, 0f); line(0f, -1f, 0f, 1f) }
            1 -> {
                line(-1f, 0.3f, 0.1f, -0.9f); line(0.1f, -0.9f, 1f, -0.1f); line(1f, -0.1f, -0.1f, 1f)
                line(-0.1f, 1f, -1f, 0.3f); line(-0.45f, -0.3f, 0.45f, 0.5f); line(-0.1f, 1f, 1f, 1f)
            }
            2 -> { canvas.drawArc(oval, 180f, 250f, false, stroke2); line(-1f, 0f, -1.35f, -0.5f); line(-1f, 0f, -0.45f, -0.35f) }
            3 -> {
                canvas.drawCircle(x, y, k * 0.55f, stroke2)
                for (i in 0 until 8) {
                    val c = cos(i * PI / 4).toFloat()
                    val n = sin(i * PI / 4).toFloat()
                    line(c * 0.7f, n * 0.7f, c * 1.15f, n * 1.15f)
                }
            }
            4 -> { line(-0.9f, 0f, -0.25f, 0.7f); line(-0.25f, 0.7f, 1f, -0.6f) }
            5 -> { canvas.drawArc(oval, -30f, 290f, false, stroke2); line(0.87f, -0.5f, 0.95f, -1.1f); line(0.87f, -0.5f, 0.3f, -0.6f) }
            7 -> { line(-0.6f, -0.9f, 0.9f, 0f); line(0.9f, 0f, -0.6f, 0.9f); line(-0.6f, 0.9f, -0.6f, -0.9f) }
            8 -> { line(-1f, 0f, 1f, 0f); line(-1f, 0f, -0.3f, -0.7f); line(-1f, 0f, -0.3f, 0.7f) }
            9 -> {
                line(-1f, -0.35f, -0.45f, -0.35f); line(-0.45f, -0.35f, 0.2f, -0.9f); line(0.2f, -0.9f, 0.2f, 0.9f)
                line(0.2f, 0.9f, -0.45f, 0.35f); line(-0.45f, 0.35f, -1f, 0.35f); line(-1f, 0.35f, -1f, -0.35f)
                line(0.6f, -0.4f, 0.9f, 0f); line(0.9f, 0f, 0.6f, 0.4f)
            }
            10 -> {
                line(-1f, 1f, 0.9f, -0.9f); line(-0.6f, 0.6f, -0.7f, -0.3f); line(-0.7f, -0.3f, 0.9f, -0.9f)
                line(0.9f, -0.9f, 0.3f, 0.7f); line(0.3f, 0.7f, -0.6f, 0.6f)
            }
            11 -> {
                line(0f, -1f, 1.2f, 0f); line(1.2f, 0f, 0f, 1f); line(0f, 1f, -1.2f, 0f); line(-1.2f, 0f, 0f, -1f)
                line(-0.6f, -0.5f, 0.6f, 0.5f); line(0.6f, -0.5f, -0.6f, 0.5f)
            }
            else -> { line(-0.8f, -0.8f, 0.8f, 0.8f); line(0.8f, -0.8f, -0.8f, 0.8f) }
        }
        hits.add(RectF(x - r, y - r, x + r, y + r) to action)
    }

    private fun thumb(canvas: Canvas, type: Int, cx: Float, top: Float, maxW: Float, maxH: Float) {
        val b = art[type][0]
        val k = min(maxW / b.width, maxH / b.height)
        canvas.drawBitmap(b, null, RectF(cx - b.width * k / 2, top, cx + b.width * k / 2, top + b.height * k), paint)
    }

    private fun drawUi(canvas: Canvas) {
        hits.clear()
        val dark = 0xE6122F2A.toInt()
        val green = 0xEE2E7D46.toInt()
        val panel = if (tool == 1) height - 100 * dp else height.toFloat()
        if (tool == 1) {
            bar.color = dark
            canvas.drawRect(0f, panel, width.toFloat(), height.toFloat(), bar)
            hits.add(RectF(0f, panel, width.toFloat(), height.toFloat()) to {})
            CAT_NAMES.forEachIndexed { i, name ->
                val x = 8 * dp + i * 108 * dp
                button(canvas, RectF(x, panel + 4 * dp, x + 102 * dp, panel + 32 * dp), if (i == category) GRASS[2] else dark, name) { category = i }
            }
            CATS[category].forEachIndexed { i, type ->
                val x = 8 * dp + i * 86 * dp
                button(canvas, RectF(x, panel + 36 * dp, x + 80 * dp, height - 4 * dp), if (ghost?.type == type) GRASS[1] else 0x55000000, "") {
                    ghost = tile(type, camX.toDouble(), camY.toDouble())
                }
                thumb(canvas, type, x + 40 * dp, panel + 39 * dp, 72 * dp, 40 * dp)
                canvas.drawText(NAMES[type], x + 40 * dp, height - 8 * dp, ui)
            }
        }
        val low = panel - 30 * dp
        icon(canvas, 2, width - 88 * dp, low, dark) { history.removeLastOrNull()?.let { commit(it); play(eraseSound) } }
        icon(canvas, 1, width - 34 * dp, low, if (tool == 2) 0xEE8A3030.toInt() else dark) {
            tool = 2
            ghost = null
        }
        if (tool != 1) icon(canvas, 0, width - 142 * dp, low, green) {
            tool = 1
            ghost = null
        }
        icon(canvas, 3, width - 30 * dp, 30 * dp, dark) {
            screen = 3
            confirmReset = false
        }
        if (tool != 0) button(canvas, RectF(8 * dp, 8 * dp, 100 * dp, 46 * dp), green, "Selesai") {
            tool = 0
            ghost = null
        }
        val g = ghost
        if (g != null && g.type !in ROADS) {
            val mid = width / 2f
            icon(canvas, 4, mid - 56 * dp, 30 * dp, green) {
                if (canPlace(g)) {
                    change(placed + g)
                    ghost = null
                    play(putSound)
                } else play(denySound)
            }
            icon(canvas, 5, mid, 30 * dp, 0xEE2D6F8C.toInt()) { ghost = Placed(g.type, g.u, g.v, !g.flip) }
            icon(canvas, 6, mid + 56 * dp, 30 * dp, 0xEE8A3030.toInt()) { ghost = null }
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(WATER[0])
        when (screen) {
            0, 1 -> drawIntro(canvas)
            2 -> {
                drawWorld(canvas, (SystemClock.uptimeMillis() - start) / 1000.0)
                drawUi(canvas)
                if (anim) postInvalidateOnAnimation()
            }
            else -> drawSettings(canvas)
        }
    }
}
