# SipilNusa — Aplikasi Teknik Sipil, SNI, RAB & Arsitek 7D

Aplikasi Android berbasis Kotlin & Jetpack Compose untuk perhitungan struktur Beton & Baja sesuai SNI, generator desain otomatis dari denah & kamera (Firebase Storage + AI), desain bangunan lengkap ke RAB & Excel/PDF, simulator BIM 7D, dan studio video walkthrough 3D.

## Cara Build & Download APK dari GitHub

1. **Push proyek ke GitHub** dari menu **Settings → Push to GitHub** di Google AI Studio (buat repositori baru atau pilih repositori Anda, misalnya `saptanayakautama805-del/SIPIL`).
2. **Tunggu GitHub Actions selesai berjalan** (buka tab **Actions** pada repositori GitHub Anda — workflow **Build & Release SipilNusa APK** akan berjalan otomatis setiap kali ada `push`, atau bisa dijalankan manual melalui tombol **Run workflow**).
3. **Download file APK langsung**:
   - **Cara Paling Mudah (Langsung `.apk`)**: Buka tab **Releases** di halaman kanan repositori GitHub Anda (atau akses `/releases/latest`), lalu klik **`SipilNusa-latest.apk`** di bagian **Assets** untuk langsung mengunduh & memasang di HP Android.
   - **Melalui Actions Artifacts**: Buka tab **Actions** → pilih workflow run terbaru → bagian **Artifacts** → unduh **`SipilNusa-APK`**.
