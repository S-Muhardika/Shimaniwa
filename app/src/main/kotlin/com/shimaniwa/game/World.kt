package com.shimaniwa.game

import android.graphics.Bitmap
import kotlin.math.*

const val S = 2.6
const val WORLD_W = 3882
const val WORLD_H = 1664
const val LIFT = 14
const val CHUNK = 256

private fun pts(s: String) = s.split(" ").map {
    val (x, y) = it.split(",")
    doubleArrayOf(x.toInt() * S, y.toInt() * S)
}

class Shape(s: String) {
    val p = pts(s)
    val x0 = p.minOf { it[0] }
    val x1 = p.maxOf { it[0] }
    val y0 = p.minOf { it[1] }
    val y1 = p.maxOf { it[1] }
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
    fun dist(x: Double, y: Double, closed: Boolean): Double {
        var best = 1e12
        for (i in 0 until if (closed) p.size else p.size - 1) {
            val a = p[i]
            val b = p[(i + 1) % p.size]
            val dx = b[0] - a[0]
            val dy = b[1] - a[1]
            val t = (((x - a[0]) * dx + (y - a[1]) * dy) / (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
            val ex = x - a[0] - t * dx
            val ey = y - a[1] - t * dy
            best = min(best, ex * ex + ey * ey)
        }
        return sqrt(best)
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
private val RIVERS = listOf(
    "662,102 620,140 590,175 590,215 535,245 545,275 440,295 400,320 340,345 260,355 185,368",
    "690,150 690,175 740,190 800,205 880,220 980,232 1050,240 1140,250 1170,280 1285,290",
    "600,390 605,425 560,460 545,500",
    "670,380 740,400 800,400 820,440 850,480 940,525"
).map { Shape(it) }
private val POND = Shape("570,372 590,355 630,350 668,362 672,378 640,394 600,394 575,385")
private val PATHS = listOf(
    "955,110 945,145 1000,190 985,232 940,290 900,325 950,380 1045,395",
    "420,300 435,350 450,385 375,400",
    "450,385 470,420 600,425 700,420 790,398",
    "200,255 300,250 420,258"
).map { Shape(it) }

fun level(x: Double, y: Double): Int {
    val a = x + (noise(x / 40, y / 40) - 0.5) * 22
    val b = y + (noise(x / 40 + 7, y / 40) - 0.5) * 22
    var n = 0
    for (h in HILLS) if (h.inside(a, b)) n++
    return min(n, 2)
}

private fun coast(x: Double, y: Double) = (if (COAST.inside(x, y)) 1 else -1) * COAST.dist(x, y, true)
private fun water(x: Double, y: Double) =
    if (POND.inside(x, y)) 0.0 else min(POND.dist(x, y, true), RIVERS.minOf { it.dist(x, y, false) })

fun isoX(u: Double, v: Double) = ((u - v) * 16).roundToInt()
fun isoY(u: Double, v: Double) = ((u + v) * 8).roundToInt()

fun fits(u: Int, v: Int, n: Int, wet: Boolean = false): Boolean {
    if (wet) {
        val x = isoX(u + n / 2.0, v + n / 2.0).toDouble()
        val y = isoY(u + n / 2.0, v + n / 2.0).toDouble()
        return water(x, y) < 10 && coast(x, y) > 0
    }
    var first = -1
    for (i in 0 until n) for (j in 0 until n) {
        val x = isoX(u + i + 0.5, v + j + 0.5).toDouble()
        val y = isoY(u + i + 0.5, v + j + 0.5).toDouble()
        val l = level(x, y)
        if (first < 0) first = l
        if (l != first || coast(x, y) < 12 || water(x, y) < 14) return false
    }
    return true
}

class Chunk(val base: Bitmap, val foam: List<FloatArray>, val tufts: List<Pair<Int, Int>>)

private val deepSea by lazy {
    val s = Px(CHUNK, CHUNK)
    for (y in 0 until CHUNK) for (x in 0 until CHUNK) s.rect(x, y, WATER[if (noise(x / 9.0, y / 2.0) > 0.8) 1 else 0])
    s.bmp(Bitmap.Config.RGB_565)
}

fun overview(): Bitmap {
    val s = Px(WORLD_W / 8, WORLD_H / 8)
    for (y in 0 until s.h) for (x in 0 until s.w) {
        val c = coast(x * 8.0, y * 8.0)
        s.rect(x, y, if (c < -130) WATER[0] else if (c < -60) WATER[1] else if (c < 0) WATER[2]
            else if (c < 30) SAND[2] else GRASS[2 + level(x * 8.0, y * 8.0) % 2])
    }
    return s.bmp(Bitmap.Config.RGB_565)
}

private class Field(private val ox: Int, private val oy: Int) {
    private val n = CHUNK / 4 + 2
    private fun grid(f: (Double, Double) -> Double) = DoubleArray(n * n) { f(ox + (it % n) * 4.0, oy + (it / n) * 4.0) }
    private val cg = grid(::coast)
    private val wg = grid(::water)
    private val pg = grid { x, y -> PATHS.minOf { it.dist(x, y, false) } }
    val deep = cg.all { it < -170 }
    private val rows = CHUNK + 2 * LIFT
    private val hilly = HILLS.any {
        it.x1 > ox - 20 && it.x0 < ox + CHUNK + 20 && it.y1 > oy - 20 && it.y0 < oy + rows + 20
    }
    private val lv = if (deep || !hilly) null else IntArray(CHUNK / 2 * (rows / 2)) {
        level(ox + (it % (CHUNK / 2)) * 2.0, oy + (it / (CHUNK / 2)) * 2.0)
    }
    val foam = List(2) { ArrayList<Float>() }

    private fun at(g: DoubleArray, x: Int, y: Int): Double {
        val i = y / 4 * n + x / 4
        val fx = x % 4 / 4.0
        val top = g[i] + (g[i + 1] - g[i]) * fx
        val bot = g[i + n] + (g[i + n + 1] - g[i + n]) * fx
        return top + (bot - top) * (y % 4) / 4.0
    }

    fun color(x: Int, y: Int): Int {
        val wx = ox + x
        val wy = oy + y
        var h = 0
        if (lv != null) {
            h = 2 * LIFT
            while (h > 0 && lv[(y + h) / 2 * (CHUNK / 2) + x / 2] < (h + LIFT - 1) / LIFT) h--
        }
        if (h % LIFT != 0) return EARTH[if (h % LIFT > LIFT - 3) 0 else if (noise(wx / 5.0, wy / 2.0) > 0.55) 2 else 1]
        var c = at(cg, x, y)
        if (c < 60) c += (noise(wx / 23.0, wy / 17.0) - 0.5) * 18
        if (h == 0 && c < 0) {
            val px = x + 0.5f
            val py = y + 0.5f
            if (c > -3) { foam[0].add(px); foam[0].add(py) }
            if (c > -9 && c < -6) { foam[1].add(px); foam[1].add(py) }
            val d = -c + (bayer(x, y) - 0.5) * 10
            val band = if (d < 24) 3 else if (d < 60) 2 else if (d < 130) 1 else 0
            return WATER[if (noise(wx / 9.0, wy / 2.0) > 0.8) min(band + 1, 3) else band]
        }
        if (h == 0 && c < 30) return SAND[if (c < 4) 1 else if (noise(wx / 7.0, wy / 4.0) > 0.65) 3 else 2]
        var r = at(wg, x, y)
        if (r < 20) r += (noise(wx / 11.0, wy / 11.0) - 0.5) * 5
        if (h == 0 && r < 9) return WATER[if (r < 6) 2 else 4]
        if (at(pg, x, y) < 4) return SAND[if (hash(wx, wy) > 0.8) 1 else 2]
        if (hash(wx shr 1, wy) > 0.992) return GRASS[4]
        return GRASS[if (noise(wx / 37.0, wy / 23.0) + (bayer(x, y) - 0.5) * 0.08 > 0.56) 3 else 2]
    }
}

fun makeChunk(cx: Int, cy: Int): Chunk {
    val ox = cx * CHUNK
    val oy = cy * CHUNK
    val field = Field(ox, oy)
    if (field.deep) return Chunk(deepSea, emptyList(), emptyList())
    val base = Px(CHUNK, CHUNK)
    for (y in 0 until CHUNK) for (x in 0 until CHUNK) base.rect(x, y, field.color(x, y))
    val tufts = ArrayList<Pair<Int, Int>>()
    for (y in 6 until CHUNK step 7) for (x in 4 until CHUNK - 4 step 9) {
        val k = hash(ox + x, oy + y)
        val c = base.d[y * CHUNK + x]
        if (k < 0.7 || (c != GRASS[2] && c != GRASS[3])) continue
        if (k > 0.93) tufts.add(ox + x to oy + y)
        else for (i in -2..2 step 2) base.rect(x + i, y - 2, GRASS[if (i == 0) 4 else 1], 1, 3)
    }
    return Chunk(base.bmp(Bitmap.Config.RGB_565), field.foam.map { it.toFloatArray() }, tufts)
}
