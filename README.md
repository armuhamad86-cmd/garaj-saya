# Garaj Saya

Aplikasi pengurusan kenderaan — rekod servis, minyak, cukai jalan, insurans dan peringatan. Dwibahasa (Bahasa Melayu / English).
Vehicle management app: service and fuel logs, road tax, insurance and reminders. Bilingual (Malay / English).

| Folder | Isi |
|---|---|
| [`android/`](android/) | App Android native (Kotlin, Jetpack Compose, Material 3, Room) |
| [`docs/`](docs/) | App iPhone — web app (PWA) yang dihoskan oleh GitHub Pages |
| [`web-tests/`](web-tests/) | Ujian hujung-ke-hujung untuk web app |

Kedua-dua versi guna **format sandaran yang sama** — fail sandaran dari Android boleh dipulihkan di iPhone dan sebaliknya.

## iPhone
**https://armuhamad86-cmd.github.io/garaj-saya/** — atau imbas [`garaj-saya-qr.png`](garaj-saya-qr.png) dengan kamera iPhone.

Buka pautan GitHub Pages repositori ini di **Safari**, tekan ikon **Kongsi** → **Add to Home Screen**. App dibuka skrin penuh, berfungsi tanpa internet, dan data disimpan dalam telefon.

## Android
Lihat [`android/README.md`](android/README.md). Pembinaan release memerlukan `android/keystore.properties` dan fail kunci `.jks` (tidak disimpan dalam repositori).

## Sync Android ⇄ iPhone (Google Drive)
Kedua-dua app menyimpan satu fail `garajsaya-sync.json` dalam folder app tersembunyi Google Drive (skop `drive.appdata`, app tidak nampak fail lain).
Setiap rekod ada `updatedAt`; suntingan terbaharu menang, rekod dipadam diingati (tombstone) supaya padam juga di peranti lain.
Logik gabung: `docs/sync.js` dan `android/.../sync/SyncMerge.kt`, kedua-duanya diuji dengan kes yang sama dalam `sync-tests/vectors.json`.

Persediaan Google Cloud (sekali sahaja):
1. console.cloud.google.com → projek baharu → aktifkan **Google Drive API**.
2. OAuth consent screen: External, tambah skop `.../auth/drive.appdata`, tambah e-mel anda sebagai test user (atau Publish).
3. Credentials → OAuth client **Android**: pakej `com.garajsaya.app`, SHA-1 `83:34:81:12:06:E0:7A:C6:2A:EB:63:B5:B6:80:6F:75:95:1C:AD:6D`.
4. Credentials → OAuth client **Web application**: JavaScript origin `https://armuhamad86-cmd.github.io`, redirect URI `https://armuhamad86-cmd.github.io/garaj-saya/`.
5. Letak Client ID web dalam `docs/config.js` (`googleClientId`). Kad sync dalam Tetapan web app hanya muncul bila ini diisi.

## Ujian
```
cd android && gradle testDebugUnitTest          # Android (Robolectric) + jana android/app/build/android-backup.json
node web-tests/e2e.test.js android/app/build/android-backup.json   # web app dalam saiz iPhone (Playwright)
node web-tests/sync.test.js                     # kes gabungan sync (sama seperti Android)
node web-tests/sync-e2e.test.js                 # dua telefon sync melalui Google Drive palsu
```
