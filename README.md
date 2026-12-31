# Shimaniwa

Game dekorasi pulau pixel-art bertema pedesaan Jepang untuk Android. Dibuat dengan Kotlin (View + Canvas), semua gambar dibuat lewat kode.

## Cara bermain
Tanam di ladang, panen, lalu jual atau kirim pesanan lewat **Gudang**. Koinnya dipakai membangun. XP dari panen membuka tanaman dan bangunan baru. Ikuti misi di kiri atas.

## Rantai produksi
Padi > ayam > telur. Padi > penggilingan > tepung. Tepung + telur > roti. Jagung > sapi > susu > keju.
Tap bangunan usaha untuk mulai produksi atau mengambil hasil. Tap pelabuhan untuk memuat kapal.

## Kontrol
| Aksi | Cara |
|---|---|
| Menjelajah | Seret layar (dua jari saat menggambar jalan) |
| Zoom | Cubit (1x sampai 3x) |
| Pasang | Ikon **+** > kategori > pilih > seret > **centang** |
| Jalan | Pilih jenis jalan, lalu geser satu jari |
| Hapus | Ikon penghapus, lalu tap objek |
| Batalkan | Ikon panah |
| Keluar mode | **Selesai** |

## Objek
Sakura, shrine, torii, lentera, pinus, bambu, rumah, batu, batu besar, jembatan, setapak, jalan tanah, jalan aspal, maple, bunga, bangku, sumur, kios. Untuk jalan: pilih, lalu geser satu jari untuk menggambar (dua jari menggeser kamera), tekan **Selesai** bila sudah. Jembatan hanya bisa di air; yang lain di darat yang rata.

## Perluasan lahan
Buka menu **+**, lalu tombol **Perluas lahan**. Garis putih menunjukkan batas saat mode bangun.

## Warga
Bangun rumah, lalu pasang jalan yang menempel ke rumah. Tiap rumah menghuni 2 warga, kuil 1. Warga berkunjung ke kios, sumur, bangku, atau kuil lewat jalan.

## Pembuka
Splash, lalu loading singkat untuk area sekitar desa. Bagian lain digambar saat terlihat di layar.

## Pengaturan (ikon gear)
Suara, animasi, grid, dan reset pulau. Matikan animasi kalau HP terasa berat.

## Build lewat GitHub
Setiap push menjalankan workflow **Build APK debug**. Buka tab **Actions** > run terbaru > **Artifacts** > unduh `Shimaniwa-debug-apk`, ekstrak, lalu install. Kalau gagal, unduh `build-log`.

## Build di HP
1. Buka folder ini di Android Code Studio.
2. Build lalu install. Package `com.shimaniwa.game`, minSdk 26.

## Struktur
Di `app/src/main/kotlin/com/shimaniwa/game/`:
- `MainActivity.kt`: titik masuk
- `IslandView.kt`: tampilan, sentuhan, menu
- `World.kt`: bentuk pulau dan render per potongan
- `Art.kt`: palet dan sprite

Riwayat versi ada di `CHANGELOG.md`.

## Aset bangunan
`art/ai_*.png` dan `manifest_ai.json` menimpa aset bawaan. Dibuat ulang dengan `tools/pasang_aset_ai.py`.

## Aset
- `app/src/main/assets/art/`: sprite sheet PNG mendatar; ukuran frame, jumlah, fps, dan titik jangkar ada di `manifest.json`.
- `app/src/main/res/raw/`: efek suara WAV.
- `docs/preview_aset.png`: contoh tampilan.
- `tools/buat_aset.py`: pembuat semua aset (perlu cairosvg, numpy, Pillow).
