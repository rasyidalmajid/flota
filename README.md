# Flota — Dynamic Island untuk Android

Versi Android dari konsep Dynamic Island iOS: pill overlay di area kamera yang menampilkan
status yang sedang berjalan (musik, panggilan, charging, timer, notifikasi ongoing, dll.)
tanpa harus membuka kunci HP atau berpindah aplikasi.

> Status: **Fase 0 — Spike**. Belum rilis. APK spike dipakai untuk mengukur cutout,
> menguji overlay, dan mencatat perilaku OEM di HP uji.

## HP Uji

| HP | OS | Layar | Mode pill |
|---|---|---|---|
| Xiaomi Redmi Note 12 Pro 5G | Android 14 / HyperOS | Punch-hole tengah, 2400×1080 AMOLED | Menimpa kamera (`OVER_CUTOUT`) |
| Itel S23 | Android 13 / itel OS (Transsion) | Waterdrop notch, 720×1612 IPS | Di bawah notch (`BELOW_CUTOUT`) |
| Infinix Smart 6 | Android 11 Go / XOS 7.6 | Waterdrop notch, 720×1600 IPS, RAM 2 GB | Di bawah notch, mode ringan |

Deteksi mode dilakukan runtime dari `DisplayCutout` Android (API 28+), bukan hardcode
per model. Kalibrasi manual (geser X/Y dalam dp) tersimpan di preferensi aplikasi.

## Scope yang disengaja TIDAK dikerjakan

- Google Wallet & Quick Share (sudah dicabut dari rencana)
- Rilis Play Store — distribusi lewat GitHub Release (APK sideload)

## Yang sedang di-spike (Fase 0)

1. Presisi posisi pill di punch-hole tengah vs waterdrop dari `boundingRects` asli.
2. Overlay `TYPE_APPLICATION_OVERLAY` + **View biasa** (bukan Compose) demi performa
   di Smart 6 (RAM 2 GB, Android Go). Keputusan UI config menyusul hasil pengukuran.
3. Foreground Service lintas Android 11/13/14 (tipe dinamis per versi).
4. Perilaku OEM: autostart & battery restriction Xiaomi (HyperOS) dan Transsion
   (Infinix/Itel — Phone Master / XOS).

## Build

Butuh JDK 17 dan Android SDK (platform 35).

```powershell
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

`local.properties` berisi `sdk.dir` lokal — file itu di-ignore git, jangan di-commit.

## Uji di HP (checklist Fase 0)

Untuk tiap HP uji:

1. Install APK debug, buka aplikasi, catat teks **Diagnostik** (Salin/Bagikan).
   Yang wajib tercatat: model, versi Android, ukuran layar, semua `boundingRect`
   cutout (px + dp), mode pill terdeteksi, total RAM.
2. Beri izin **Tampil di atas aplikasi**, mulai pill, foto/screenshot posisinya.
3. Geser slider X/Y sampai pill pas di layar, screenshot hasil akhirnya.
4. Tap pill (expand spike), tekan lama (stop). Nestingkan juga: swipe pill dari Recents,
   lalu cek apakah pill hilang & apakah service hidup lagi setelah ada notifikasi baru.
5. Catat label menu pengaturan OEM **persis seperti di layar** untuk:
   autostart, battery saver/background activity, pop-up background.
6. Di Smart 6 tambahkan: bandingkan kelancaran animasi dengan mode hemat menyala/mati
   jika sudah tersedia.

## Rencana distribusi

- **GitHub**: repo publik ini; APK bertanda tangan dirilis lewat GitHub Release
  (keystore tidak pernah di-commit; signing lewat secret CI atau upload manual).
- **Vercel**: situs statis di folder `web/` — landing, screenshot ketiga HP,
  panduan instalasi per OEM, FAQ izin, changelog. APK di-host di GitHub Release,
  bukan di Vercel.
- Semua data (terutama isi notifikasi) diproses **lokal di HP**; tidak ada server.

## Lisensi

MIT — lihat `LICENSE`.
