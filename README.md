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

## Ujian
```
cd android && gradle testDebugUnitTest          # Android (Robolectric) + jana android/app/build/android-backup.json
node web-tests/e2e.test.js android/app/build/android-backup.json   # web app dalam saiz iPhone (Playwright)
```
