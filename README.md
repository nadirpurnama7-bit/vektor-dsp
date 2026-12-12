# Vektor DSP — Android Native (Global Audio Session 0)

Proyek Android Kotlin + Jetpack Compose untuk **Vektor DSP** menggunakan `DynamicsProcessing` (Android 9+) dan `Equalizer` Session 0 (Android 7.0–8.1) sehingga dapat memproses audio YouTube, Spotify, TikTok, dan pemutar musik lain secara menyeluruh mulai dari **Android 7.0 Nougat (API 24+)**.

## Fitur Utama
- **Global 10-Band EQ (31 Hz – 16 kHz)** + Preamp + Peak Limiter anti-clipping
- **Bass Boost & Virtualizer Stereo** pada sesi global
- **Visualizer FFT Langsung** membaca spektrum audio sistem secara real-time
- **Preset Bawaan & Kustom** tersimpan lokal + ekspor `GraphicEQ` untuk Wavelet/AutoEQ
- **Foreground Service** agar DSP tetap aktif saat aplikasi berjalan di latar belakang

## Cara Build `.apk` Otomatis di GitHub (Tanpa Android Studio)
1. Buat repository baru di GitHub, lalu unggah isi paket ini ke repository tersebut (pastikan folder `.github/workflows/build-apk.yml` ikut terunggah).
2. Buka tab **Actions** di repository GitHub Anda.
3. Jalankan workflow **Build Vektor DSP Android APK** (otomatis jalan saat push, atau klik **Run workflow**).
4. Setelah selesai (sekitar 2-3 menit), unduh file **VektorDSP-Debug-APK** di bagian **Artifacts** dan pasang di HP Android Anda.

## Build Lokal di Android Studio
1. Buka folder proyek ini di **Android Studio** (Ladybug atau lebih baru).
2. Tunggu Gradle Sync selesai, lalu pilih **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
