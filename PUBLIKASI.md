# Sebelum rilis ke Play Store
1. Uji di HP: pasang, putar, hapus, undo, jalan, warga, pengaturan, keluar-masuk app. Coba juga di HP RAM kecil.
2. Buat keystore dan simpan cadangannya; hilang keystore bisa menghambat update.
3. Build **release AAB** yang ditandatangani.
4. Di Play Console: isi rating konten, keamanan data (app ini tidak punya izin internet dan tidak mengumpulkan data), dan cek syarat uji tertutup untuk akunmu.
5. Unggah `store/icon_512.png`, `store/feature_1024x500.png`, dan screenshot asli dari HP.
6. Isi URL kebijakan privasi (lihat `PRIVASI.md`, perlu di-host di web).
