package com.shimaniwa.game

import android.content.Context
import android.graphics.*
import android.media.*
import android.os.SystemClock
import android.view.*
import java.util.concurrent.Executors
import kotlin.math.*

private class Placed(val type: Int, val u: Int, val v: Int, val dir: Int = 0)
private class Spot(val p: Placed, val x: Int, val y: Int, val z: Int)
private val NAMES = listOf("Sakura", "Shrine", "Torii", "Lentera", "Pinus", "Bambu", "Rumah", "Batu", "Jembatan", "Setapak", "Jalan", "Aspal", "Batu Besar", "Bangku", "Sumur", "Kios", "Bunga", "Maple", "Ladang", "Pagoda", "Aula Kuil", "Lumbung", "Kincir", "Orangan", "Kandang Ayam", "Kandang Sapi", "Penggilingan", "Toko Roti", "Pabrik Susu", "Onsen", "Kantor Pos", "Jeruk", "Kesemek", "Dedalu", "Cemara", "Pasar", "Penginapan", "Kompleks Kuil", "Istana")
private val SIZE = intArrayOf(2, 2, 1, 1, 1, 1, 2, 1, 2, 1, 1, 1, 2, 1, 1, 2, 1, 2, 1, 3, 3, 2, 2, 1, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 1, 7, 6, 9, 8)
private const val LADANG = 18
private fun flat(type: Int) = type in ROADS || type == LADANG
// harga dan level buka, urut sesuai NAMES
private val COST = intArrayOf(20, 300, 80, 30, 20, 20, 150, 10, 60, 3, 4, 6, 25, 35, 60, 180, 10, 25, 15, 900, 700, 250, 300, 40, 120, 400, 200, 500, 800, 600, 350, 80, 90, 70, 50, 1500, 2500, 4000, 8000)
private val UNLOCK = intArrayOf(1, 4, 3, 2, 1, 1, 1, 1, 2, 1, 2, 4, 1, 2, 2, 2, 1, 3, 1, 5, 4, 2, 3, 1, 1, 3, 2, 3, 4, 3, 2, 2, 3, 2, 1, 3, 5, 6, 8)
private val FILES = listOf("sakura", "kuil", "torii", "lentera", "pinus", "bambu", "rumah", "batu", "jembatan", "setapak",
    "jalan_tanah", "jalan_aspal", "batu_besar", "bangku", "sumur", "kios", "bunga", "maple", "ladang", "pagoda", "aula", "lumbung", "kincir", "orangan", "kandang_ayam", "kandang_sapi", "penggilingan", "toko_roti", "pabrik_susu", "onsen", "kantor_pos", "jeruk", "kesemek", "dedalu", "cemara", "pasar", "penginapan", "kompleks_kuil", "istana")
private const val BRIDGE = 8
private val ROADS = 9..11
private val CATS = listOf(intArrayOf(18, 23), intArrayOf(0, 17, 31, 32, 33, 4, 34, 5, 16, 7, 12), intArrayOf(1, 6, 15, 2, 29, 30, 3, 14, 13), intArrayOf(8, 9, 10, 11), intArrayOf(19, 20, 21, 22, 35, 36, 37, 38), intArrayOf(24, 25, 26, 27, 28))
private val CAT_NAMES = listOf("Tani", "Alam", "Bangunan", "Jalan", "Besar", "Usaha")
private fun spanU(type: Int, dir: Int) = if (type == BRIDGE) (if (dir % 2 == 1) 1 else 2) else SIZE[type]
private fun spanV(type: Int, dir: Int) = if (type == BRIDGE) (if (dir % 2 == 1) 2 else 1) else SIZE[type]
private val Placed.w get() = spanU(type, dir)
private val Placed.h get() = spanV(type, dir)

private fun tile(type: Int, wx: Double, wy: Double, dir: Int = 0): Placed {
    var l = 2
    while (l > 0 && level(wx, wy + l * LIFT) < l) l--
    val gy = wy + l * LIFT
    return Placed(type, ((wx / 16 + gy / 8) / 2 - spanU(type, dir) / 2.0).roundToInt(),
        ((gy / 8 - wx / 16) / 2 - spanV(type, dir) / 2.0).roundToInt(), dir)
}

private fun spot(p: Placed): Spot {
    val x = isoX(p.u + p.w / 2.0, p.v + p.h / 2.0)
    val y = isoY(p.u + p.w / 2.0, p.v + p.h / 2.0)
    return Spot(p, x, y - level(x.toDouble(), y.toDouble()) * LIFT, if (flat(p.type)) y - 100000 else if (p.type == BRIDGE) y - 40 else y)
}

private fun cloud(): Bitmap {
    val s = Px(220, 110)
    for (y in 0 until 110) for (x in 0 until 220) {
        val d = hypot((x - 110) / 110.0, (y - 55) / 55.0) + noise(x / 30.0, y / 20.0) * 0.5
        val alpha = ((1.1 - d) * 60).coerceIn(0.0, 34.0).toInt()
        if (alpha > 0) s.rect(x, y, (alpha shl 24) or 0x203060)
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
    private val gambar = Gambar(context)
    private val sounds = SoundPool.Builder().setMaxStreams(8)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).build()
    private val ids = HashMap<Int, Int>()
    private val desa = Desa()
    // dermaga: lurus dari desa awal ke pantai
    private val village by lazy { tile(9, 600 * 4.5, 440 * 4.5) }
    private val dockU by lazy { village.u + 5 }
    private val shoreV by lazy { generateSequence(village.v + 1) { it + 1 }.take(60).takeWhile { onLand(dockU, it) }.lastOrNull() ?: village.v }

    private var stale = true
    private var harbor = false
    private var seed = -1
    private var pickSeed: Petak? = null
    private var market = false
    private var farming = false
    private var harvesting = false
    private var farmX = 0f
    private var farmY = 0f
    private var vx = 0f
    private var vy = 0f
    private var tracker: VelocityTracker? = null
    private var moving: Placed? = null
    private var message = ""
    private var messageUntil = 0.0
    private val floats = ArrayList<Triple<String, Petak, Double>>()
    private val hold = Runnable { pickUp() }
    private var help = false
    private val effects = ArrayList<Triple<String, Spot, Double>>()
    private var lastFrame = 0.0
    private var nextBird = 6.0
    private val shade = cloud()
    private val chunks = LinkedHashMap<Int, Chunk>(128, 0.75f, true)
    private val pending = HashSet<Int>()
    private val threads = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 2)
    private val pool = Executors.newFixedThreadPool(threads) { Thread(it).apply { priority = Thread.MIN_PRIORITY } }
    private var preview: Bitmap? = null

    private val store = context.getSharedPreferences("pulau", Context.MODE_PRIVATE)
    private val eko = Ekonomi(store)
    private var sound = store.getBoolean("sound", true)
    private var anim = store.getBoolean("anim", true)
    private var grid = store.getBoolean("grid", true)
    private var placed = load(store.getString("items7", null))
    private var spots = placed.map { spot(it) }.sortedBy { it.z }
    private val history = ArrayList<Pair<List<Placed>, Int>>()
    private val hits = ArrayList<Pair<RectF, () -> Unit>>()
    private var ghost: Placed? = null
    private var tool = 0
    private var screen = 0 // 0 splash, 1 loading, 2 main, 3 pengaturan
    private val heading = Paint().apply {
        color = -1; textAlign = Paint.Align.CENTER; isAntiAlias = true; isFakeBoldText = true
        setShadowLayer(4 * dp, 0f, 2 * dp, 0xAA2F2038.toInt())
    }
    private var confirmReset = false
    private var category = 0
    private val stroke2 = Paint().apply { color = -1; style = Paint.Style.STROKE; strokeWidth = 2.5f * dp; strokeCap = Paint.Cap.ROUND; isAntiAlias = true }

    private var camX = 2700f
    private var camY = 1980f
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
            zoom = pinch.roundToInt().toFloat()
            return true
        }
    }).apply { isQuickScaleEnabled = false }

    init {
        help = context.getSharedPreferences("pulau", Context.MODE_PRIVATE).getBoolean("help", true)
        addDockPath()
        sounds.setOnLoadCompleteListener { _, id, _ ->
            if (id == ids[R.raw.ambien_air]) {
                sounds.play(id, 0.3f, 0.3f, 0, -1, 1f)
                if (!sound) sounds.autoPause()
            }
        }
        for (r in intArrayOf(R.raw.ambien_air, R.raw.pasang_pohon, R.raw.pasang_bangunan, R.raw.pasang_batu, R.raw.pasang_jalan,
            R.raw.pasang_jembatan, R.raw.hapus, R.raw.undo, R.raw.putar, R.raw.ui_tap, R.raw.ui_kategori, R.raw.ui_gagal,
            R.raw.reset, R.raw.mulai, R.raw.npc_sapa, R.raw.kucing, R.raw.burung, R.raw.tanam, R.raw.panen, R.raw.koin, R.raw.naik_level)) ids[r] = sounds.load(context, r, 1)
        pool.execute { FILES.forEach { gambar.draw(Canvas(), it, 0f, 0f, 0.0, 0, paint) } }
        pool.execute {
            val made = overview()
            post { preview = made; invalidate() }
        }
    }

    private fun load(saved: String?): List<Placed> {
        if (saved != null) return saved.split(";").mapNotNull {
            val n = it.split(",").mapNotNull { part -> part.toIntOrNull() }
            if (n.size == 4 && n[0] in NAMES.indices) Placed(n[0], n[1], n[2], n[3] % 4) else null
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
        val c = tile(9, 600 * 4.5, 440 * 4.5)
        for (i in -6..6) add(Placed(10, c.u + i, c.v))
        add(Placed(6, c.u - 5, c.v - 2))
        add(Placed(6, c.u + 1, c.v - 2))
        add(Placed(15, c.u - 2, c.v + 1))
        for ((i, type) in listOf(13, 14, 15, 17, 16).withIndex()) add(tile(type, WORLD_W / 2 - 200.0 + i * 100, WORLD_H / 2 + 60.0))
        add(Placed(BRIDGE, -4 + U0, -36 + V0))
        add(Placed(BRIDGE, -55 + U0, 31 + V0, 1))
        add(Placed(BRIDGE, 37 + U0, 31 + V0, 1))
        many(1, "905,330")
        many(12, "700,545 815,550 1325,425 1300,478 745,560")
        many(2, "786,110 482,452 963,495")
        many(0, "380,98 405,102 432,98 575,95 600,100 845,120 880,124 675,178 733,170 773,207 900,230 946,228 1048,222 1124,222 1180,258 1256,238 1315,220 1162,298 270,333 318,355 362,338 290,380 553,343 597,327 634,326 682,335 715,347 576,380 681,383 550,438 642,470 890,462 950,440 835,514 786,540 1270,478 382,494")
        many(4, "150,250 160,270 145,285 135,232 215,112 235,105 435,80 465,75 490,72 1290,110 1305,122 1260,105")
        many(5, "180,400 200,408 260,525 285,522 340,545 385,548 1050,455 1080,462 1105,458 1200,300 1295,345")
        many(6, "700,330 420,385")
        many(7, "300,95 930,130 560,330 1290,420 440,570 665,580")
        for (i in -2..3) add(Placed(LADANG, c.u + i, c.v + 3))
        return out
    }

    private fun commit(next: List<Placed>) {
        stale = true
        placed = next
        spots = next.map { spot(it) }.sortedBy { it.z }
        store.edit().putString("items7", next.joinToString(";") { "${it.type},${it.u},${it.v},${it.dir}" }).apply()
    }

    private fun change(next: List<Placed>, cost: Int = 0) {
        history.add(placed to cost)
        eko.coins -= cost
        eko.save()
        commit(next)
    }

    private fun say(text: String) {
        message = text
        messageUntil = now() + 2.5
    }

    private fun addDockPath() {
        if (store.getBoolean("dock", false)) return
        var next = placed
        for (v in village.v + 1..shoreV) {
            val p = Placed(10, dockU, v)
            if (next.none { p.u - it.u in 0 until it.w && p.v - it.v in 0 until it.h } && fits(p.u, p.v, 1, 1)) next = next + p
        }
        commit(next)
        store.edit().putBoolean("dock", true).apply()
    }

    private fun cancelGhost() {
        moving?.let {
            placed = placed + it
            spots = placed.map { p -> spot(p) }.sortedBy { p -> p.z }
            stale = true
        }
        moving = null
        ghost = null
    }

    // tekan lama untuk memindahkan objek; data tersimpan baru diubah setelah dipasang
    private fun pickUp() {
        val t = tile(2, worldX(downX), worldY(downY))
        val found = placed.lastOrNull { !flat(it.type) && t.u - it.u in 0 until it.w && t.v - it.v in 0 until it.h } ?: return
        moving = found
        ghost = found
        placed = placed - found
        spots = placed.map { spot(it) }.sortedBy { it.z }
        stale = true
        multi = true
        play(R.raw.ui_tap)
        invalidate()
    }

    private fun place(g: Placed) {
        val old = moving
        val cost = if (old != null) 0 else COST[g.type]
        if (!canPlace(g) || eko.coins < cost) {
            say(if (eko.coins < cost) "Koin kurang" else if (!inLahan(g)) "Di luar lahan, perluas dulu" else "Tidak bisa di sini")
            play(R.raw.ui_gagal)
            return
        }
        if (old != null) {
            history.add((placed + old) to 0)
            commit(placed + g)
        } else change(placed + g, cost)
        moving = null
        ghost = null
        play(placeSound(g.type))
        effects.add(Triple("fx_pasang", spot(g), now()))
        // objek yang sama langsung siap dipasang lagi di sebelahnya
        if (old == null) ghost = listOf(g.w to 0, 0 to g.h, -g.w to 0)
            .map { Placed(g.type, g.u + it.first, g.v + it.second, g.dir) }
            .firstOrNull { canPlace(it) && eko.coins >= COST[g.type] }
    }

    private fun plot(sx: Float, sy: Float): Petak? {
        val t = tile(2, worldX(sx), worldY(sy))
        return if (placed.any { it.type == LADANG && it.u == t.u && it.v == t.v }) Petak(t.u, t.v) else null
    }

    private fun work(sx: Float, sy: Float) {
        val p = plot(sx, sy) ?: return
        if (harvesting) eko.harvest(p)?.let {
            floats.add(Triple("+1 ${TANAMAN[it].name}", p, now()))
            play(R.raw.panen)
        } else if (seed >= 0 && eko.plant(p, seed)) play(R.raw.tanam)
    }

    private fun gesture(e: MotionEvent): Boolean {
        val free = tool == 0 && ghost == null && !market && !help
        val v = tracker ?: VelocityTracker.obtain().also { tracker = it }
        if (e.actionMasked == MotionEvent.ACTION_DOWN) v.clear()
        v.addMovement(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                vx = 0f
                vy = 0f
                farming = false
                if (!free || hits.any { it.first.contains(e.x, e.y) }) return false
                val p = plot(e.x, e.y)
                harvesting = p != null && eko.ripe(p)
                if (harvesting || (seed >= 0 && p != null && p !in eko.plots)) {
                    farming = true
                    farmX = e.x
                    farmY = e.y
                    work(e.x, e.y)
                    return true
                }
                postDelayed(hold, 450)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                removeCallbacks(hold)
                farming = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (farming) {
                    val steps = max(1, (hypot(e.x - farmX, e.y - farmY) / (6 * dp)).toInt())
                    for (k in 1..steps) work(farmX + (e.x - farmX) * k / steps, farmY + (e.y - farmY) * k / steps)
                    farmX = e.x
                    farmY = e.y
                    return true
                }
                if (hypot(e.x - downX, e.y - downY) > ViewConfiguration.get(context).scaledTouchSlop) removeCallbacks(hold)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(hold)
                if (farming) {
                    farming = false
                    eko.save()
                    return true
                }
                if (free && dragging && !multi) {
                    v.computeCurrentVelocity(1000)
                    vx = -v.xVelocity / zoom
                    vy = -v.yVelocity / zoom
                }
            }
        }
        return false
    }

    private fun play(r: Int) {
        if (sound) ids[r]?.let { sounds.play(it, 1f, 1f, 1, 0, 1f) }
    }

    private fun now() = (SystemClock.uptimeMillis() - start) / 1000.0

    private fun placeSound(type: Int) = when (type) {
        0, 4, 5, 16, 17, in 31..34 -> R.raw.pasang_pohon
        7, 12 -> R.raw.pasang_batu
        BRIDGE -> R.raw.pasang_jembatan
        in ROADS -> R.raw.pasang_jalan
        else -> R.raw.pasang_bangunan
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE && sound) sounds.autoResume() else sounds.autoPause()
    }

    private val radius = intArrayOf(14, 22, 32, 46)
    private val landCost = intArrayOf(500, 1500, 4000, 10000)
    private fun inLahan(p: Placed): Boolean {
        val r = radius.getOrNull(eko.lahan) ?: return true
        return p.u >= village.u - r && p.u + p.w <= village.u + r && p.v >= village.v - r && p.v + p.h <= village.v + r
    }

    private fun expand() {
        val cost = landCost.getOrNull(eko.lahan) ?: return
        if (eko.coins < cost) {
            say("Koin kurang untuk perluasan")
            play(R.raw.ui_gagal)
            return
        }
        eko.coins -= cost
        eko.lahan++
        eko.save()
        say("Lahan diperluas!")
        play(R.raw.naik_level)
    }

    private fun canPlace(p: Placed) = inLahan(p) && placed.none {
        p.u < it.u + it.w && it.u < p.u + p.w && p.v < it.v + it.h && it.v < p.v + p.h
    } && fits(p.u, p.v, p.w, p.h, p.type == BRIDGE)

    private fun worldX(sx: Float) = ((sx - width / 2f) / zoom + camX).toDouble()
    private fun worldY(sy: Float) = ((sy - height / 2f) / zoom + camY).toDouble()

    private var stroke: Placed? = null
    private var painted = false

    private fun save() {
        eko.save()
        store.edit().putString("items7", placed.joinToString(";") { "${it.type},${it.u},${it.v},${it.dir}" }).apply()
    }

    private fun lay(p: Placed) {
        val others = placed.filterNot { it.type in ROADS && it.u == p.u && it.v == p.v }
        if (others.any { p.u - it.u in 0 until it.w && p.v - it.v in 0 until it.h }) return
        if (!inLahan(p) || !fits(p.u, p.v, 1, 1)) return
        if (eko.level < UNLOCK[p.type] || eko.coins < COST[p.type]) return
        eko.coins -= COST[p.type]
        if (!painted) {
            history.add(placed to 0)
            painted = true
            play(placeSound(p.type))
        }
        placed = others + p
        history[history.lastIndex] = history.last().first to history.last().second + COST[p.type]
        stale = true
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
            lay(Placed(type, u, v, if (alongV) 1 else 0))
        }
        stroke = end
        ghost = end
    }

    private fun tapWorld(sx: Float, sy: Float) {
        val g = ghost
        if (g == null && tool == 0) {
            val p = plot(sx, sy)
            pickSeed = if (p != null && p !in eko.plots) p else null
            harbor = false
            for (lift in 0..2) {
                val at = tile(2, worldX(sx), worldY(sy) + lift * 16)
                val found = placed.firstOrNull { o -> RESEP.any { it.building == o.type } && at.u - o.u in 0 until o.w && at.v - o.v in 0 until o.h } ?: continue
                val (text, ok) = eko.use(Petak(found.u, found.v), RESEP.first { it.building == found.type })
                say(text)
                play(if (ok) R.raw.panen else R.raw.ui_gagal)
                market = false
                return
            }
            val near = tile(2, worldX(sx), worldY(sy))
            if (near.u - dockU in -3..5 && near.v - shoreV in -2..11) {
                harbor = true
                market = false
                play(R.raw.ui_tap)
                return
            }
            if (p != null && p in eko.plots) say("Tumbuh ${(eko.progress(p) * 100).toInt()}%")
            market = false
        }
        if (g == null && tool == 0) {
            val x = worldX(sx)
            val y = worldY(sy)
            desa.warga.firstOrNull { !it.inside && hypot(it.x - x, it.y - it.lift - 8 - y) < 18 }?.let {
                it.greet(now())
                play(if (it.kind == "kucing") R.raw.kucing else R.raw.npc_sapa)
            }
        }
        if (g != null) ghost = tile(g.type, worldX(sx), worldY(sy), g.dir)
        else if (tool == 2) {
            val t = tile(2, worldX(sx), worldY(sy))
            placed.lastOrNull { t.u - it.u in 0 until it.w && t.v - it.v in 0 until it.h }?.let {
                change(placed - it, -COST[it.type] / 2)
                play(R.raw.hapus)
                effects.add(Triple("fx_hapus", spot(it), now()))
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
        if (gesture(e)) {
            invalidate()
            return true
        }
        val road = ghost?.type?.takeIf { flat(it) }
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
                    abs(worldX(e.x) - s.x) < max(56, SIZE[it.type] * 16) && worldY(e.y) - s.y > -40 - SIZE[it.type] * 20 && worldY(e.y) - s.y < 40 + SIZE[it.type] * 8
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
                    ghost = tile(g.type, worldX(e.x), worldY(e.y), g.dir)
                    // layar ikut bergeser saat objek diseret ke tepi
                    if (e.x < 70 * dp) camX -= 8f
                    if (e.x > width - 70 * dp) camX += 8f
                    if (e.y < 70 * dp) camY -= 6f
                    if (e.y > height - 70 * dp) camY += 6f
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
        else if (screen == 2 && (tool != 0 || ghost != null || market || harbor || seed >= 0 || pickSeed != null)) {
            harbor = false
            tool = 0
            seed = -1
            market = false
            pickSeed = null
            cancelGhost()
        } else return false
        confirmReset = false
        invalidate()
        return true
    }

    private fun drawIntro(canvas: Canvas) {
        hits.clear()
        canvas.drawColor(0xFFA8DCEB.toInt())
        bar.color = 0xFF2D8C93.toInt()
        canvas.drawRect(0f, height * 0.56f, width.toFloat(), height.toFloat(), bar)
        bar.color = 0xFFE3C185.toInt()
        canvas.drawOval(RectF(width * 0.22f, height * 0.62f, width * 0.78f, height * 0.88f), bar)
        bar.color = 0xFF8CC05F.toInt()
        canvas.drawOval(RectF(width * 0.25f, height * 0.62f, width * 0.75f, height * 0.83f), bar)
        canvas.save()
        canvas.translate(width / 2f, height * 0.73f)
        canvas.scale(1.7f * dp, 1.7f * dp)
        gambar.draw(canvas, "sakura", -55f, 0f, now(), 0, paint)
        gambar.draw(canvas, "torii", 0f, 8f, now(), 0, paint)
        gambar.draw(canvas, "rumah", 55f, 0f, now(), 0, paint)
        canvas.restore()
        heading.textSize = 46 * dp
        canvas.drawText("Shimaniwa", width / 2f, height * 0.22f, heading)
        if (screen == 0) {
            if (SystemClock.uptimeMillis() - start > 700) screen = 1
        } else {
            val missing = ArrayList<Pair<Int, Int>>()
            var total = 0
            // cukup gambar area di sekitar layar; sisanya menyusul saat bermain
            val halfW = width / zoom * 0.75f
            val halfH = height / zoom * 0.75f
            for (cy in Math.floorDiv((camY - halfH).toInt(), CHUNK)..Math.floorDiv((camY + halfH).toInt(), CHUNK))
                for (cx in Math.floorDiv((camX - halfW).toInt(), CHUNK)..Math.floorDiv((camX + halfW).toInt(), CHUNK)) {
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
            if (done == total) { screen = 2; play(R.raw.mulai) }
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
        row(0, 9, "Suara", sound) { sound = !sound; keep("sound", sound); if (sound) sounds.autoResume() else sounds.autoPause() }
        row(1, 10, "Animasi", anim) { anim = !anim; keep("anim", anim) }
        row(2, 11, "Grid", grid) { grid = !grid; keep("grid", grid) }
        row(3, 5, if (confirmReset) "Tap lagi untuk reset" else "Reset pulau", null) {
            if (confirmReset) { history.clear(); eko.reset(); commit(load(null)); store.edit().remove("dock").apply(); addDockPath(); play(R.raw.reset) }
            confirmReset = !confirmReset
        }
        canvas.drawText("Shimaniwa 1.6.0", width / 2f, height - 12 * dp, ui)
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
        for (cy in Math.floorDiv(y0, CHUNK) - 1..Math.floorDiv(y1, CHUNK) + 1)
            for (cx in Math.floorDiv(x0, CHUNK) - 1..Math.floorDiv(x1, CHUNK) + 1) {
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
            }
        request(missing)
        val r = radius.getOrNull(eko.lahan)
        if (tool != 0 && r != null) {
            val a = village.u - r + 0.0
            val b = village.u + r + 0.0
            val c = village.v - r + 0.0
            val d = village.v + r + 0.0
            val q = listOf(a to c, b to c, b to d, a to d)
            for (i in 0..3) {
                val (p, n) = q[i] to q[(i + 1) % 4]
                canvas.drawLine(isoX(p.first, p.second).toFloat(), isoY(p.first, p.second).toFloat(),
                    isoX(n.first, n.second).toFloat(), isoY(n.first, n.second).toFloat(), surf)
            }
        }

        for (v in shoreV..shoreV + 8) for (u in dockU - 1..dockU + 1)
            gambar.draw(canvas, "dermaga", isoX(u + 0.5, v + 0.5).toFloat(), isoY(u + 0.5, v + 0.5).toFloat(), 0.0, 0, paint)
        gambar.draw(canvas, "gudang_pelabuhan", isoX(dockU - 2.5, shoreV - 0.5).toFloat(), isoY(dockU - 2.5, shoreV - 0.5).toFloat(), 0.0, 0, paint)
        gambar.draw(canvas, "derek", isoX(dockU + 1.0, shoreV + 6.0).toFloat(), isoY(dockU + 1.0, shoreV + 6.0).toFloat(), if (anim) t else 0.0, 0, paint)
        val clock = System.currentTimeMillis()
        val away = when {
            clock - eko.shipLeft < 6000 -> (clock - eko.shipLeft) / 500.0
            clock < eko.shipArrive -> -1.0
            clock < eko.shipArrive + 6000 -> (eko.shipArrive + 6000 - clock) / 500.0
            else -> 0.0
        }
        if (away >= 0) gambar.draw(canvas, "kapal", isoX(dockU + 3.5, shoreV + 6.0 + away).toFloat(), isoY(dockU + 3.5, shoreV + 6.0 + away).toFloat(), if (anim) t else 0.0, 0, paint)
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
        fun sprite(s: Spot, p: Paint = paint) = gambar.draw(canvas, FILES[s.p.type], s.x.toFloat(), s.y.toFloat(),
            if (anim) t + (s.x + s.y) * 0.013 else 0.0, s.p.dir, p)
        val dt = (t - lastFrame).coerceIn(0.0, 0.1)
        lastFrame = t
        if (stale) {
            desa.update(placed.map { Objek(it.type, it.u, it.v, it.w, it.h) })
            stale = false
        }
        if (anim) desa.step(t, dt)
        val walkers = desa.warga.filter { !it.inside }.sortedBy { it.y }
        var next = 0
        fun walker(w: Warga) { if (w.x > x0 - 40 && w.x < x1 + 40 && w.y > y0 - 10 && w.y < y1 + 60) gambar.draw(canvas, "npc_${w.kind}_${if (w.moving) "jalan" else "diam"}",
            w.x.toFloat(), (w.y - w.lift).toFloat(), t, if (w.moving) w.dir else w.face, paint) }
        for (s in spots) {
            while (next < walkers.size && walkers[next].y < s.z) walker(walkers[next++])
            if (s.x < x0 - 180 || s.x > x1 + 180 || s.y < y0 - 90 || s.y > y1 + 260) continue
            // pohon diperbesar, objek baru dipasang memantul sebentar
            val size = 1f
            val age = effects.firstOrNull { it.first == "fx_pasang" && it.second.p === s.p }?.let { t - it.third } ?: 1.0
            val pop = if (age in 0.0..0.35) sin(age / 0.35 * PI).toFloat() * 0.18f else 0f
            canvas.save()
            canvas.scale(size * (1 - pop / 2), size * (1 + pop), s.x.toFloat(), s.y.toFloat())
            sprite(s)
            canvas.restore()
            RESEP.firstOrNull { it.building == s.p.type }?.let { r ->
                val progress = eko.jobProgress(Petak(s.p.u, s.p.v), r)
                val x = s.x.toFloat()
                val y = s.y - 66f
                if (progress != null && progress < 1f) {
                    bar.color = 0xCC122F2A.toInt()
                    canvas.drawRect(x - 14, y, x + 14, y + 5, bar)
                    bar.color = 0xFF8CC05F.toInt()
                    canvas.drawRect(x - 13, y + 1, x - 13 + 26 * progress, y + 4, bar)
                } else {
                    bar.color = if (progress != null) 0xFFF2C14E.toInt() else 0xCC122F2A.toInt()
                    canvas.drawCircle(x, y + if (progress != null) sin(t * 5).toFloat() * 2 else 0f, 9f, bar)
                    canvas.drawText(if (progress != null) "!" else "+", x, y + 4, Paint(ui).apply { textSize = 11f })
                }
            }
            if (s.p.type == LADANG) {
                val key = Petak(s.p.u, s.p.v)
                val crop = eko.plots[key]?.first
                if (crop != null) {
                    canvas.save()
                    gambar.draw(canvas, TANAMAN[crop].file, s.x.toFloat(), s.y.toFloat(), eko.stage(key).toDouble(), 0, paint)
                    canvas.restore()
                    if (eko.ripe(key)) {
                        bar.color = 0xFFF2C14E.toInt()
                        canvas.drawCircle(s.x.toFloat(), s.y - 32f + sin(t * 5 + s.p.u).toFloat() * 2, 3.5f, bar)
                    }
                }
            }
        }
        while (next < walkers.size) walker(walkers[next++])
        for (o in desa.lonely) {
            val x = isoX(o.u + o.w / 2.0, o.v + o.h / 2.0).toFloat()
            val y = isoY(o.u + o.w / 2.0, o.v + o.h / 2.0)
            val top = (y - level(x.toDouble(), y.toDouble()) * LIFT - 48).toFloat()
            bar.color = 0xEEE59A45.toInt()
            canvas.drawCircle(x, top, 7f, bar)
            bar.color = -1
            canvas.drawRect(x - 1, top - 4, x + 1, top + 1, bar)
            canvas.drawRect(x - 1, top + 3, x + 1, top + 5, bar)
        }
        if (anim) {
            // bebek di kolam, kupu-kupu di sekitar desa, burung melintas
            for (i in 0 until 6) {
                val turn = t * (0.12 + i * 0.015) + i * 1.05
                val x = 2799 + cos(turn) * (60 + i * 26)
                val y = 1674 + sin(turn) * (26 + i * 9)
                gambar.draw(canvas, "bebek", x.toFloat(), y.toFloat(), t + i, 0, paint, -sin(turn) < 0)
            }
            for (i in 0 until 12) {
                val x = 2700 + sin(i * 2.7) * 300 + sin(t * 0.7 + i) * 26
                val y = 1900 + cos(i * 1.9) * 170 + sin(t * 1.3 + i * 2) * 14
                gambar.draw(canvas, "kupu", x.toFloat(), y.toFloat(), t + i * 0.1, 0, paint)
            }
            for (i in 0 until 4) {
                val x = (t * 34 + i * 37) % 1500 + 1900
                gambar.draw(canvas, "burung", x.toFloat(), (1500 + i * 22 + sin(t + i) * 10).toFloat(), t + i * 0.2, 0, paint)
            }
        }
        floats.removeAll { t - it.third > 1.2 }
        for ((text, p, from) in floats) {
            val small = Paint(ui).apply { textSize = 9f }
            canvas.drawText(text, p.x.toFloat(), (p.y - 16 - (t - from) * 18).toFloat(), small)
        }
        if (abs(vx) + abs(vy) > 8f) {
            camX = (camX + vx * dt.toFloat()).coerceIn(0f, WORLD_W.toFloat())
            camY = (camY + vy * dt.toFloat()).coerceIn(0f, WORLD_H.toFloat())
            val slow = exp(-5 * dt).toFloat()
            vx *= slow
            vy *= slow
            postInvalidate()
        }
        effects.removeAll { t - it.third >= 0.5 }
        for ((name, s, from) in effects) gambar.draw(canvas, name, s.x.toFloat(), s.y.toFloat(), t - from, 0, paint)
        if (anim && t > nextBird) {
            play(R.raw.burung)
            nextBird = t + 10 + Math.random() * 15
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
            sprite(s, faded)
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
        canvas.save()
        val k = maxH / (if (SIZE[type] >= 6) SIZE[type] * 24f else if (SIZE[type] == 3) 140f else 80f)
        canvas.translate(cx, top + maxH * (if (SIZE[type] >= 6) 0.7f else 0.82f))
        canvas.scale(k, k)
        gambar.draw(canvas, FILES[type], 0f, 0f, 0.0, 0, paint)
        canvas.restore()
    }

    private fun drawUi(canvas: Canvas) {
        hits.clear()
        val dark = 0xE6122F2A.toInt()
        val green = 0xEE2E7D46.toInt()
        val panel = if (tool == 1 && ghost == null) height - 100 * dp else height.toFloat()
        if (tool == 1 && ghost == null && eko.lahan < radius.size)
            button(canvas, RectF(width - 210 * dp, panel - 48 * dp, width - 8 * dp, panel - 8 * dp), green, "Perluas lahan (${landCost[eko.lahan]})") { expand() }
        if (tool == 1 && ghost == null) {
            bar.color = dark
            canvas.drawRect(0f, panel, width.toFloat(), height.toFloat(), bar)
            hits.add(RectF(0f, panel, width.toFloat(), height.toFloat()) to {})
            CAT_NAMES.forEachIndexed { i, name ->
                val x = 8 * dp + i * 108 * dp
                button(canvas, RectF(x, panel + 4 * dp, x + 102 * dp, panel + 32 * dp), if (i == category) GRASS[2] else dark, name) { category = i; play(R.raw.ui_kategori) }
            }
            val cell = min(86 * dp, (width - 16 * dp) / CATS[category].size)
            CATS[category].forEachIndexed { i, type ->
                val x = 8 * dp + i * cell
                button(canvas, RectF(x, panel + 36 * dp, x + cell - 6 * dp, height - 4 * dp), if (ghost?.type == type) GRASS[1] else 0x55000000, "") {
                    if (eko.level < UNLOCK[type]) {
                        say("Terbuka di level ${UNLOCK[type]}")
                        play(R.raw.ui_gagal)
                    } else {
                        ghost = tile(type, camX.toDouble(), camY.toDouble())
                        play(R.raw.ui_tap)
                    }
                }
                thumb(canvas, type, x + cell / 2 - 3 * dp, panel + 39 * dp, cell - 14 * dp, 40 * dp)
                canvas.drawText(NAMES[type] + if (eko.level < UNLOCK[type]) " L${UNLOCK[type]}" else " ${COST[type]}", x + cell / 2 - 3 * dp, height - 8 * dp, ui)
            }
        }
        val low = panel - 30 * dp
        icon(canvas, 2, width - 88 * dp, low, dark) { history.removeLastOrNull()?.let { commit(it.first); eko.coins += it.second; eko.save(); play(R.raw.undo) } }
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
        val pill = RectF(width - 164 * dp, 12 * dp, width - 60 * dp, 48 * dp)
        bar.color = dark
        canvas.drawRoundRect(pill, 18 * dp, 18 * dp, bar)
        canvas.drawText("Warga ${desa.warga.size}", pill.centerX(), pill.centerY() + ui.textSize / 3, ui)
        if (tool != 0 || seed >= 0) button(canvas, RectF(8 * dp, 92 * dp, 100 * dp, 128 * dp), green, "Selesai") {
            tool = 0
            seed = -1
            cancelGhost()
        }
        val g = ghost
        if (g != null && !flat(g.type)) {
            val at = spot(g)
            val mid = ((at.x - camX) * zoom + width / 2f).coerceIn(90 * dp, width - 90 * dp)
            val under = ((at.y - camY) * zoom + height / 2f + 56 * dp).coerceIn(110 * dp, height - 30 * dp)
            icon(canvas, 4, mid - 56 * dp, under, green) { place(g) }
            icon(canvas, 5, mid, under, 0xEE2D6F8C.toInt()) { ghost = Placed(g.type, g.u, g.v, (g.dir + 1) % 4); play(R.raw.putar) }
            icon(canvas, 6, mid + 56 * dp, under, 0xEE8A3030.toInt()) { cancelGhost() }
        }
    }

    private fun drawHelp(canvas: Canvas) {
        hits.add(RectF(0f, 0f, width.toFloat(), height.toFloat()) to {})
        canvas.drawColor(0x99122F2A.toInt())
        val card = RectF(width / 2f - 190 * dp, height / 2f - 110 * dp, width / 2f + 190 * dp, height / 2f + 110 * dp)
        bar.color = 0xFF1F4A42.toInt()
        canvas.drawRoundRect(card, 16 * dp, 16 * dp, bar)
        listOf("Tap ladang untuk menanam, geser untuk banyak petak", "Titik emas berarti siap panen",
            "Jual di Gudang, lalu bangun desa dengan tombol +", "Tekan lama objek untuk memindahkannya").forEachIndexed { i, line ->
            canvas.drawText(line, width / 2f, card.top + (36 + i * 28) * dp, ui)
        }
        button(canvas, RectF(width / 2f - 60 * dp, card.bottom - 56 * dp, width / 2f + 60 * dp, card.bottom - 16 * dp), 0xFF2E7D46.toInt(), "Mulai") {
            help = false
            store.edit().putBoolean("help", false).apply()
        }
    }

    private fun drawGame(canvas: Canvas) {
        eko.population = desa.warga.size
        eko.houses = placed.count { it.type == 6 }
        eko.built = placed.map { it.type }.toSet()
        eko.check()?.let {
            say(it)
            play(R.raw.koin)
        }
        if (eko.levelUp) {
            eko.levelUp = false
            say("Naik ke level ${eko.level}! Ada yang baru terbuka")
            play(R.raw.naik_level)
        }
        val dark = 0xE6122F2A.toInt()
        fun box(r: RectF, color: Int = dark) {
            bar.color = color
            canvas.drawRoundRect(r, 12 * dp, 12 * dp, bar)
        }
        val hud = RectF(8 * dp, 8 * dp, 188 * dp, 52 * dp)
        box(hud)
        bar.color = 0xFFF2C14E.toInt()
        canvas.drawCircle(24 * dp, 26 * dp, 8 * dp, bar)
        canvas.drawText("${eko.coins}", 60 * dp, 31 * dp, ui)
        canvas.drawText("Level ${eko.level}", 140 * dp, 31 * dp, ui)
        box(RectF(16 * dp, 40 * dp, 180 * dp, 46 * dp), 0x55FFFFFF)
        box(RectF(16 * dp, 40 * dp, (16 + 164 * eko.levelProgress) * dp, 46 * dp), GRASS[3])
        eko.goalText?.let {
            val w = ui.measureText(it) + 20 * dp
            box(RectF(8 * dp, 58 * dp, 8 * dp + w, 84 * dp))
            canvas.drawText(it, 8 * dp + w / 2, 75 * dp, ui)
        }
        if (now() < messageUntil) {
            val w = ui.measureText(message) + 32 * dp
            box(RectF(width / 2f - w / 2, 58 * dp, width / 2f + w / 2, 90 * dp))
            canvas.drawText(message, width / 2f, 79 * dp, ui)
        }
        if (tool != 1) button(canvas, RectF(8 * dp, height - 52 * dp, 104 * dp, height - 8 * dp), dark, "Gudang") {
            market = !market
            pickSeed = null
            cancelGhost()
        }
        val p = pickSeed
        if (p != null) TANAMAN.forEachIndexed { i, t ->
            val cell = (width - 16 * dp) / 5
            val x = 8 * dp + (i % 5 + 0.5f) * cell
            val rowTop = height - (108 - (i / 5) * 48) * dp
            val open = eko.level >= t.level
            val label = if (open) "${t.name} ${t.cost}" else "${t.name} L${t.level}"
            button(canvas, RectF(x - cell / 2 + 2 * dp, rowTop, x + cell / 2 - 2 * dp, rowTop + 44 * dp), if (open) 0xEE2E7D46.toInt() else dark, label) {
                if (eko.plant(p, i)) {
                    seed = i
                    pickSeed = null
                    eko.save()
                    play(R.raw.tanam)
                    say("Geser di ladang lain untuk menanam")
                } else {
                    say(if (open) "Koin kurang" else "Terbuka di level ${t.level}")
                    play(R.raw.ui_gagal)
                }
            }
        }
        if (harbor) {
            val panel = RectF(width / 2f - 180 * dp, 92 * dp, width / 2f + 180 * dp, 272 * dp)
            hits.add(panel to {})
            box(panel, 0xF21F4A42.toInt())
            canvas.drawText("Pelabuhan: pesanan kapal", width / 2f, 116 * dp, ui)
            if (!eko.shipDocked) canvas.drawText("Kapal sedang berlayar, tunggu sebentar", width / 2f, 180 * dp, ui)
            else {
                eko.cargo.forEachIndexed { i, o ->
                    canvas.drawText("${BARANG[o.crop].name}  ${eko.stock[o.crop]}/${o.qty}", width / 2f, (142 + i * 22) * dp, ui)
                }
                val ready = eko.cargoReady
                button(canvas, RectF(width / 2f - 120 * dp, 214 * dp, width / 2f + 120 * dp, 256 * dp), if (ready) 0xFF2E7D46.toInt() else 0x44FFFFFF, "Muat kapal  +${eko.cargoReward}") {
                    if (eko.sendShip()) {
                        harbor = false
                        play(R.raw.koin)
                    } else play(R.raw.ui_gagal)
                }
            }
            return
        }
        if (!market) return
        val card = RectF(width / 2f - 180 * dp, 56 * dp, width / 2f + 180 * dp, 312 * dp)
        hits.add(card to {})
        box(card, 0xF21F4A42.toInt())
        BARANG.indices.filter { eko.stock[it] > 0 }.chunked(5).take(2).forEachIndexed { row, list ->
            canvas.drawText(list.joinToString("   ") { "${BARANG[it].name} ${eko.stock[it]}" }, width / 2f, (76 + row * 18) * dp, ui)
        }
        fun action(i: Int, label: String, ready: Boolean, run: () -> Unit) {
            val top = (106 + i * 48) * dp
            button(canvas, RectF(card.left + 12 * dp, top, card.right - 12 * dp, top + 40 * dp), if (ready) 0xFF2E7D46.toInt() else 0x44FFFFFF, label) {
                if (ready) {
                    run()
                    play(R.raw.koin)
                } else play(R.raw.ui_gagal)
            }
        }
        action(0, "Jual semua  +${eko.stockValue}", eko.stockValue > 0) { eko.sellAll() }
        if (desa.warga.isEmpty()) canvas.drawText("Bangun rumah dan jalan untuk menerima pesanan", width / 2f, 184 * dp, ui)
        else eko.orders.forEachIndexed { i, o ->
            action(i + 1, "Kirim ${o.qty} ${BARANG[o.crop].name}  +${o.coins}", eko.stock[o.crop] >= o.qty) { eko.fulfill(i) }
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(WATER[0])
        when (screen) {
            0, 1 -> drawIntro(canvas)
            2 -> {
                drawWorld(canvas, (SystemClock.uptimeMillis() - start) / 1000.0)
                drawUi(canvas)
                drawGame(canvas)
                if (help) drawHelp(canvas)
                postInvalidateDelayed(if (anim) 33L else 500L)
            }
            else -> drawSettings(canvas)
        }
    }
}
