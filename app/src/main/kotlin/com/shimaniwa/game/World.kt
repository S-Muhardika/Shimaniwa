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
private val POND = Shape("555,372 575,350 620,340 668,352 695,375 665,398 615,405 570,392")
// Saluran air lurus mengikuti sumbu grid
private val CHANNELS = listOf(Area(-4, -160, -2, 29), Area(-160, 31, -7, 33), Area(4, 31, 105, 33))
// Pantai lebar: x, y, radius
private val BEACHES = listOf(doubleArrayOf(760 * S, 560 * S, 620.0), doubleArrayOf(1340 * S, 440 * S, 570.0))

private fun beach(x: Double, y: Double) = 28.0 + BEACHES.sumOf { max(0.0, 1 - hypot(x - it[0], y - it[1]) / it[2]) * 220 }
private fun channel(a: Double, b: Double) = CHANNELS.any { it.has(a, b) }
private fun ta(x: Double, y: Double) = (x / 16 + y / 8) / 2 - U0
private fun tb(x: Double, y: Double) = (y / 8 - x / 16) / 2 - V0

// Pulau datar
@Suppress("UNUSED_PARAMETER")
fun level(x: Double, y: Double) = 0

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

private fun rgb(v: Long) = (0xFF000000L or v).toInt()
private fun mix(a: Int, b: Int, t: Double): Int {
    if (t <= 0) return a
    if (t >= 1) return b
    val k = (t * 256).toInt()
    fun part(s: Int) = (((a shr s and 255) * (256 - k) + (b shr s and 255) * k) shr 8) shl s
    return (0xFF shl 24) or part(16) or part(8) or part(0)
}
// butiran halus supaya gradasi RGB_565 tidak bergaris
private fun grain(c: Int, x: Int, y: Int): Int {
    val d = (hash(x, y) * 14).toInt() - 7
    fun part(s: Int) = (((c shr s and 255) + d).coerceIn(0, 255) and 0xF0 or 8) shl s
    return (0xFF shl 24) or part(16) or part(8) or part(0)
}
private val SHALLOW = rgb(0x6fd6c8)
private val MIDSEA = rgb(0x35a3ae)
private val DEEP = rgb(0x256c92)
private val LIGHT = rgb(0xc8f4ea)
private val GRASS_A = rgb(0x78b350)
private val GRASS_B = rgb(0x93c562)
private val GRASS_C = rgb(0x63a04c)
private val GRASS_D = rgb(0xabd474)
private val SAND_A = rgb(0xedd39c)
private val SAND_B = rgb(0xf8e7bd)
private val WET = rgb(0xcdae7c)

private fun sea(x: Double, y: Double, d: Double): Int {
    val c = mix(mix(SHALLOW, MIDSEA, d / 100), DEEP, (d - 90) / 230)
    val glint = noise(x / 16 + noise(x / 50, y / 30) * 2, y / 5)
    return mix(c, LIGHT, (glint - 0.74) * 1.1)
}

private fun paintGround(x: Double, y: Double, coast: Double, sand: Double, pond: Double): Int {
    val ix = x.toInt()
    val iy = y.toInt()
    val c = coast + (noise(x / 23, y / 17) - 0.5) * 18
    if (c <= -3) return grain(sea(x, y, -c), ix, iy)
    val tone = noise(x / 90, y / 70) * 0.6 + noise(x / 23, y / 19) * 0.28 + noise(x / 6, y / 5) * 0.12
    var grass = mix(GRASS_A, GRASS_B, (tone - 0.35) * 3)
    grass = mix(grass, GRASS_C, (noise(x / 45 + 9, y / 35) - 0.62) * 1.8)
    grass = mix(grass, GRASS_D, (noise(x / 3, y / 4) - 0.72) * 1.6)
    val beachColor = mix(mix(WET, SAND_A, (c - 3) / 12), SAND_B, (tone - 0.45) * 3)
    var out = mix(beachColor, grass, (c - sand + 12) / 24)
    // kolam dan saluran menjadi satu badan air supaya sambungannya menyatu
    val a = ta(x, y)
    val b = tb(x, y)
    val canal = CHANNELS.maxOf { -it.far(a, b) } * 14 + (noise(x / 14, y / 14) - 0.5) * 5
    val lake = pond + (noise(x / 11, y / 11) - 0.5) * 6
    val wet = max(lake, canal) + max(0.0, 14 - abs(lake - canal)) * 0.5
    if (wet > -18) {
        out = mix(out, SAND_A, (wet + 18) / 12)
        out = mix(out, mix(SHALLOW, MIDSEA, wet / 55), (wet + 3) / 7)
    }
    if (c < 3) out = mix(sea(x, y, 0.0), out, (c + 3) / 6)
    return grain(out, ix, iy)
}

class Chunk(val base: Bitmap, val foam: List<FloatArray>, val tufts: List<Pair<Int, Int>>)

private val deepSea by lazy {
    val s = Px(CHUNK, CHUNK)
    for (y in 0 until CHUNK) for (x in 0 until CHUNK) s.rect(x, y, grain(sea(x.toDouble(), y.toDouble(), 400.0), x, y))
    s.bmp(Bitmap.Config.RGB_565)
}

fun overview(): Bitmap {
    val s = Px(WORLD_W / 12, WORLD_H / 12)
    for (y in 0 until s.h) for (x in 0 until s.w) {
        val wx = x * 12.0
        val wy = y * 12.0
        s.rect(x, y, paintGround(wx, wy, COAST.signed(wx, wy), beach(wx, wy), POND.signed(wx, wy)))
    }
    return s.bmp(Bitmap.Config.RGB_565)
}

fun makeChunk(cx: Int, cy: Int): Chunk {
    val ox = cx * CHUNK
    val oy = cy * CHUNK
    val n = CHUNK / 4 + 2
    fun grid(f: (Double, Double) -> Double) = DoubleArray(n * n) { f(ox + (it % n) * 4.0, oy + (it / n) * 4.0) }
    val coast = grid { x, y -> COAST.signed(x, y) }
    if (coast.all { it < -340 }) return Chunk(deepSea, emptyList(), emptyList())
    val sand = grid { x, y -> beach(x, y) }
    val pond = grid { x, y -> POND.signed(x, y) }
    fun at(g: DoubleArray, x: Int, y: Int): Double {
        val i = y / 4 * n + x / 4
        val fx = x % 4 / 4.0
        val top = g[i] + (g[i + 1] - g[i]) * fx
        val bot = g[i + n] + (g[i + n + 1] - g[i + n]) * fx
        return top + (bot - top) * (y % 4) / 4.0
    }
    val base = Px(CHUNK, CHUNK)
    val foam = List(2) { ArrayList<Float>() }
    for (y in 0 until CHUNK) for (x in 0 until CHUNK) {
        val c = at(coast, x, y)
        base.rect(x, y, paintGround(ox + x + 0.5, oy + y + 0.5, c, at(sand, x, y), at(pond, x, y)))
        val phase = if (c > -3 && c < 0) 0 else if (c > -9 && c < -7) 1 else -1
        if (phase >= 0) {
            foam[phase].add(x + 0.5f)
            foam[phase].add(y + 0.5f)
        }
    }
    // rumpun rumput dan bunga kecil
    val petals = intArrayOf(rgb(0xfffaf0), rgb(0xf6b4c0), rgb(0xf7d774))
    for (y in 8 until CHUNK - 4 step 11) for (x in 4 until CHUNK - 8 step 13) {
        val k = hash(ox + x, oy + y)
        val px = x + (hash(oy + y, ox + x) * 9).toInt()
        val a = ta(ox + px.toDouble(), oy + y.toDouble())
        val b = tb(ox + px.toDouble(), oy + y.toDouble())
        if (k < 0.82 || at(coast, x, y) < at(sand, x, y) + 18 || at(pond, x, y) > -18 || CHANNELS.any { it.far(a, b) < 0.7 }) continue
        for (i in 0..2) base.rect(px + i * 2, y - 3 + i % 2, if (i == 1) GRASS_D else GRASS_C, 1, 4)
        if (k > 0.97) base.rect(px + 1, y - 5, petals[(k * 1000).toInt() % 3], 3, 3)
    }
    return Chunk(base.bmp(Bitmap.Config.RGB_565), foam.map { it.toFloatArray() }, emptyList())
}

fun onLand(u: Int, v: Int) = COAST.signed(isoX(u + 0.5, v + 0.5).toDouble(), isoY(u + 0.5, v + 0.5).toDouble()) > 6
