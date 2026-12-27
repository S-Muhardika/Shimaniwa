package com.shimaniwa.game

import android.graphics.Bitmap
import kotlin.math.*

const val WORLD_W = 6719
const val WORLD_H = 2880
const val LIFT = 14
const val CHUNK = 256
const val U0 = 195
const val V0 = -15

// Semua bentuk peta berupa persegi di ruang grid (a, b), jadi tepinya selalu lurus
private class Area(val a0: Int, val b0: Int, val a1: Int, val b1: Int) {
    fun has(a: Double, b: Double) = a >= a0 && a < a1 && b >= b0 && b < b1
    fun far(a: Double, b: Double) = maxOf(a0 - a, a - a1, b0 - b, b - b1)
}

private const val S = 4.5
private fun pts(s: String) = s.split(" ").map {
    val (x, y) = it.split(",")
    doubleArrayOf(x.toInt() * S, y.toInt() * S)
}
private class Shape(s: String) {
    val p = pts(s)
    private val x0 = p.minOf { it[0] }
    private val x1 = p.maxOf { it[0] }
    private val y0 = p.minOf { it[1] }
    private val y1 = p.maxOf { it[1] }
    fun inside(x: Double, y: Double): Boolean {
        if (x < x0 || x > x1 || y < y0 || y > y1) return false
        var c = false
        var j = p.size - 1
        for (i in p.indices) {
            val a = p[i]
            val b = p[j]
            if ((a[1] > y) != (b[1] > y) && x < (b[0] - a[0]) * (y - a[1]) / (b[1] - a[1]) + a[0]) c = !c
            j = i
        }
        return c
    }
    fun signed(x: Double, y: Double): Double {
        var best = 1e12
        for (i in p.indices) {
            val a = p[i]
            val b = p[(i + 1) % p.size]
            val dx = b[0] - a[0]
            val dy = b[1] - a[1]
            val t = (((x - a[0]) * dx + (y - a[1]) * dy) / (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
            val ex = x - a[0] - t * dx
            val ey = y - a[1] - t * dy
            best = min(best, ex * ex + ey * ey)
        }
        return if (inside(x, y)) sqrt(best) else -sqrt(best)
    }
}

private val COAST = Shape("70,215 120,150 160,115 250,75 340,55 430,60 520,60 570,90 660,105 740,112 800,105 850,60 900,48 980,68 1050,50 1130,62 1220,80 1310,95 1345,135 1350,215 1320,240 1250,270 1290,310 1370,345 1415,390 1380,440 1320,480 1290,560 1220,585 1110,575 1085,540 1020,510 940,500 915,520 920,555 860,575 760,575 700,595 660,560 650,500 590,470 500,465 420,490 430,550 390,580 290,575 220,540 140,510 95,450 110,400 180,385 190,350 130,320 105,270")
private val HILLS = listOf(
    "175,200 260,125 330,115 520,140 540,190 500,250 420,300 300,300 200,260",
    "300,130 360,115 500,140 515,170 440,205 330,190 295,150",
    "1020,105 1180,100 1295,165 1220,215 1150,228 1040,205 1090,175 1030,150",
    "1022,110 1090,100 1180,112 1210,150 1130,180 1045,165",
    "770,360 820,290 920,250 1040,260 1080,355 1020,420 900,420 830,400",
    "818,330 870,300 960,300 975,380 890,385 820,355",
    "103,425 190,400 300,395 400,420 395,470 330,495 250,505 170,500 110,460",
    "220,440 270,415 370,420 395,445 340,470 250,465"
).map { Shape(it) }
private val POND = Shape("555,372 575,350 620,340 668,352 695,375 665,398 615,405 570,392")
// Saluran air lurus mengikuti sumbu grid
private val CHANNELS = listOf(Area(-4, -160, -2, 29), Area(-160, 31, -7, 33), Area(4, 31, 105, 33))
// Pantai lebar: x, y, radius
private val BEACHES = listOf(doubleArrayOf(760 * S, 560 * S, 620.0), doubleArrayOf(1340 * S, 440 * S, 570.0))

private fun beach(x: Double, y: Double) = 28.0 + BEACHES.sumOf { max(0.0, 1 - hypot(x - it[0], y - it[1]) / it[2]) * 220 }
private fun channel(a: Double, b: Double) = CHANNELS.any { it.has(a, b) }
private fun ta(x: Double, y: Double) = (x / 16 + y / 8) / 2 - U0
private fun tb(x: Double, y: Double) = (y / 8 - x / 16) / 2 - V0

fun level(x: Double, y: Double): Int {
    val a = ta(x, y)
    val b = tb(x, y)
    if (CHANNELS.any { it.far(a, b) < 1.5 }) return 0
    val wx = x + (noise(x / 40, y / 40) - 0.5) * 22
    val wy = y + (noise(x / 40 + 7, y / 40) - 0.5) * 22
    return min(HILLS.count { it.inside(wx, wy) }, 2)
}

fun isoX(u: Double, v: Double) = ((u - v) * 16).roundToInt()
fun isoY(u: Double, v: Double) = ((u + v) * 8).roundToInt()

fun fits(u: Int, v: Int, w: Int, h: Int, wet: Boolean = false): Boolean {
    if (wet) return (0 until w).all { i -> (0 until h).all { j -> channel(u - U0 + i + 0.5, v - V0 + j + 0.5) } } &&
        COAST.inside(isoX(u + w / 2.0, v + h / 2.0).toDouble(), isoY(u + w / 2.0, v + h / 2.0).toDouble())
    var first = -1
    for (i in 0 until w) for (j in 0 until h) {
        val x = isoX(u + i + 0.5, v + j + 0.5).toDouble()
        val y = isoY(u + i + 0.5, v + j + 0.5).toDouble()
        val l = level(x, y)
        if (first < 0) first = l
        if (l != first || channel(ta(x, y), tb(x, y)) || COAST.signed(x, y) < 12 || POND.signed(x, y) > -8) return false
    }
    return true
}

private fun paintGround(x: Double, y: Double, top: Boolean, coast: Double, sand: Double, pond: Double): Int {
    val ix = x.toInt()
    val iy = y.toInt()
    val c = coast + (noise(x / 23, y / 17) - 0.5) * 18
    if (top) {
        if (c < 0) {
            val d = -c + (bayer(ix, iy) - 0.5) * 10
            val band = if (d < 24) 3 else if (d < 60) 2 else if (d < 130) 1 else 0
            return WATER[if (noise(x / 9, y / 2) > 0.8) min(band + 1, 3) else band]
        }
        val a = ta(x, y)
        val b = tb(x, y)
        if (channel(a, b)) {
            val deep = channel(a - 0.25, b) && channel(a + 0.25, b) && channel(a, b - 0.25) && channel(a, b + 0.25)
            return if (!deep && !POND.inside(x, y)) SAND[0] else WATER[if (noise(x / 9, y / 2) > 0.75) 3 else 2]
        }
        if (c < sand) return SAND[if (c < 5) 1 else if (hash(ix, iy) > 0.985) 0 else if (noise(x / 7, y / 4) > 0.65) 3 else 2]
        val p = pond + (noise(x / 11, y / 11) - 0.5) * 6
        if (p > -5) return WATER[if (p < 0) 4 else if (noise(x / 9, y / 2) > 0.75) 3 else 2]
    }
    if (hash(ix shr 1, iy) > 0.992) return GRASS[4]
    return GRASS[if (noise(x / 37, y / 23) + (bayer(ix, iy) - 0.5) * 0.08 > 0.56) 3 else 2]
}

class Chunk(val base: Bitmap, val foam: List<FloatArray>, val tufts: List<Pair<Int, Int>>)

private val deepSea by lazy {
    val s = Px(CHUNK, CHUNK)
    for (y in 0 until CHUNK) for (x in 0 until CHUNK) s.rect(x, y, WATER[if (noise(x / 9.0, y / 2.0) > 0.8) 1 else 0])
    s.bmp(Bitmap.Config.RGB_565)
}

fun overview(): Bitmap {
    val s = Px(WORLD_W / 12, WORLD_H / 12)
    for (y in 0 until s.h) for (x in 0 until s.w) {
        val wx = x * 12.0
        val wy = y * 12.0
        s.rect(x, y, paintGround(wx, wy, true, COAST.signed(wx, wy), beach(wx, wy), POND.signed(wx, wy)))
    }
    return s.bmp(Bitmap.Config.RGB_565)
}

fun makeChunk(cx: Int, cy: Int): Chunk {
    val ox = cx * CHUNK
    val oy = cy * CHUNK
    val n = CHUNK / 4 + 2
    fun grid(f: (Double, Double) -> Double) = DoubleArray(n * n) { f(ox + (it % n) * 4.0, oy + (it / n) * 4.0) }
    val coast = grid { x, y -> COAST.signed(x, y) }
    if (coast.all { it < -170 }) return Chunk(deepSea, emptyList(), emptyList())
    val sand = grid { x, y -> beach(x, y) }
    val pond = grid { x, y -> POND.signed(x, y) }
    fun at(g: DoubleArray, x: Int, y: Int): Double {
        val i = y / 4 * n + x / 4
        val fx = x % 4 / 4.0
        val top = g[i] + (g[i + 1] - g[i]) * fx
        val bot = g[i + n] + (g[i + n + 1] - g[i + n]) * fx
        return top + (bot - top) * (y % 4) / 4.0
    }
    val rows = CHUNK + 2 * LIFT
    val half = CHUNK / 2
    val lv = IntArray(half * (rows / 2)) { level(ox + it % half * 2.0, oy + it / half * 2.0) }
    val base = Px(CHUNK, CHUNK)
    val foam = List(2) { ArrayList<Float>() }
    for (y in 0 until CHUNK) for (x in 0 until CHUNK) {
        var h = 2 * LIFT
        while (h > 0 && lv[(y + h) / 2 * half + x / 2] < (h + LIFT - 1) / LIFT) h--
        val wx = ox + x + 0.5
        val wy = oy + y + 0.5
        if (h % LIFT != 0) {
            base.rect(x, y, EARTH[if (h % LIFT > LIFT - 3) 0 else if (noise(wx / 5, wy / 2) > 0.55) 2 else 1])
            continue
        }
        val c = at(coast, x, y)
        base.rect(x, y, paintGround(wx, wy + h, h == 0, c, at(sand, x, y), at(pond, x, y)))
        if (h == 0) {
            val phase = if (c > -3 && c < 0) 0 else if (c > -9 && c < -6) 1 else -1
            if (phase >= 0) {
                foam[phase].add(x + 0.5f)
                foam[phase].add(y + 0.5f)
            }
        }
    }
    val tufts = ArrayList<Pair<Int, Int>>()
    for (y in 6 until CHUNK step 7) for (x in 4 until CHUNK - 4 step 9) {
        val k = hash(ox + x, oy + y)
        val c = base.d[y * CHUNK + x]
        if (k < 0.7 || (c != GRASS[2] && c != GRASS[3])) continue
        if (k > 0.93) tufts.add(ox + x to oy + y)
        else for (i in -2..2 step 2) base.rect(x + i, y - 2, GRASS[if (i == 0) 4 else 1], 1, 3)
    }
    return Chunk(base.bmp(Bitmap.Config.RGB_565), foam.map { it.toFloatArray() }, tufts)
}
