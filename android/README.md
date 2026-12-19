# Garaj Saya — Aplikasi Pengurusan Kenderaan (Android)

App Android native (Kotlin + Jetpack Compose + Material 3) untuk merekod penyelenggaraan kenderaan dan menjejak tarikh luput dokumen. Semua data disimpan di dalam telefon (Room/SQLite) dan app berfungsi tanpa internet.

## Ciri-ciri
- **Utama (Dashboard)**: jumlah belanja bulan ini, butang pantas, senarai *Perlu Perhatian* (cukai jalan, insurans, servis dan peringatan yang tamat dalam 60 hari atau sudah tamat), kad kenderaan dan rekod terkini.
- **Kenderaan**: kereta, SUV/MPV, motosikal, van/lori, dengan 8 pilihan warna kad. Simpan no. plat, jenama, model, tahun, odometer, tarikh luput cukai jalan & insurans, dan servis seterusnya (ikut tarikh atau km).
- **Butiran kenderaan**: status warna (hijau / kuning / oren / merah), butang *Perbaharui* (tambah 1 tahun secara automatik), bar kemajuan km ke servis seterusnya, jumlah kos dan purata km/L.
- **Rekod servis**: 9 kategori (servis, minyak hitam, tayar, bateri, brek, aircond, enjin, badan/cat, lain-lain). Selepas servis, anda boleh terus tetapkan servis seterusnya.
- **Rekod minyak**: liter, harga seliter dikira sendiri, odometer dan pengiraan km/L.
- **Peringatan tersuai**: Puspakom, bayaran ansuran, lesen memandu, dan lain-lain.
- **Rekod**: carian, tapisan ikut jenis atau kenderaan, dan kumpulan ikut bulan beserta jumlahnya.
- **Statistik**: carta bulanan setahun, pecahan ikut kategori dan ikut kenderaan.
- **Notifikasi harian**: amaran untuk perkara yang tamat dalam 14 hari atau sudah tamat.
- **Sandaran & pulih data** (Tetapan ⚙️): eksport semua data ke fail JSON (simpan di Google Drive, Downloads, atau hantar melalui WhatsApp/email) dan pulihkan pada telefon baharu. Dashboard akan beri peringatan jika tiada sandaran dalam 30 hari.
- **Dwibahasa**: Bahasa Melayu & English. Tukar bila-bila masa di Tetapan ⚙️, dan semua skrin bertukar serta-merta. Lalai: ikut bahasa telefon.
- Mod gelap automatik (ikut tetapan telefon) dan odometer dikemaskini secara automatik daripada rekod.

## Bina
Keperluan: JDK 17+ dan Android SDK 35.
```
gradle assembleRelease     # perlukan keystore.properties untuk tandatangan
gradle assembleDebug
gradle recordRoborazziDebug   # ujian UI + tangkapan skrin ke screenshots/
```
