# Changelog

## 1.8.1
- Build APK debug otomatis lewat GitHub Actions, dengan kunci debug tetap.

## 1.8.0
- Perluasan lahan: area bangun awal dibatasi di sekitar desa; beli perluasan 500 / 1500 / 4000 / 10000 koin, lalu seluruh pulau. Objek lama di luar batas tetap ada, tetapi tidak bisa dipindah ke luar batas.
- Lag: hanya potongan peta sekitar layar yang digambar, maksimal 2 thread prioritas rendah, render dibatasi ~30 fps, warga di luar layar dilewati.
- NPC 4 arah belum dikerjakan: sprite AI hanya punya tampak depan. Prompt asetnya ada di PROMPT_ASET.md.

## 1.6.0
- Pohon baru dari aset AI dengan goyangan angin; tambah jeruk, kesemek, dedalu, cemara.
- Tanaman 4 tahap; tambah teh, lobak, terong.
- Bangunan besar: pasar, penginapan, kompleks kuil, istana.
- 16 karakter warga baru.

## 1.5.0
- 16 bangunan baru dari aset buatan AI, masing-masing 4 arah.
- Objek baru: onsen dan kantor pos.

## 1.4.0
- Semua aset kembali bergaya pixel art; zoom per tingkat bulat.
- Kapal digambar ulang; bangunan punya rangka dinding dan garis genteng.
- NPC tambah tampak depan, belakang, kanan, kiri saat diam.
- Membangun: tombol di dekat objek, objek yang sama langsung siap lagi, layar ikut bergeser di tepi.
- Loading hanya menyiapkan area sekitar; tombol segitiga dihapus.

## 1.3.0
- Ternak: kandang ayam dan sapi.
- Olahan: penggilingan, toko roti, pabrik susu dengan rantai bahan.
- Pelabuhan batu dengan gudang, derek, dan kapal dagang pembawa pesanan besar.
- Misi baru untuk ternak, pabrik, dan kapal.

## 1.2.0
- Kolam dan saluran air menyatu dengan tepi lebih halus; rumput tidak lagi berbintik seragam.
- Dermaga dan perahu di bawah desa awal.
- Tanaman baru: tomat, jagung, kubis, labu; objek orangan sawah.
- Kategori Besar: pagoda, aula kuil, lumbung, kincir.
- Bebek, kupu-kupu, burung, efek memantul saat memasang; pohon dan tanaman diperbesar.

## 1.1.0
- Inti permainan: tanam, panen, gudang, jual, pesanan warga.
- Koin, level, objek terbuka bertahap, dan misi.
- Tekan lama untuk memindahkan objek; geser untuk menanam dan memanen; peta meluncur halus.
- Permainan dimulai baru (simpanan lama tidak dipakai).

## 1.0.0-rc1
- Tekstur tanah, pasir, dan air baru yang halus.
- Pulau datar (teras dihapus).
- Sakura dan maple digambar ulang dengan dahan.
- Warga dan kucing punya 4 arah pandang.
- Kartu petunjuk saat pertama main.
- Siap uji rilis: targetSdk 36, mode layar penuh aman dari notch, ikon dan gambar toko.

## 0.12.0
- Warga berasal dari rumah (2 orang, plus kucing) dan kuil (1 orang).
- Hanya berjalan di jalan dan jembatan: keluar rumah, ke tujuan, lalu pulang.
- Jumlah warga tampil di layar; rumah tanpa jalan diberi tanda seru.
- Desa awal (setelah reset) sudah punya jalan, rumah, dan kios.

## 0.11.0
- Aset ilustrasi dipasang: objek beranimasi, efek pasang dan hapus, suara per aktivitas.
- Putar 4 arah untuk bangunan; NPC berjalan dengan tampak depan dan belakang.
- Baru: maple, bunga, bangku, sumur, kios, NPC miko dan nelayan.
- Medan dibuat lebih halus (tanpa dithering).

## 0.10.0
- Paket aset gaya ilustrasi 2D (bukan pixel): objek beranimasi, jalan, 4 NPC dan kucing, efek pasang/hapus/riak.
- 17 suara: berbeda untuk tiap aktivitas.
- Kode game belum diubah; aset belum dipakai.

## 0.9.0
- Splash screen dengan gambar pembuka.
- Loading screen: seluruh pulau digambar dulu, bisa masuk lebih awal.
- Pengaturan jadi halaman sendiri dengan ikon dan sakelar.
- Tombol kembali Android menutup pengaturan atau mode aktif.

## 0.8.0
- Luas pulau 3x.
- Jembatan 2 petak panjang, 1 petak lebar, pas dengan jalan.
- Tombol ikon melayang: tambah, hapus, undo; gear pengaturan di kanan atas; tombol Selesai.
- Objek dibagi kategori: Alam, Bangunan, Jalan.
- Dekorasi lama direset.

## 0.7.1
- Pantai, teras, dan danau kembali alami; saluran air tetap lurus.
- Dua pantai lebar dengan objek baru Batu Besar.
- Gambar jembatan diperbaiki.
- Jalan dipasang dengan menggeser jari; kamera diam (geser kamera pakai dua jari).
- Dekorasi lama direset.

## 0.7.0
- Peta disusun ulang mengikuti grid: pantai, teras, danau, dan saluran air lurus.
- Objek baru: setapak, jalan tanah, jalan aspal.
- Tombol Putar (cermin 2 arah).
- Potongan peta disimpan di RAM, tidak dirender ulang.
- Dekorasi lama direset karena petanya berubah.

## 0.6.0
- Render dipercepat: pratinjau pulau, potongan terdekat digambar dulu, laut dalam dipakai ulang.
- Zoom 1x sampai 3x.
- Menu Objek dengan gambar mini; objek baru: pinus, bambu, rumah, batu, jembatan.
- Pengaturan: suara, animasi, grid, reset pulau.

## 0.5.0
- Pulau baru sesuai gambar acuan (teras, sungai, kolam, jalan), jauh lebih besar.
- Peta dirender per potongan sesuai yang terlihat.
- Cubit untuk zoom; zoom out dibatasi.
- Bayangan objek bisa diseret; tombol Pasang dan Batal.
- Efek suara pasang, hapus, dan gagal.
- Dekorasi lama direset karena petanya berubah.

## 0.4.0
- Pemasangan pakai grid dengan bayangan objek; objek tidak bisa saling menimpa.
- Pulau diperbesar ke 36x36 petak.
- Landscape dan layar penuh.
- Objek bawaan bisa dihapus. Dekorasi dari 0.3.0 direset karena petanya berubah.

## 0.3.0
- Toolbar: pasang sakura, shrine, torii, lentera; hapus; undo.
- Simpan otomatis.
- README dan changelog.

## 0.2.0
- Package jadi `com.shimaniwa.game`.
- Proses gambar awal diringankan, ada persentase progres dan pesan error.

## 0.1.0
- Pulau awal: geser, zoom, animasi.
- Perbaikan force close (package tidak cocok dengan namespace).
