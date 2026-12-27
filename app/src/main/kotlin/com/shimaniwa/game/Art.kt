package com.shimaniwa.game

import android.graphics.Bitmap
import kotlin.math.*

fun ramp(vararg c: Long) = IntArray(c.size) { (0xFF000000L or c[it]).toInt() }
val GRASS = ramp(0x27554a, 0x357047, 0x4d8c45, 0x74a84a, 0xa6c35a)
val SAND = ramp(0xa9786a, 0xc99b72, 0xe3c185, 0xf2dda0)
val WATER = ramp(0x1e4668, 0x24667f, 0x2d8c93, 0x4fbcae, 0xbdeee0)
val EARTH = ramp(0x3d2a45, 0x5c3d45, 0x80564a, 0xa8754f)
val PINK = ramp(0x8a3f6b, 0xbf5f86, 0xe487a3, 0xf6b4c0, 0xffe0dc)
val BARK = ramp(0x2f2038, 0x4d3040, 0x6f4745, 0x946650)
val RED = ramp(0x5a1f45, 0x94293f, 0xc9433c, 0xee7550)
val ROOF = ramp(0x232844, 0x353f60, 0x4c5c7a, 0x748b98)
val WALL = ramp(0x9c8a9a, 0xcfc0b4, 0xefe4cc, 0xfff6dd)

fun hash(x: Int, y: Int): Double {
    var h = x * 374761393 + y * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    return ((h xor (h ushr 16)) and 0x7fffffff) / 2147483647.0
}

fun noise(x: Double, y: Double, period: Int = 0): Double {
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

val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
fun bayer(x: Int, y: Int) = BAYER[(y and 3) * 4 + (x and 3)] / 16.0

class Px(val w: Int, val h: Int) {
    val d = IntArray(w * h)
    fun rect(x: Int, y: Int, c: Int, rw: Int = 1, rh: Int = 1) {
        for (j in max(y, 0) until min(y + rh, h))
            for (i in max(x, 0) until min(x + rw, w)) d[j * w + i] = c
    }
    fun solid(x: Int, y: Int) = d[y * w + x] != 0
    fun bmp(config: Bitmap.Config = Bitmap.Config.ARGB_8888): Bitmap = Bitmap.createBitmap(d, w, h, config)
        .also { it.density = Bitmap.DENSITY_NONE }
}
