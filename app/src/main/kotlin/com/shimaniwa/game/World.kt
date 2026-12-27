package com.shimaniwa.game

import android.graphics.Bitmap
import kotlin.math.*

const val WORLD_W = 3882
const val WORLD_H = 1664
const val LIFT = 14
const val CHUNK = 256
const val U0 = 112
const val V0 = -8

// Semua bentuk peta berupa persegi di ruang grid (a, b), jadi tepinya selalu lurus
private class Area(val a0: Int, val b0: Int, val a1: Int, val b1: Int) {
    fun has(a: Double, b: Double) = a >= a0 && a < a1 && b >= b0 && b < b1
    fun far(a: Double, b: Double) = maxOf(a0 - a, a - a1, b0 - b, b - b1)
}

private val LAND = listOf(
    Area(-30, -30, 30, 30), Area(-8, -46, 42, 4), Area(10, -54, 54, -18), Area(-46, -8, 4, 42),
    Area(-54, 16, -16, 54), Area(24, -20, 40, 12), Area(-38, -36, -20, -12)
)
private val HILLS = listOf(
    Area(-44, 22, -22, 46), Area(-39, 28, -28, 40), Area(18, -42, 40, -20), Area(24, -37, 34, -27),
    Area(6, 6, 26, 26), Area(11, 11, 20, 20), Area(-26, -28, -10, -12)
)
private val WATERS = listOf(Area(-8, -4, 6, 10), Area(-2, -60, 0, -4), Area(-60, 2, -8, 4), Area(6, 2, 60, 4))

private fun land(a: Double, b: Double) = LAND.any { it.has(a, b) }
private fun water(a: Double, b: Double) = WATERS.any { it.has(a, b) } && land(a, b)
private fun inland(a: Double, b: Double, r: Double) =
    land(a - r, b - r) && land(a + r, b - r) && land(a - r, b + r) && land(a + r, b + r) &&
        land(a - r, b) && land(a + r, b) && land(a, b - r) && land(a, b + r)
private fun ta(x: Double, y: Double) = (x / 16 + y / 8) / 2 - U0
private fun tb(x: Double, y: Double) = (y / 8 - x / 16) / 2 - V0

fun level(x: Double, y: Double): Int {
    val a = ta(x, y)
    val b = tb(x, y)
    return min(HILLS.count { it.has(a, b) }, 2)
}

fun isoX(u: Double, v: Double) = ((u - v) * 16).roundToInt()
fun isoY(u: Double, v: Double) = ((u + v) * 8).roundToInt()

fun fits(u: Int, v: Int, n: Int, wet: Boolean = false): Boolean {
    if (wet) return water(u - U0 + n / 2.0, v - V0 + n / 2.0)
    var first = -1
    for (i in 0 until n) for (j in 0 until n) {
        val a = u - U0 + i + 0.5
        val b = v - V0 + j + 0.5
        val l = min(HILLS.count { it.has(a, b) }, 2)
        if (first < 0) first = l
        if (l != first || !land(a, b) || water(a, b)) return false
    }
    return true
}

private fun ground(x: Double, y: Double): Int {
    val a = ta(x, y)
    val b = tb(x, y)
    if (!land(a, b)) {
        val d = LAND.minOf { it.far(a, b) }
        val band = if (d < 1.2) 3 else if (d < 3) 2 else if (d < 7) 1 else 0
        val wave = noise(x / 9, y / 2) > 0.8
        return WATER[if (wave) min(band + 1, 3) else band]
    }
    if (level(x, y) == 0 && !inland(a, b, 1.6)) return SAND[if (!inland(a, b, 0.25)) 1 else if (noise(x / 7, y / 4) > 0.65) 3 else 2]
    if (water(a, b)) {
        val deep = water(a - 0.25, b) && water(a + 0.25, b) && water(a, b - 0.25) && water(a, b + 0.25)
        return if (!deep) SAND[0] else WATER[if (noise(x / 9, y / 2) > 0.75) 3 else 2]
    }
    if (hash(x.toInt() shr 1, y.toInt()) > 0.992) return GRASS[4]
    return GRASS[if (noise(x / 37, y / 23) + (bayer(x.toInt(), y.toInt()) - 0.5) * 0.08 > 0.56) 3 else 2]
}

class Chunk(val base: Bitmap, val foam: List<FloatArray>, val tufts: List<Pair<Int, Int>>)

private val deepSea by lazy {
    val s = Px(CHUNK, CHUNK)
    for (y in 0 until CHUNK) for (x in 0 until CHUNK) s.rect(x, y, WATER[if (noise(x / 9.0, y / 2.0) > 0.8) 1 else 0])
    s.bmp(Bitmap.Config.RGB_565)
}

fun overview(): Bitmap {
    val s = Px(WORLD_W / 8, WORLD_H / 8)
    for (y in 0 until s.h) for (x in 0 until s.w) s.rect(x, y, ground(x * 8.0, y * 8.0))
    return s.bmp(Bitmap.Config.RGB_565)
}

fun makeChunk(cx: Int, cy: Int): Chunk {
    val ox = cx * CHUNK
    val oy = cy * CHUNK
    val open = (0..8).all { i ->
        (0..8).all { j ->
            val a = ta(ox + i * 32.0, oy + j * 32.0)
            val b = tb(ox + i * 32.0, oy + j * 32.0)
            LAND.minOf { it.far(a, b) } > 9
        }
    }
    if (open) return Chunk(deepSea, emptyList(), emptyList())
    val rows = CHUNK + 2 * LIFT
    val lv = IntArray(CHUNK * rows) { level(ox + it % CHUNK + 0.5, oy + it / CHUNK + 0.5) }
    val base = Px(CHUNK, CHUNK)
    val foam = List(2) { ArrayList<Float>() }
    for (y in 0 until CHUNK) for (x in 0 until CHUNK) {
        var h = 2 * LIFT
        while (h > 0 && lv[(y + h) * CHUNK + x] < (h + LIFT - 1) / LIFT) h--
        val wx = ox + x + 0.5
        val wy = oy + y + 0.5
        if (h % LIFT != 0) {
            base.rect(x, y, EARTH[if (h % LIFT > LIFT - 3) 0 else if (noise(wx / 5, wy / 2) > 0.55) 2 else 1])
            continue
        }
        base.rect(x, y, ground(wx, wy + h))
        if (h == 0) {
            val d = LAND.minOf { it.far(ta(wx, wy), tb(wx, wy)) }
            val phase = if (d >= 0 && d < 0.14) 0 else if (d > 0.35 && d < 0.5) 1 else -1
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
