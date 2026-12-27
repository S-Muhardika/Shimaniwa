# Shimaniwa

Game dekorasi pulau pixel-art bertema pedesaan Jepang untuk Android. Dibuat dengan Kotlin (View + Canvas), semua gambar dibuat lewat kode.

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
Sakura, shrine, torii, lentera, pinus, bambu, rumah, batu, batu besar, jembatan, setapak, jalan tanah, jalan aspal. Untuk jalan: pilih, lalu geser satu jari untuk menggambar (dua jari menggeser kamera), tekan **Selesai** bila sudah. Jembatan hanya bisa di air; yang lain di darat yang rata.

## Pembuka
Splash, lalu loading sampai pulau selesai digambar. Tombol segitiga untuk masuk lebih awal.

## Pengaturan (ikon gear)
Suara, animasi, grid, dan reset pulau. Matikan animasi kalau HP terasa berat.

## Build
1. Buka folder ini di Android Code Studio.
2. Build lalu install. Package `com.shimaniwa.game`, minSdk 26.

## Struktur
Di `app/src/main/kotlin/com/shimaniwa/game/`:
- `MainActivity.kt`: titik masuk
- `IslandView.kt`: tampilan, sentuhan, menu
- `World.kt`: bentuk pulau dan render per potongan
- `Art.kt`: palet dan sprite

Riwayat versi ada di `CHANGELOG.md`.
