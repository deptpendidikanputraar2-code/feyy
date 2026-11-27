# PUMPAKTAB PWA (Terhubung 1 Database Bersama APK Android)

Folder `pwa/` ini adalah aplikasi web **Progressive Web App (PWA)** yang langsung terhubung ke backend **Google Apps Script + Google Sheets** yang sama dengan APK Android PUMPAKTAB.

## Fitur Utama
- **Login & Registrasi Multi-Role** (`Admin`, `Panitia`, `Penyimak`, `Korektor`, `Wali Kelas`) — mendukung kata sandi default (`123`) maupun akun registrasi SHA-256 dari APK.
- **Dashboard & Analitik**: Progres Muhafadzoh (J/M/R/G), Taftisy (Tam/Naqish/Ghoib), filter Fase (Pra/Utama/Remidi), Gender, Kelas, dan peringkat kelas.
- **Penilaian**: Input Muhafadzoh (auto-hitung Al-Bayan) dan ceklis Taftisy Kitab dengan simpan batch langsung ke Sheets.
- **Data Santri & Cetak Kartu QR**: Kartu QR kompatibel 100% antara APK dan PWA.
- **Absensi Cepat Multi-Barcode & Waktu Otomatis**:
  - Kamera multi-scan simultan (`BarcodeDetector` + fallback `jsQR` + Scanner USB/Bluetooth).
  - Feedback warna, inisial, nada audio, getar, dan suara nama Indonesia berbeda untuk setiap santri.
  - Deteksi jam scan otomatis (`HH:mm:ss`) & status **Telat** otomatis sesuai batas waktu yang diatur **Admin** (sinkron ke sheet `Settings`).
  - Rekap Absensi Santri & Petugas (Jam Scan, Rata-rata Jam, Total Menit Telat, Salin WA, Cetak/PDF).
- **Jadwal, Petugas, Juknis PDF (Upload Drive), Keuangan, Surat & Pengingat, Feed Pengumuman (Upload Foto Drive, Like, Komentar), Mode Offline & Antrean Sinkronisasi**.

## Cara Publikasi Online (Gratis, 1 Menit)
Agar kamera QR dan fitur **Install ke Layar Utama (PWA)** berjalan, hosting harus menggunakan **HTTPS**:

1. **Netlify Drop (Paling Cepat)**:
   - Buka [app.netlify.com/drop](https://app.netlify.com/drop)
   - Tarik & lepas folder `pwa/` ke halaman tersebut.
   - Selesai! Link HTTPS langsung aktif dan bisa di-install dari Chrome/Safari HP maupun laptop.
2. **GitHub Pages / Vercel / Cloudflare Pages**:
   - Upload isi folder `pwa/` ke repository lalu aktifkan Pages.

## Mengubah URL Backend Apps Script
URL Apps Script bawaan sudah terpasang. Jika Anda membuat deployment Apps Script baru:
1. Deploy ulang Apps Script sebagai **Web App** → *Execute as: Me* → *Who has access: Anyone*.
2. Salin URL `/exec` lalu masukkan di menu **Pengaturan → URL Web App Google Apps Script** (atau di menu *Atur URL Backend* pada halaman Login).
