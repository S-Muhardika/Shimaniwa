package com.shimaniwa.game

import android.content.SharedPreferences
import kotlin.math.*
import kotlin.random.Random

class Tanaman(val name: String, val seconds: Int, val cost: Int, val price: Int, val xp: Int, val level: Int, val file: String)

val TANAMAN = listOf(
    Tanaman("Padi", 45, 5, 12, 3, 1, "tanam_padi"),
    Tanaman("Wortel", 150, 12, 32, 7, 2, "tanam_wortel"),
    Tanaman("Stroberi", 480, 30, 95, 16, 4, "tanam_stroberi"),
    Tanaman("Tomat", 90, 8, 20, 5, 2, "tanam_tomat"),
    Tanaman("Jagung", 300, 20, 55, 11, 3, "tanam_jagung"),
    Tanaman("Kubis", 220, 16, 42, 9, 3, "tanam_kubis"),
    Tanaman("Labu", 900, 50, 165, 28, 5, "tanam_labu")
)

class Pesanan(val crop: Int, val qty: Int) {
    val coins get() = qty * TANAMAN[crop].price * 8 / 5
    val xp get() = qty * TANAMAN[crop].xp
}

private class Misi(val text: String, val target: Int, val reward: Int, val value: () -> Int)

class Ekonomi(private val store: SharedPreferences) {
    var coins = 0
    var xp = 0
    var levelUp = false
    val stock = IntArray(TANAMAN.size)
    val plots = HashMap<Petak, Pair<Int, Long>>()
    val orders = ArrayList<Pesanan>()
    private val stat = IntArray(4) // ditanam, dipanen, dijual, pesanan
    private var goal = 0
    var population = 0
    var houses = 0

    private val goals = listOf(
        Misi("Tanam 4 petak (tap ladang)", 4, 30) { stat[0] },
        Misi("Panen 4 kali", 4, 40) { stat[1] },
        Misi("Jual hasil panen di gudang", 1, 40) { stat[2] },
        Misi("Punya 3 rumah", 3, 80) { houses },
        Misi("Punya 6 warga (sambungkan jalan)", 6, 100) { population },
        Misi("Kirim 3 pesanan warga", 3, 150) { stat[3] },
        Misi("Capai level 4", 4, 200) { level },
        Misi("Panen 100 kali", 100, 500) { stat[1] }
    )

    val level get() = 1 + sqrt(xp / 40.0).toInt()
    val levelProgress get() = (xp - 40f * (level - 1) * (level - 1)) / (40f * (2 * level - 1))
    val goalText get() = goals.getOrNull(goal)?.let { "Misi: ${it.text} (${min(it.value(), it.target)}/${it.target})" }

    init {
        load()
    }

    private fun gain(n: Int) {
        val before = level
        xp += n
        if (level > before) levelUp = true
    }

    fun progress(p: Petak) = plots[p]?.let { (System.currentTimeMillis() - it.second) / 1000f / TANAMAN[it.first].seconds } ?: 0f
    fun ripe(p: Petak) = p in plots && progress(p) >= 1f
    fun stage(p: Petak) = if (progress(p) >= 1f) 2 else if (progress(p) >= 0.45f) 1 else 0

    fun plant(p: Petak, crop: Int): Boolean {
        val t = TANAMAN[crop]
        if (p in plots || level < t.level || coins < t.cost) return false
        coins -= t.cost
        plots[p] = crop to System.currentTimeMillis()
        stat[0]++
        return true
    }

    fun harvest(p: Petak): Int? {
        if (!ripe(p)) return null
        val crop = plots.remove(p)?.first ?: return null
        stock[crop]++
        stat[1]++
        gain(TANAMAN[crop].xp)
        return crop
    }

    val stockValue get() = stock.indices.sumOf { stock[it] * TANAMAN[it].price }

    fun sellAll(): Int {
        val total = stockValue
        if (total > 0) stat[2]++
        coins += total
        stock.fill(0)
        save()
        return total
    }

    fun fulfill(i: Int): Boolean {
        val o = orders.getOrNull(i) ?: return false
        if (stock[o.crop] < o.qty) return false
        stock[o.crop] -= o.qty
        coins += o.coins
        gain(o.xp)
        stat[3]++
        orders[i] = order()
        save()
        return true
    }

    private fun order(): Pesanan {
        val open = TANAMAN.indices.filter { TANAMAN[it].level <= level }
        return Pesanan(open.random(), Random.nextInt(3, 9))
    }

    // Mengembalikan pesan bila misi selesai
    fun check(): String? {
        while (orders.size < 3) orders.add(order())
        // supaya pemain tidak pernah macet tanpa koin
        if (coins < 5 && stockValue == 0 && plots.isEmpty()) coins = 25
        val m = goals.getOrNull(goal) ?: return null
        if (m.value() < m.target) return null
        coins += m.reward
        goal++
        save()
        return "Misi selesai! +${m.reward} koin"
    }

    fun save() {
        store.edit()
            .putInt("coins", coins).putInt("xp", xp).putInt("goal", goal)
            .putString("stock", stock.joinToString(","))
            .putString("stat", stat.joinToString(","))
            .putString("plots", plots.entries.joinToString(";") { "${it.key.u},${it.key.v},${it.value.first},${it.value.second}" })
            .putString("orders", orders.joinToString(";") { "${it.crop},${it.qty}" })
            .apply()
    }

    private fun load() {
        coins = store.getInt("coins", 400)
        xp = store.getInt("xp", 0)
        goal = store.getInt("goal", 0)
        fun numbers(key: String) = (store.getString(key, "") ?: "").split(",").mapNotNull { it.toIntOrNull() }
        numbers("stock").forEachIndexed { i, n -> if (i < stock.size) stock[i] = n }
        numbers("stat").forEachIndexed { i, n -> if (i < stat.size) stat[i] = n }
        (store.getString("plots", "") ?: "").split(";").forEach {
            val n = it.split(",")
            if (n.size == 4) plots[Petak(n[0].toInt(), n[1].toInt())] = n[2].toInt() to n[3].toLong()
        }
        (store.getString("orders", "") ?: "").split(";").forEach {
            val n = it.split(",")
            if (n.size == 2) orders.add(Pesanan(n[0].toInt(), n[1].toInt()))
        }
    }

    fun reset() {
        store.edit().remove("coins").remove("xp").remove("goal").remove("stock").remove("stat").remove("plots").remove("orders").apply()
        stock.fill(0)
        stat.fill(0)
        plots.clear()
        orders.clear()
        load()
    }
}
