package com.shimaniwa.game

import kotlin.math.*
import kotlin.random.Random

data class Petak(val u: Int, val v: Int) {
    val x get() = isoX(u + 0.5, v + 0.5).toDouble()
    val y get() = isoY(u + 0.5, v + 0.5).toDouble()
}

class Objek(val type: Int, val u: Int, val v: Int, val w: Int, val h: Int) {
    val origin = Petak(u, v)
    fun edge(): List<Petak> = (0 until w).flatMap { listOf(Petak(u + it, v - 1), Petak(u + it, v + h)) } +
        (0 until h).flatMap { listOf(Petak(u - 1, v + it), Petak(u + w, v + it)) }
}

class Warga(val kind: String, val home: Petak) {
    var x = 0.0
    var y = 0.0
    var dir = 0
    var face = 4
    var inside = true
    var moving = false
    var route = emptyList<Petak>()
    var next = 0
    var turn = 0
    var until = -1.0
    val lift get() = level(x, y) * LIFT

    fun greet(t: Double) {
        moving = false
        face = 4
        until = t + 3
    }
}

// Penduduk berasal dari rumah (2 orang) dan kuil (1), dan hanya berjalan di jalan atau jembatan
class Desa {
    val warga = ArrayList<Warga>()
    var lonely = emptyList<Objek>()
    private var roads = emptySet<Petak>()
    private var doors = emptyMap<Petak, List<Petak>>()
    private var places = emptyList<Objek>()

    fun update(all: List<Objek>) {
        roads = all.filter { it.type in 8..11 }
            .flatMap { o -> (0 until o.w).flatMap { i -> (0 until o.h).map { Petak(o.u + i, o.v + it) } } }.toSet()
        places = all.filter { it.type == 1 || it.type == 6 || it.type in 13..15 || it.type in 19..30 || it.type in 35..38 }
        doors = places.associate { p -> p.origin to p.edge().filter { it in roads } }
        val homes = places.filter { it.type == 6 || it.type == 1 }
        val works = mapOf(25 to "pemerah", 27 to "pembuat_roti", 30 to "tukang_pos", 35 to "pedagang", 36 to "pemilik_penginapan")
        lonely = homes.filter { doors[it.origin].isNullOrEmpty() }
        val wanted = ArrayList<Pair<String, Petak>>()
        var houses = 0
        for (p in homes - lonely.toSet()) {
            if (p.type == 1) wanted.add((if ((p.u + p.v) % 2 == 0) "biksu" else "miko") to p.origin)
            else {
                val kinds = listOf("petani", "gadis", "anak", "nelayan", "kakek", "tukang", "ahli_teh", "pelukis", "penjaga")
                wanted.add(kinds[(houses * 2) % kinds.size] to p.origin)
                wanted.add(kinds[(houses * 2 + 1) % kinds.size] to p.origin)
                if (houses % 2 == 0) wanted.add("kucing" to p.origin)
                houses++
            }
        }
        for (p in places) works[p.type]?.let { if (!doors[p.origin].isNullOrEmpty()) wanted.add(it to p.origin) }
        val old = warga.toMutableList()
        warga.clear()
        for ((kind, home) in wanted.take(40)) {
            val i = old.indexOfFirst { it.kind == kind && it.home == home }
            val w = if (i >= 0) old.removeAt(i) else Warga(kind, home)
            if (!w.inside && w.route.any { it !in roads }) {
                w.inside = true
                w.until = -1.0
            }
            warga.add(w)
        }
    }

    // BFS di jaringan jalan; tidak bisa naik atau turun tebing
    private fun search(from: Petak): Map<Petak, Petak> {
        val parent = linkedMapOf(from to from)
        val queue = ArrayDeque(listOf(from))
        while (queue.isNotEmpty() && parent.size < 600) {
            val c = queue.removeFirst()
            for (n in listOf(Petak(c.u + 1, c.v), Petak(c.u - 1, c.v), Petak(c.u, c.v + 1), Petak(c.u, c.v - 1))) {
                if (n in roads && n !in parent && level(n.x, n.y) == level(c.x, c.y)) {
                    parent[n] = c
                    queue.add(n)
                }
            }
        }
        return parent
    }

    private fun leave(w: Warga) {
        val start = doors[w.home]?.randomOrNull() ?: return
        val parent = search(start)
        val targets = places.filter { it.origin != w.home }.flatMap { doors[it.origin].orEmpty() }.filter { it in parent }
        var goal = targets.randomOrNull() ?: parent.keys.random()
        val path = ArrayList<Petak>()
        while (goal != start) {
            path.add(goal)
            goal = parent.getValue(goal)
        }
        path.add(start)
        path.reverse()
        w.route = path + path.asReversed().drop(1)
        w.turn = path.size
        w.next = 1
        w.x = start.x
        w.y = start.y
        w.inside = false
    }

    fun step(t: Double, dt: Double) {
        for (w in warga) {
            if (w.until < 0) w.until = t + Random.nextDouble() * 6
            if (t < w.until) continue
            if (w.inside) {
                leave(w)
                continue
            }
            val target = w.route.getOrNull(w.next)
            if (target == null) {
                w.inside = true
                w.moving = false
                w.until = t + 4 + Random.nextDouble() * 8
                continue
            }
            val dx = target.x - w.x
            val dy = target.y - w.y
            val distance = hypot(dx, dy)
            val move = 16 * dt
            w.moving = true
            if (distance > 0.01) w.dir = if (dy >= 0) (if (dx >= 0) 0 else 1) else (if (dx < 0) 2 else 3)
            if (distance <= move) {
                w.x = target.x
                w.y = target.y
                w.next++
                if (w.next == w.turn) {
                    w.moving = false
                    w.face = Random.nextInt(4, 8)
                    w.until = t + 2 + Random.nextDouble() * 3
                }
            } else {
                w.x += dx / distance * move
                w.y += dy / distance * move
            }
        }
    }
}
