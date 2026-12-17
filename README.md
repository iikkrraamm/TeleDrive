# TeleDrive

Penyimpanan file pribadi untuk Android yang memakai **Telegram sebagai tempat penyimpanan**. File diunggah ke channel Telegram milikmu sendiri lewat bot, dan dikelola dari aplikasi dengan tampilan file explorer.

Tidak ada server perantara. Aplikasi berbicara langsung dengan Telegram Bot API, dan token bot hanya disimpan di HP-mu.

## Fitur

- **File explorer:** folder bersarang, breadcrumb, pencarian di semua file, dan animasi perpindahan folder.
- **Unggah dan unduh file:** file besar otomatis dipecah per 19 MB dan disatukan kembali saat diunduh.
- **Ganti nama file dan folder:** mengubah nama folder ikut memindahkan seluruh isinya.
- **Hapus file:** file ikut dihapus dari channel Telegram.
- **Pratinjau gambar:** buka layar penuh, cubit untuk zoom, ketuk dua kali untuk zoom cepat.
- **Streaming video dan audio:** langsung diputar tanpa mengunduh seluruh file, dan posisi putar bisa digeser.
- **Setup mudah:** cukup tempel token bot, lalu channel terdeteksi otomatis.
- **Pulihkan di HP baru:** daftar file dicadangkan sebagai pesan tersemat di channel dan dipulihkan otomatis saat setup ulang dengan channel yang sama.
- **Tema terang dan gelap** mengikuti pengaturan sistem.

## Cara memakai

1. Pasang APK TeleDrive (lihat bagian Build di bawah).
2. Buat bot lewat [@BotFather](https://t.me/BotFather): kirim `/newbot`, lalu salin token yang diberikan.
3. Buka TeleDrive, tempel token, dan ketuk **Lanjut**.
4. Ketuk **Tambahkan bot ke channel**, pilih channel (disarankan channel privat baru), dan setujui bot sebagai admin.
5. Kirim satu pesan apa saja di channel itu. Channel muncul di aplikasi, ketuk untuk memilihnya.

Bot membutuhkan izin admin untuk posting, edit, dan hapus pesan. Aplikasi memeriksanya sebelum menyimpan pilihan.

## Format yang bisa dibuka langsung

| Jenis | Format |
| --- | --- |
| Gambar | jpg, jpeg, png, webp, gif (hanya gambar diam), bmp, heic, heif |
| Video | mp4, mkv, webm, mov, m4v, 3gp |
| Audio | mp3, m4a, aac, wav, flac, ogg, opus |

Format lain tetap bisa diunduh lewat menu titik tiga di setiap file.

## Cara kerja singkat

- Bot API Telegram hanya mengizinkan bot mengunduh file sampai 20 MB, jadi tiap file dipecah menjadi bagian 19 MB dan dikirim sebagai dokumen ke channel.
- Daftar file (nama, folder, ukuran, dan ID tiap bagian) disimpan di HP sebagai `index.json`, lalu dicadangkan ke channel sebagai pesan tersemat.
- Folder bersifat virtual: folder baru muncul di daftar setelah ada file di dalamnya.
- Ganti nama hanya mengubah daftar di aplikasi. Nama file pada pesan di channel Telegram tidak ikut berubah.
- Streaming memakai ExoPlayer (Media3) dengan sumber data khusus yang mengambil potongan byte dari Telegram sesuai posisi putar.

## Struktur proyek

```
app/src/main/java/com/pribadi/teledrive/
  MainActivity.kt   Layar utama, file explorer, dialog
  Onboarding.kt     Setup awal: token bot dan pemilihan channel
  MediaViewer.kt    Pratinjau gambar dan pemutar video/audio
  Stream.kt         Sumber data streaming untuk ExoPlayer
  Drive.kt          Akses Telegram Bot API, indeks file, cadangan
  Theme.kt          Warna dan tipografi
```

## Build

Butuh JDK 17 dan Gradle 8.10.

```
gradle assembleDebug
```

APK ada di `app/build/outputs/apk/debug/app-debug.apk`.

Tanpa lingkungan lokal, gunakan GitHub Actions: buka tab **Actions**, pilih **Build APK**, klik **Run workflow**, lalu unduh artifact `TeleDrive-debug`. Workflow ini juga berjalan otomatis setiap ada push ke `main`.

## Catatan keamanan

- Token bot memberi akses penuh ke bot dan channel-nya. Jangan dibagikan ke siapa pun.
- Token disimpan di penyimpanan lokal aplikasi (SharedPreferences), tanpa enkripsi tambahan.
- Jika token bocor, buat ulang lewat @BotFather (`/revoke`).
- File tersimpan di server Telegram tanpa enkripsi dari sisi aplikasi. Gunakan channel privat.

## Batasan

- Telegram bisa membatasi laju permintaan. Aplikasi akan menunggu dan mencoba lagi otomatis.
- Detail channel baru terdeteksi dari aktivitas 24 jam terakhir. Kalau tidak muncul, kirim satu pesan baru di channel atau masukkan ID channel secara manual.
- Format video yang tidak didukung ExoPlayer (misalnya avi) tidak bisa diputar, tetapi tetap bisa diunduh.
