# Shimaniwa

Game dekorasi pulau pixel-art bertema pedesaan Jepang untuk Android. Dibuat dengan Kotlin (View + Canvas), semua gambar dibuat lewat kode.

## Kontrol
| Aksi | Cara |
|---|---|
| Menjelajah | Seret layar |
| Zoom | Cubit (1x sampai 3x) |
| Pasang | **Objek** > pilih > seret bayangan > **Putar** bila perlu > **Pasang** |
| Hapus | **Hapus** > tap petak objek |
| Batalkan | **Undo** |

## Objek
Sakura, shrine, torii, lentera, pinus, bambu, rumah, batu, jembatan, setapak, jalan tanah, jalan aspal. Jalan bisa disambung dengan menekan **Pasang** berulang. Jembatan hanya bisa di air; yang lain di darat yang rata.

## Pengaturan (tombol Atur)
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
