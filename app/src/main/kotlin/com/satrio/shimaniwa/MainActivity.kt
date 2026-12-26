package com.satrio.shimaniwa

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.Window
import kotlin.concurrent.thread
import kotlin.math.*

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(IslandView(this))
    }
}

private fun ramp(vararg c: Long) = IntArray(c.size) { (0xFF000000L or c[it]).toInt() }
private val GRASS = ramp(0x27554a, 0x357047, 0x4d8c45, 0x74a84a, 0xa6c35a)
private val SAND = ramp(0xa9786a, 0xc99b72, 0xe3c185, 0xf2dda0)
private val WATER = ramp(0x1e4668, 0x24667f, 0x2d8c93, 0x4fbcae, 0xbdeee0)
private val EARTH = ramp(0x3d2a45, 0x5c3d45, 0x80564a, 0xa8754f)
private val PINK = ramp(0x8a3f6b, 0xbf5f86, 0xe487a3, 0xf6b4c0, 0xffe0dc)
private val BARK = ramp(0x2f2038, 0x4d3040, 0x6f4745, 0x946650)
private val RED = ramp(0x5a1f45, 0x94293f, 0xc9433c, 0xee7550)
private val ROOF = ramp(0x232844, 0x353f60, 0x4c5c7a, 0x748b98)
private val WALL = ramp(0x9c8a9a, 0xcfc0b4, 0xefe4cc, 0xfff6dd)

private const val W = 800
private const val H = 460
private const val LIFT = 14
private fun isoX(u: Double, v: Double) = (400 + (u - v) * 16).toInt()
private fun isoY(u: Double, v: Double) = (40 + (u + v) * 8).toInt()

private fun hash(x: Int, y: Int): Double {
    val s = sin(x * 127.1 + y * 311.7) * 43758.5453
    return s - floor(s)
}

private fun noise(x: Double, y: Double, period: Int = 0): Double {
    val i = floor(x).toInt()
    val j = floor(y).toInt()
    val f = x - i
    val k = y - j
    val a = f * f * (3 - 2 * f)
    val b = k * k * (3 - 2 * k)
    val i0 = if (period > 0) i.mod(period) else i
    val i1 = if (period > 0) (i + 1).mod(period) else i + 1
    val top = hash(i0, j) + (hash(i1, j) - hash(i0, j)) * a
    val bot = hash(i0, j + 1) + (hash(i1, j + 1) - hash(i0, j + 1)) * a
    return top + (bot - top) * b
}

private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
private fun bayer(x: Int, y: Int) = BAYER[(y and 3) * 4 + (x and 3)] / 16.0

private class Px(val w: Int, val h: Int) {
    val d = IntArray(w * h)
    fun rect(x: Int, y: Int, c: Int, rw: Int = 1, rh: Int = 1) {
        for (j in max(y, 0) until min(y + rh, h))
            for (i in max(x, 0) until min(x + rw, w)) d[j * w + i] = c
    }
    fun solid(x: Int, y: Int) = d[y * w + x] != 0
    fun bmp(): Bitmap = Bitmap.createBitmap(d, w, h, Bitmap.Config.ARGB_8888)
        .also { it.density = Bitmap.DENSITY_NONE }
}

private fun warp(u: Double, v: Double) = (noise(u * 0.6, v * 0.6) - 0.5) * 2.4

private fun isHill(x: Int, y: Int): Boolean {
    val a = (x - 400) / 16.0
    val b = (y - 40) / 8.0
    val u = (a + b) / 2
    val v = (b - a) / 2
    val d = hypot(u - 9, v - 9)
    return d < 4.8 && d + warp(u, v) * 0.6 < 4
}

private class Terrain(val base: Bitmap, val foam: List<Bitmap>, val tufts: List<Pair<Int, Int>>)

private fun terrain(): Terrain {
    val base = Px(W, H)
    val foam = List(4) { Px(W, H) }
    val tufts = mutableListOf<Pair<Int, Int>>()
    val wave = doubleArrayOf(0.12, 0.25, 0.4, 0.25)
    for (y in 0 until H) for (x in 0 until W) {
        val raised = isHill(x, y + LIFT)
        var wall = 0
        if (!raised) {
            var k = LIFT - 1
            while (k > 0 && wall == 0) {
                if (isHill(x, y + k)) wall = LIFT - k
                k--
            }
        }
        val a = (x - 400) / 16.0
        val b = (y + (if (raised) LIFT else 0) - 40) / 8.0
        val u = (a + b) / 2
        val v = (b - a) / 2
        val r = hypot(u - 12, v - 12) + warp(u, v)
        val c = if (wall > 0) {
            EARTH[if (wall < 3) 0 else if (noise(x / 5.0, y / 2.0) > 0.55) 2 else 1]
        } else if (raised || r < 7.6) {
            if (x % 7 == 0 && y % 5 == 0 && hash(x, y) > 0.6) tufts.add(x to y)
            val patch = noise(u * 0.8 + 9, v * 0.8) + (bayer(x, y) - 0.5) * 0.08
            if (hash(x shr 1, y) > 0.992) GRASS[4] else GRASS[if (patch > 0.56) 3 else 2]
        } else if (r < 9.4) {
            SAND[if (r > 9.05) 1 else if (noise(x / 7.0, y / 4.0) > 0.65) 3 else 2]
        } else {
            val d = r + (bayer(x, y) - 0.5) * 0.5
            foam.forEachIndexed { i, f ->
                val edge = 9.4 + wave[i]
                if (r < edge && (r > edge - 0.12 || r < 9.5)) f.rect(x, y, WATER[4])
            }
            if (noise(x / 9.0, y / 2.0) > 0.8) WATER[if (d < 11.3) 3 else 1]
            else WATER[if (d < 10.3) 3 else if (d < 11.3) 2 else if (d < 12.6) 1 else 0]
        }
        base.rect(x, y, c)
    }
    return Terrain(base.bmp(), foam.map { it.bmp() }, tufts)
}

private fun shadow(s: Px, cx: Int, cy: Int, rx: Int, ry: Int) {
    for (y in -ry..ry) for (x in -rx..rx) {
        val inside = (x.toDouble() / rx).pow(2) + (y.toDouble() / ry).pow(2) < 1
        if (inside && ((x + y) and 1) != 0) s.rect(cx + x, cy + y, GRASS[0])
    }
}

private fun sakura(frame: Int): Bitmap {
    val s = Px(72, 80)
    val leaves = Px(72, 80)
    shadow(s, 42, 72, 24, 7)
    for (y in 40 until 74) {
        val w = if (y > 68) 9 else 6
        val x = 36 - w / 2 + (if (y < 52) 1 else 0)
        s.rect(x, y, BARK[2], w)
        s.rect(x, y, BARK[3], 2)
        s.rect(x + w - 2, y, BARK[1], 2)
    }
    val clumps = listOf(
        Triple(22, 40, 13), Triple(50, 40, 13), Triple(36, 44, 12),
        Triple(28, 26, 14), Triple(47, 25, 13), Triple(37, 15, 12)
    )
    clumps.forEachIndexed { n, (cx, cy, r) ->
        val sway = if (cy < 30) frame else frame / 2
        for (y in -r..r) for (x in -r..r) {
            if (hypot(x.toDouble(), y * 1.2) > r - noise(x / 3.0 + n * 9, y / 3.0) * 4) continue
            val l = (-x * 0.6 - y * 0.8) / r + (noise(x / 2.5 + n, y / 2.5) - 0.5) * 0.5
            leaves.rect(cx + x + sway, cy + y, PINK[if (l > 0.55) 4 else if (l > 0.15) 3 else if (l > -0.3) 2 else 1])
        }
    }
    val outline = mutableListOf<Triple<Int, Int, Int>>()
    for (y in 1 until 79) for (x in 1 until 71) {
        if (leaves.solid(x, y)) continue
        val lit = leaves.solid(x + 1, y) || leaves.solid(x, y + 1)
        if (lit || leaves.solid(x - 1, y) || leaves.solid(x, y - 1))
            outline.add(Triple(x, y, PINK[if (lit) 1 else 0]))
    }
    outline.forEach { (x, y, c) -> leaves.rect(x, y, c) }
    for (i in s.d.indices) if (leaves.d[i] != 0) s.d[i] = leaves.d[i]
    return s.bmp()
}

private fun shrine(): Bitmap {
    val s = Px(96, 96)
    val cx = 48
    shadow(s, 58, 76, 36, 14)
    fun box(bottom: Int, w: Int, h: Int, left: Int, right: Int) {
        for (i in 0 until w) {
            val y = bottom - (i shr 1) - h
            s.rect(cx - 1 - i, y, left, 1, h)
            s.rect(cx + i, y, right, 1, h)
        }
    }
    box(86, 34, 6, WALL[1], WALL[0])
    box(80, 26, 22, WALL[3], WALL[1])
    for (i in intArrayOf(0, 12, 24)) {
        s.rect(cx - 2 - i, 58 - (i shr 1), RED[3], 2, 22)
        s.rect(cx + i, 58 - (i shr 1), RED[1], 2, 22)
    }
    box(78, 8, 14, BARK[1], BARK[0])
    for (k in 0..20) {
        val w = (38 * (1 - k / 22.0)).roundToInt()
        val fy = 62 - k - ((38 - w) shr 1)
        val tile = k % 4 == 0
        for (i in 0 until w) {
            s.rect(cx - 1 - i, fy - (i shr 1) - 2, ROOF[if (tile) 1 else if (k < 2) 3 else 2], 1, 3)
            s.rect(cx + i, fy - (i shr 1) - 2, ROOF[if (tile) 0 else 1], 1, 3)
        }
    }
    s.rect(cx - 3, 20, RED[2], 6, 5)
    s.rect(cx - 3, 20, RED[3], 6)
    return s.bmp()
}

private fun tuft(frame: Int): Bitmap {
    val s = Px(7, 6)
    intArrayOf(1, 3, 5).forEachIndexed { i, x ->
        s.rect(x, 3, GRASS[1], 1, 3)
        s.rect(x + frame - 1, if (i == 1) 1 else 2, GRASS[4], 1, 2)
    }
    return s.bmp()
}

private fun clouds(): Bitmap {
    val s = Px(W, H)
    for (y in 0 until H) for (x in 0 until W)
        if (noise(x / 100.0, y / 55.0, 8) > 0.62 + bayer(x, y) * 0.08) s.rect(x, y, 0x30203060)
    return s.bmp()
}

private class Item(val x: Int, val y: Int, val ax: Int, val ay: Int, val frames: List<Bitmap>)
private class Scene(val land: Terrain, val items: List<Item>, val clouds: Bitmap)

private fun buildScene(): Scene {
    val land = terrain()
    val hx = isoX(8.5, 8.5)
    val hy = isoY(8.5, 8.5)
    val blades = List(3) { tuft(it) }
    val items = land.tufts
        .filter { hypot((it.first - hx).toDouble(), (it.second - hy).toDouble()) > 45 }
        .map { Item(it.first, it.second, 3, 5, blades) } +
        Item(hx, hy - LIFT + 12, 48, 80, listOf(shrine())) +
        Item(isoX(14.5, 10.0), isoY(14.5, 10.0), 36, 72, List(3) { sakura(it) })
    return Scene(land, items.sortedBy { it.y }, clouds())
}

class IslandView(context: Context) : View(context) {
    @Volatile private var scene: Scene? = null
    private val paint = Paint().apply { isAntiAlias = false; isFilterBitmap = false }
    private val petal = Paint().apply { color = PINK[3] }
    private val start = SystemClock.uptimeMillis()
    private var zoom = 3
    private var camX = 400f
    private var camY = 232f
    private var lastX = 0f
    private var lastY = 0f
    private var lastTap = 0L

    init {
        thread {
            scene = buildScene()
            postInvalidate()
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            if (e.eventTime - lastTap < 300) zoom = if (zoom == 5) 2 else zoom + 1
            lastTap = e.eventTime
        } else if (e.actionMasked == MotionEvent.ACTION_MOVE) {
            camX = (camX - (e.x - lastX) / zoom).coerceIn(0f, W.toFloat())
            camY = (camY - (e.y - lastY) / zoom).coerceIn(0f, H.toFloat())
        }
        lastX = e.x
        lastY = e.y
        return true
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(WATER[0])
        val s = scene ?: return
        val t = (SystemClock.uptimeMillis() - start) / 1000.0
        fun draw(b: Bitmap, x: Int, y: Int) = canvas.drawBitmap(b, x.toFloat(), y.toFloat(), paint)

        canvas.save()
        canvas.translate(
            -((camX - width / 2f / zoom) * zoom).roundToInt().toFloat(),
            -((camY - height / 2f / zoom) * zoom).roundToInt().toFloat()
        )
        canvas.scale(zoom.toFloat(), zoom.toFloat())
        draw(s.land.base, 0, 0)
        draw(s.land.foam[(t * 4).toInt() % 4], 0, 0)
        for (item in s.items) {
            val w = sin(t * 2 - (item.x + item.y) * 0.03)
            val frame = if (w > 0.6) 2 else if (w > -0.2) 1 else 0
            draw(item.frames[frame % item.frames.size], item.x - item.ax, item.y - item.ay)
        }
        val px = isoX(14.5, 10.0)
        val py = isoY(14.5, 10.0)
        for (i in 0 until 30) {
            val age = (t * 30 + i * 4) % 120
            val x = (px - 20 + age * 0.7 + sin(age / 8 + i) * 6).roundToInt().toFloat()
            val y = (py - 45 + age * 0.4 + (i % 9) * 3).roundToInt().toFloat()
            canvas.drawRect(x, y, x + 2, y + 1, petal)
        }
        val drift = (t * 6).toInt() % W
        draw(s.clouds, drift, 0)
        draw(s.clouds, drift - W, 0)
        canvas.restore()
        postInvalidateOnAnimation()
    }
}
