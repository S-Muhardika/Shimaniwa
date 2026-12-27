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

fun shadow(s: Px, cx: Int, cy: Int, rx: Int, ry: Int) {
    for (y in -ry..ry) for (x in -rx..rx) {
        val inside = (x.toDouble() / rx).pow(2) + (y.toDouble() / ry).pow(2) < 1
        if (inside && ((x + y) and 1) != 0) s.rect(cx + x, cy + y, GRASS[0])
    }
}

fun sakura(frame: Int): Bitmap {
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

fun shrine(): Bitmap {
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

fun tuft(frame: Int): Bitmap {
    val s = Px(7, 6)
    intArrayOf(1, 3, 5).forEachIndexed { i, x ->
        s.rect(x, 3, GRASS[1], 1, 3)
        s.rect(x + frame - 1, if (i == 1) 1 else 2, GRASS[4], 1, 2)
    }
    return s.bmp()
}

fun torii(): Bitmap {
    val s = Px(40, 40)
    shadow(s, 22, 36, 16, 3)
    s.rect(9, 9, RED[2], 3, 28)
    s.rect(28, 9, RED[1], 3, 28)
    s.rect(3, 6, RED[3], 34, 3)
    s.rect(2, 3, ROOF[0], 36, 3)
    s.rect(7, 15, RED[2], 26, 3)
    return s.bmp()
}

fun lantern(): Bitmap {
    val s = Px(16, 24)
    shadow(s, 9, 21, 7, 2)
    s.rect(4, 20, WALL[0], 8, 3)
    s.rect(6, 13, WALL[1], 4, 7)
    s.rect(4, 8, WALL[1], 8, 5)
    s.rect(6, 9, SAND[3], 4, 3)
    s.rect(2, 5, ROOF[2], 12, 3)
    s.rect(6, 2, ROOF[3], 4, 3)
    return s.bmp()
}


fun pine(f: Int): Bitmap {
    val s = Px(40, 60)
    shadow(s, 24, 55, 13, 4)
    s.rect(18, 42, BARK[1], 4, 13)
    for (tier in 0..3) for (k in 0..13) {
        val w = k * (8 + tier * 3) / 13
        val x = 20 + if (tier < 2) f else 0
        val y = 6 + tier * 10 + k
        s.rect(x - w, y, GRASS[1], w)
        s.rect(x, y, GRASS[0], w)
        if (k % 4 == 0) s.rect(x - w, y, GRASS[2], w / 2)
    }
    return s.bmp()
}

fun bamboo(f: Int): Bitmap {
    val s = Px(32, 48)
    shadow(s, 18, 44, 11, 3)
    intArrayOf(10, 2, 8, 4, 14).forEachIndexed { i, top ->
        val x = 6 + i * 5
        for (y in top until 44) s.rect(x + if (y < 24) f else 0, y, GRASS[if ((y + i * 3) % 9 == 0) 4 else 2], 2)
        s.rect(x + f - 2, top, GRASS[4], 6, 2)
        s.rect(x + f - 3, top + 5, GRASS[3], 4)
        s.rect(x + f + 2, top + 10, GRASS[3], 4)
    }
    return s.bmp()
}

fun house(): Bitmap {
    val s = Px(80, 80)
    shadow(s, 48, 64, 31, 12)
    for (i in 0 until 30) {
        val y = 72 - (i shr 1)
        s.rect(39 - i, y - 18, WALL[3], 1, 18)
        s.rect(40 + i, y - 18, WALL[1], 1, 18)
        if (i in 9..18) s.rect(39 - i, y - 13, SAND[3], 1, 7)
        if (i in 10..16) s.rect(40 + i, y - 12, BARK[1], 1, 12)
    }
    for (k in 0..19) {
        val w = (36 * (1 - k / 22.0)).roundToInt()
        val y = 56 - k - (36 - w) / 2
        for (i in 0 until w) {
            s.rect(39 - i, y - (i shr 1) - 2, RED[if (k % 4 == 0) 1 else 2], 1, 3)
            s.rect(40 + i, y - (i shr 1) - 2, RED[if (k % 4 == 0) 0 else 1], 1, 3)
        }
    }
    return s.bmp()
}

fun rock(): Bitmap {
    val s = Px(24, 16)
    shadow(s, 14, 12, 10, 3)
    for (y in -5..5) for (x in -9..9) if (x * x / 81.0 + y * y / 25.0 < 1)
        s.rect(11 + x, 8 + y, ROOF[if (x + y * 2 < -5) 3 else if (x + y * 2 < 4) 2 else 1])
    return s.bmp()
}

fun bridge(): Bitmap {
    val s = Px(80, 60)
    fun plot(a: Double, b: Double, up: Int, c: Int, h: Int) {
        val arch = (4 * (1 - a * a)).roundToInt()
        s.rect(40 + ((a - b) * 16).roundToInt(), 34 + ((a + b) * 8).roundToInt() - arch - up, c, 1, h)
    }
    val length = (-40..40).map { it / 40.0 }
    fun rail(b: Double) {
        for (a in length) plot(a, b, 7, RED[2], 2)
        for (a in listOf(-0.95, 0.0, 0.9)) {
            plot(a, b, 9, RED[3], 10)
            plot(a + 0.06, b, 9, RED[1], 10)
        }
    }
    rail(-0.5)
    for (a in length) for (k in -10..10) plot(a, k / 20.0, 0, BARK[if ((a * 5 + 10).toInt() % 2 == 0) 3 else 2], 2)
    for (a in length) plot(a, 0.5, -2, BARK[0], 3)
    rail(0.5)
    return s.bmp()
}

// 0 = setapak, 1 = jalan tanah, 2 = aspal
fun road(kind: Int): Bitmap {
    val s = Px(32, 16)
    for (y in 0 until 16) {
        val half = if (y < 8) 2 * (y + 1) else 2 * (16 - y)
        for (x in 16 - half until 16 + half) {
            if (kind == 1) s.rect(x, y, SAND[if (hash(x, y) > 0.85) 0 else 1])
            else if (kind == 2) s.rect(x, y, ROOF[if (hash(x, y) > 0.9) 1 else 0])
            else if (hypot((x - 11) / 2.0, y - 6.0) < 3 || hypot((x - 21) / 2.0, y - 10.0) < 3)
                s.rect(x, y, ROOF[if (y == 4 || y == 8) 3 else 2])
        }
    }
    if (kind == 2) for (i in 0..5) s.rect(10 + i * 2, 5 + i, SAND[3], 2, 1)
    return s.bmp()
}

fun boulder(): Bitmap {
    val s = Px(64, 48)
    shadow(s, 36, 37, 27, 9)
    fun stone(cx: Int, cy: Int, rx: Int, ry: Int) {
        for (y in -ry..ry) for (x in -rx..rx) {
            val d = x.toDouble() * x / (rx * rx) + y.toDouble() * y / (ry * ry) + noise((cx + x) / 5.0, (cy + y) / 5.0) * 0.3
            if (d > 1.1) continue
            val l = -0.5 * x / rx - 0.8 * y / ry
            s.rect(cx + x, cy + y, if (d > 0.92) ROOF[0] else if (l > 0.55) WALL[0] else ROOF[if (l > 0.1) 3 else if (l > -0.4) 2 else 1])
        }
    }
    stone(39, 23, 17, 15)
    stone(19, 30, 13, 11)
    stone(46, 35, 10, 8)
    return s.bmp()
}

// Gambar pembuka: langit fajar, laut, dan pulau kecil
fun splashArt(): Bitmap {
    val s = Px(320, 180)
    for (y in 0 until 180) for (x in 0 until 320) {
        val t = y / 105.0 + (bayer(x, y) - 0.5) * 0.18
        var c = if (y >= 105) WATER[if (noise(x / 9.0, y / 2.0) > 0.75) 3 else if (y < 130) 2 else 1]
        else if (t < 0.3) ROOF[2] else if (t < 0.55) PINK[1] else if (t < 0.75) PINK[2] else if (t < 0.9) PINK[3] else SAND[3]
        if (y < 105 && hypot(x - 242.0, y - 84.0) < 17) c = SAND[3]
        fun oval(cy: Int, rx: Int, ry: Int) = hypot((x - 160.0) / rx, (y - cy.toDouble()) / ry) < 1
        if (oval(142, 104, 20)) c = SAND[2]
        if (oval(137, 90, 17)) c = EARTH[1]
        if (oval(128, 90, 17)) c = GRASS[if (noise(x / 14.0, y / 7.0) > 0.55) 3 else 2]
        s.rect(x, y, c)
    }
    fun blit(b: Bitmap, ox: Int, oy: Int) {
        for (y in 0 until b.height) for (x in 0 until b.width) {
            val c = b.getPixel(x, y)
            if (c ushr 24 == 255) s.rect(ox + x, oy + y, c)
        }
    }
    blit(pine(1), 204, 74)
    blit(sakura(1), 80, 60)
    blit(torii(), 156, 96)
    blit(lantern(), 196, 112)
    return s.bmp()
}
