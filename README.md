# AutoClip Pro (Android Native)

Aplikasi **AutoClip Pro** gratis (tanpa paywall, tanpa iklan, tanpa watermark paksa) untuk memotong video otomatis, mendeteksi pergantian *scene*, mengubah rasio aspek (`9:16`, `16:9`, `1:1`), menambahkan subtitle & watermark opsional, merender hingga **1080p HD**, dan menyimpannya langsung ke **Galeri perangkat (MediaStore)**.

> **Catatan Arsitektur Penting:**  
> Proyek ini dibangun sebagai aplikasi **Android Native (Kotlin + Jetpack Compose + AndroidX Media3 Transformer + Room SQLite + DataStore)** sesuai lingkungan build Android AI Studio (bukan Flutter / `ffmpeg_kit_flutter`). Media3 Transformer menjalankan *hardware-accelerated video clipping, center-crop, scaling, bitrate/codec encoding (H.264/H.265), dan overlay burn-in* langsung di perangkat Android.

---

## Fitur Utama

1. **Beranda (`HomeScreen`)**
   - Input link dengan **deteksi platform otomatis** (`YouTube`, `TikTok`, `Instagram`).
   - **Analyze Link** memanggil endpoint **oEmbed publik asli** untuk YouTube & TikTok (menampilkan judul, kreator, dan thumbnail asli).
   - **Video Lokal** menggunakan **Android Photo Picker** (tanpa izin baca galeri penuh) sehingga pengguna dapat memotong video apa pun **100% langsung di perangkat**.
   - Impor subtitle **`.SRT` asli** atau ketik subtitle manual sebelum render.
2. **Pengaturan Lengkap (`SettingsScreen`)**
   - Auto Clip Mode: On/Off + Metode (`Durasi Tetap` / `Deteksi Scene` nyata antar frame / `Highlight AI`*).
   - Rasio Aspek: `9:16`, `16:9`, `1:1` (setara filter `scale=W:H:force_original_aspect_ratio=increase,crop=W:H`).
   - Resolusi Output: `1080p HD` (default), `720p`, `480p`.
   - Auto Subtitle: On/Off, bahasa (`Indonesia`, `English`, `Otomatis`), font, ukuran, warna, posisi (`Atas`/`Tengah`/`Bawah`), background, **plus live preview**.
   - Jumlah clip: `1 / 3 / 5 / 10`.
   - Durasi clip: `15s / 30s / 60s / Custom (5–180s)`.
   - Watermark: default **MATI** (opsional teks kustom + logo gambar).
   - Encoding: Codec `H.264` / `H.265`, bitrate `2–12 Mbps`, format `MP4` / `MOV`.
   - Folder output galeri: `Movies/AutoClipPro`, `Movies/Clips`, `DCIM/AutoClipPro`, toggle Auto Save.
   - URL **Backend Lokal Opsional** (`yt-dlp` + `faster-whisper`) + tombol Tes Koneksi.
   - Tema: `Gelap`, `Terang`, `Sistem`.
3. **Halaman Proses (`ProcessScreen`)**
   - Stepper real-time: **Siapkan → Analisis → Potong → Subtitle → Render → Simpan**.
   - Log proses real-time + preview video hasil render memakai **Media3 ExoPlayer**.
   - Tombol **Simpan ke Galeri** (MediaStore + notifikasi `"Clip berhasil disimpan ✅"`) dan **Bagikan**.
4. **Riwayat (`HistoryScreen`)**
   - Database lokal **Room (SQLite)** dengan filter platform, rasio aspek, tanggal, dan pencarian.
   - Aksi lengkap: **Putar**, **Bagikan**, **Edit Ulang**, **Hapus**.
5. **Profil (`ProfileScreen`)**
   - Statistik nyata dari Room DB, toggle tema cepat, status izin runtime, spesifikasi endpoint backend opsional, dan **Disclaimer Hak Cipta & ToS Platform**.

> \* **Catatan Fitur AI:** Karena setup Firebase ditolak pada sesi ini, fitur **Highlight AI** dan **Auto Subtitle AI** saat ini memakai placeholder yang diberi label jelas (melalui antarmuka `AiClipRepository`). Anda tetap dapat memakai **Deteksi Scene nyata on-device**, **impor `.SRT`**, **subtitle manual**, atau menghubungkan backend **`yt-dlp` + `faster-whisper`** sendiri.

---

## Struktur Folder Utama

```
app/src/main/java/com/example/
├── MainActivity.kt
├── data/
│   ├── ai/AiClipRepository.kt
│   ├── local/ (AppDatabase, ClipDao, ClipEntity, ClipRepository, SettingsRepository)
│   ├── model/Models.kt
│   └── remote/LinkMetadataService.kt
├── media/
│   ├── SrtParser.kt
│   ├── SubtitleOverlayRenderer.kt
│   ├── VideoAnalyzer.kt
│   └── VideoProcessor.kt
└── ui/
    ├── components/CommonComponents.kt
    ├── screens/ (HomeScreen, ProcessScreen, SettingsScreen, HistoryScreen, ProfileScreen)
    ├── theme/ (Color, Theme, Type)
    └── viewmodel/AutoClipViewModel.kt
```

---

## Build & Install APK

```bash
# Build APK Debug
./gradlew :app:assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# Build APK Release (setelah konfigurasi keystore)
./gradlew :app:assembleRelease
```

---

## Backend Opsional (`yt-dlp` + `faster-whisper` FastAPI)

Android tidak dapat membundel binary Python `yt-dlp`/`faster-whisper` secara langsung dan beberapa platform (seperti Instagram) memblokir akses oEmbed publik. Jika Anda ingin mengunduh & mentranskripsi langsung dari link YouTube/TikTok/Instagram, jalankan server lokal Python berikut di PC/VPS:

```python
# server.py — pip install fastapi uvicorn yt-dlp faster-whisper
from fastapi import FastAPI, HTTPException
from fastapi.responses import FileResponse
from pydantic import BaseModel
import yt_dlp, tempfile, os
from faster_whisper import WhisperModel

app = FastAPI()
whisper_model = WhisperModel("small", compute_type="int8")

class UrlReq(BaseModel):
    url: str
    language: str = "id"

@app.get("/health")
def health():
    return {"status": "ok"}

@app.post("/api/analyze")
def analyze(req: UrlReq):
    with yt_dlp.YoutubeDL({"quiet": True, "skip_download": True}) as ydl:
        info = ydl.extract_info(req.url, download=False)
        return {
            "title": info.get("title"),
            "uploader": info.get("uploader"),
            "thumbnail": info.get("thumbnail"),
            "duration": info.get("duration", 0),
            "width": info.get("width", 1920),
            "height": info.get("height", 1080),
        }

@app.post("/api/download")
def download(req: UrlReq):
    tmp = tempfile.mkdtemp()
    out = os.path.join(tmp, "video.mp4")
    opts = {"format": "best[ext=mp4]/best", "outtmpl": out, "quiet": True}
    with yt_dlp.YoutubeDL(opts) as ydl:
        ydl.download([req.url])
    if not os.path.exists(out):
        raise HTTPException(500, "Download gagal")
    return FileResponse(out, media_type="video/mp4", filename="video.mp4")

@app.post("/api/transcribe")
def transcribe(req: UrlReq):
    tmp = tempfile.mkdtemp()
    audio = os.path.join(tmp, "audio.m4a")
    opts = {"format": "bestaudio/best", "outtmpl": audio, "quiet": True}
    with yt_dlp.YoutubeDL(opts) as ydl:
        ydl.download([req.url])
    lang = None if req.language == "auto" else req.language
    segments, _ = whisper_model.transcribe(audio, language=lang)
    return {
        "segments": [
            {"start": s.start, "end": s.end, "text": s.text.strip()}
            for s in segments
        ]
    }
```

Jalankan: `uvicorn server:app --host 0.0.0.0 --port 8000`, lalu masukkan `http://<IP-LAN-ANDA>:8000` di **Pengaturan → Backend Lokal Opsional**.

---

## Disclaimer Hak Cipta

AutoClip Pro hanya ditujukan untuk memproses video milik sendiri, konten Creative Commons, atau konten yang memiliki izin dari pemilik hak cipta. Pengguna bertanggung jawab penuh mematuhi Terms of Service YouTube, TikTok, dan Instagram.
