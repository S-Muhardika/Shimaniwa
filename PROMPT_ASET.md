# Prompt aset Shimaniwa

Tempel **gaya dasar** + satu baris aset di AI gambar.

## Gaya dasar
> Pixel art game sprite, 2:1 isometric view, Japanese countryside, light from top-left, limited warm palette, hue-shifted shadows, dark colored outline (no pure black), crisp pixels, no anti-aliasing, no blur, single object centered, transparent background, no text.

Kalau AI tidak bisa latar transparan, minta latar magenta polos (#FF00FF). Minta ukuran 8x dari tabel; saat dikecilkan pakai nearest neighbor.

## Objek
| File | Ukuran (px) | Tambahkan ke prompt |
|---|---|---|
| sakura.png | 72x80 | cherry blossom tree, layered pink leaf clumps, short trunk |
| pinus.png | 40x60 | tall Japanese pine tree |
| bambu.png | 32x48 | small bamboo cluster, five stalks |
| shrine.png | 96x96 | small Shinto shrine, stone base, red beams, blue-grey tiled roof, 2x2 tile footprint |
| rumah.png | 80x80 | traditional minka house, plaster walls, red roof, 2x2 tile footprint |
| torii.png | 40x40 | red torii gate |
| lentera.png | 16x24 | stone lantern (toro) |
| batu.png | 24x16 | mossy rock |
| jembatan.png | 64x48 | wooden bridge deck with red railings, running from upper-left to lower-right |
| setapak.png | 32x16 | flat diamond floor tile, stepping stones only |
| jalan.png | 32x16 | flat diamond floor tile, packed dirt road, seamless |
| aspal.png | 32x16 | flat diamond floor tile, dark asphalt with one dashed line from upper-left to lower-right |

## Ikon (32x32, tampak depan)
geser (hand), objek (small house with plus), hapus (eraser), undo (curved arrow), atur (gear), putar (two rotating arrows), pasang (check mark), batal (cross), suara (speaker), animasi (leaf in wind), grid (diamond grid), reset (circular arrow)

Nama file: `ikon_<nama>.png`.

## Layar
| File | Ukuran (px) | Prompt |
|---|---|---|
| splash.png | 480x270 | floating Japanese island at sunrise, sakura and torii, wide scene, space for a title |
| loading.png | 480x270 | calm turquoise sea with a small distant island |
| app_icon.png | 512x512 | red torii on a tiny island, turquoise background, bold shape |

## NPC 4 arah (1.8.0)
Lampirkan gambar tampak depan karakter, satu karakter per gambar:
"Pixel art character turnaround of this exact villager: front, back, left side, right side, in one horizontal row. Same outfit, proportions, palette and height, feet on one baseline, standing pose, transparent background, no shadow, no text."
