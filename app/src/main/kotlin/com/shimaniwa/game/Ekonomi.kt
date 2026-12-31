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
    Tanaman("Labu", 900, 50, 165, 28, 5, "tanam_labu"),
    Tanaman("Teh", 200, 14, 36, 8, 2, "tanam_teh"),
    Tanaman("Lobak", 100, 9, 23, 5, 1, "tanam_lobak"),
    Tanaman("Terong", 360, 24, 66, 13, 4, "tanam_terong")
)

class Barang(val name: String, val price: Int, val xp: Int)

// tanaman (0-6) lalu hasil ternak dan olahan (7-11)
val BARANG = TANAMAN.take(7).map { Barang(it.name, it.price, it.xp) } + listOf(
    Barang("Telur", 14, 3), Barang("Susu", 40, 8), Barang("Tepung", 28, 6), Barang("Roti", 80, 18), Barang("Keju", 190, 30)
) + TANAMAN.drop(7).map { Barang(it.name, it.price, it.xp) }

// tanaman tambahan disimpan setelah hasil olahan supaya simpanan lama tidak bergeser
fun itemOf(crop: Int) = if (crop < 7) crop else crop + 5

class Resep(val building: Int, val inputs: List<Pair<Int, Int>>, val output: Int, val qty: Int, val seconds: Int)

val RESEP = listOf(
    Resep(24, listOf(0 to 2), 7, 3, 60),
    Resep(25, listOf(4 to 2), 8, 2, 120),
    Resep(26, listOf(0 to 3), 9, 2, 90),
    Resep(27, listOf(9 to 2, 7 to 2), 10, 2, 150),
    Resep(28, listOf(8 to 3), 11, 1, 240)
)

class Pesanan(val crop: Int, val qty: Int) {
    val coins get() = qty * BARANG[crop].price * 8 / 5
    val xp get() = qty * BARANG[crop].xp
}

private class Misi(val text: String, val target: Int, val reward: Int, val value: () -> Int)

class Ekonomi(private val store: SharedPreferences) {
    var coins = 0
    var lahan = 0
    var xp = 0
    var levelUp = false
    val stock = IntArray(BARANG.size)
    val jobs = HashMap<Petak, Long>()
    val cargo = ArrayList<Pesanan>()
    var built = emptySet<Int>()
    var shipArrive = 0L
    var shipLeft = 0L
    val plots = HashMap<Petak, Pair<Int, Long>>()
    val orders = ArrayList<Pesanan>()
    private val stat = IntArray(6) // ditanam, dipanen, dijual, pesanan, produksi, kapal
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
        Misi("Bangun kandang ayam (tab Usaha)", 1, 100) { if (24 in built) 1 else 0 },
        Misi("Kumpulkan hasil ternak atau pabrik 3 kali", 3, 120) { stat[4] },
        Misi("Muat 1 kapal di pelabuhan", 1, 250) { stat[5] },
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
    fun stage(p: Petak) = (progress(p) * 3).toInt().coerceIn(0, 3)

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
        stock[itemOf(crop)]++
        stat[1]++
        gain(TANAMAN[crop].xp)
        return crop
    }

    val stockValue get() = stock.indices.sumOf { stock[it] * BARANG[it].price }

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

    fun jobProgress(p: Petak, r: Resep) = jobs[p]?.let { (System.currentTimeMillis() - it) / 1000f / r.seconds }

    // Ketuk kandang atau pabrik: ambil hasil, atau mulai produksi
    fun use(p: Petak, r: Resep): Pair<String, Boolean> {
        val progress = jobProgress(p, r)
        if (progress != null && progress < 1f) return "${BARANG[r.output].name} siap ${((1 - progress) * r.seconds).toInt() + 1} detik lagi" to false
        if (progress != null) {
            jobs.remove(p)
            stock[r.output] += r.qty
            stat[4]++
            gain(BARANG[r.output].xp * r.qty)
            save()
            return "+${r.qty} ${BARANG[r.output].name}" to true
        }
        val missing = r.inputs.firstOrNull { stock[it.first] < it.second }
        if (missing != null) return "Butuh ${missing.second} ${BARANG[missing.first].name} (punya ${stock[missing.first]})" to false
        for ((item, n) in r.inputs) stock[item] -= n
        jobs[p] = System.currentTimeMillis()
        save()
        return "Mulai membuat ${BARANG[r.output].name}" to true
    }

    val shipDocked get() = System.currentTimeMillis() >= shipArrive + 6000
    val cargoReward get() = cargo.sumOf { it.coins } * 3 / 2
    val cargoReady get() = cargo.groupBy { it.crop }.all { (item, list) -> stock[item] >= list.sumOf { it.qty } }

    fun sendShip(): Boolean {
        if (!shipDocked || !cargoReady) return false
        for (o in cargo) stock[o.crop] -= o.qty
        coins += cargoReward
        gain(cargo.sumOf { it.xp })
        stat[5]++
        shipLeft = System.currentTimeMillis()
        shipArrive = shipLeft + 60000
        cargo.clear()
        save()
        return true
    }

    private fun order(): Pesanan {
        val open = TANAMAN.indices.filter { TANAMAN[it].level <= level }.map { itemOf(it) } + RESEP.filter { it.building in built }.map { it.output }
        return Pesanan(open.random(), Random.nextInt(3, 9))
    }

    // Mengembalikan pesan bila misi selesai
    fun check(): String? {
        while (orders.size < 3) orders.add(order())
        while (cargo.size < 3) cargo.add(order())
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
            .putInt("coins", coins).putInt("lahan", lahan).putInt("xp", xp).putInt("goal", goal)
            .putString("stock", stock.joinToString(","))
            .putString("stat", stat.joinToString(","))
            .putString("plots", plots.entries.joinToString(";") { "${it.key.u},${it.key.v},${it.value.first},${it.value.second}" })
            .putString("orders", orders.joinToString(";") { "${it.crop},${it.qty}" })
            .putString("cargo", cargo.joinToString(";") { "${it.crop},${it.qty}" })
            .putString("jobs", jobs.entries.joinToString(";") { "${it.key.u},${it.key.v},${it.value}" })
            .putLong("shipArrive", shipArrive)
            .apply()
    }

    private fun load() {
        coins = store.getInt("coins", 400)
        xp = store.getInt("xp", 0)
        goal = store.getInt("goal", 0)
        lahan = store.getInt("lahan", 0)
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
        shipArrive = store.getLong("shipArrive", 0)
        (store.getString("cargo", "") ?: "").split(";").forEach {
            val n = it.split(",")
            if (n.size == 2) cargo.add(Pesanan(n[0].toInt(), n[1].toInt()))
        }
        (store.getString("jobs", "") ?: "").split(";").forEach {
            val n = it.split(",")
            if (n.size == 3) jobs[Petak(n[0].toInt(), n[1].toInt())] = n[2].toLong()
        }
    }

    fun reset() {
        store.edit().remove("coins").remove("lahan").remove("xp").remove("goal").remove("stock").remove("stat").remove("plots").remove("orders").remove("cargo").remove("jobs").remove("shipArrive").apply()
        stock.fill(0)
        stat.fill(0)
        plots.clear()
        orders.clear()
        cargo.clear()
        jobs.clear()
        load()
    }
}
