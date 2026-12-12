# Catatan Pengukuran Fase 0 per HP

Isi file ini dari hasil diagnostik aplikasi spike di masing-masing HP uji.
Tiap HP punya satu seksi; jangan mencampur data antar-model.

## Redmi Note 12 Pro 5G — Android 14 / HyperOS

Tanggal ukur pertama: 12 Des 2026. Sumber: `text.txt` + screenshot aplikasi spike.

- Model / fingerprint: `22101316G` (ruby_global), `OS2.0.17.0.UMOMIXM`, Android 14 / API 34
- Ukuran layar & density: 1080px lebar terukur, density 2.75 (440 dpi), refresh terbaca 60 Hz
- Cutout boundingRects (px & dp):
  - Ronde 1: **kosong (0 rect)** dari listener insets activity; safe top 0. Inset atas terbaca 94px.
  - Ronde 2 (APK dengan diagnostik alternatif): **L512 T0 R568 B94 = 56×94px (20,4×34,2dp)**,
    center X 540px (tengah layar 1080), center Y 47px — dari `rootWindowInsets` realtime
    **dan** `Display.getCutout()`. Dikonfirmasi path framework `M 0,0 H -28 V 94 H 28 V 0 H 0 Z`
    dan WindowMetrics cutout inset atas 94px visible.
  - Kesimpulan: rect ada; yang kosong adalah tangkapan listener insets awal. Sumber yang benar =
    `Display.getCutout()` (API 31+) / rootWindowInsets realtime. PillService diperbaiki memakai itu.
- Mode terdeteksi (`OVER_CUTOUT` diharapkan): ronde 1 `FLOATING_TOP` (fallback); ronde 3 **`OVER_CUTOUT`**
  dengan 1 rect terbaca di seksi utama diagnostik (diverifikasi unit test memakai rect asli ini).
- Offset kalibrasi final (dx, dy dp): **0, 0 — tidak perlu kalibrasi manual di ruby.**
- Screenshot:
  - Ronde 1: `Screenshot_2026-12-12-14-05-03-099_com.dynamicisland.android.jpg`
    Pill x 251–827 (576px = 209dp), y 22–120px, center X 539px. Y dari offset floating 8dp (inset service 0) — pas kebetulan.
  - Ronde 3: `Screenshot_2026-12-12-16-21-23-736_com.dynamicisland.android.jpg`
    Pill terukur dari piksel: x 396–682 (**286px = 104dp**), y 0–93px (**93px ≈ 34dp**),
    center **(539, 46,5)** vs center rect kamera **(540, 47)** → delta **−1px / −0,5px**. **Lolos pixel-perfect.**
    Catatan visual: teks jam terpotong `16:2` (ruang kiri ~76px < kebutuhan ~85px @13sp) →
    lebar ekstra pill dinaikkan 84dp → 104dp di kode.
- Izin saat ukur: Overlay = YA, Notification Access = BELUM, Battery exempt = BELUM.
- Autostart: label menu persis = (belum dicatat)
- Battery: label menu persis = (belum dicatat)
- Pop-up background: label menu persis = (belum dicatat)
- Service dibunuh setelah swipe Recents? Ya/Tidak, setelah berapa lama: (belum diuji)
- Catatan lain:
  - RAM total 7551 MB, avail 2937 MB.
  - Investigasi lanjutan: diagnostik ditambah sumber alternatif (`rootWindowInsets` realtime,
    `Display.getCutout()`, WindowMetrics insets, path cutout framework) untuk ronde ukur berikutnya.

## Itel S23 — Android 13 / itel OS

- Model / fingerprint:
- Ukuran layar & density:
- Cutout boundingRects (px & dp):
- Mode terdeteksi (`BELOW_CUTOUT` diharapkan):
- Offset kalibrasi final (dx, dy dp):
- Screenshot: (tautan file)
- Autostart: label menu persis =
- Battery / background activity: label menu persis =
- Service dibunuh setelah swipe Recents? Ya/Tidak, setelah berapa lama:
- Catatan lain:

## Infinix Smart 6 — Android 11 Go / XOS 7.6

- Model / fingerprint:
- Ukuran layar & density:
- Cutout boundingRects (px & dp):
- Mode terdeteksi (`BELOW_CUTOUT` diharapkan):
- Offset kalibrasi final (dx, dy dp):
- Screenshot: (tautan file)
- Autostart: label menu persis =
- Battery / background activity: label menu persis =
- Service dibunuh setelah swipe Recents? Ya/Tidak, setelah berapa lama:
- Performa animasi pill (patah/tidak, dibanding Redmi):
- Catatan lain:
