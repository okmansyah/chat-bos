# Chat Bos

Chat jaringan lokal (LAN/WiFi) sederhana: **Bos** mengirim pesan singkat (mis. `utara 150`) dari HP, semua laptop client menampilkannya di strip kecil di taskbar.

## Isi
- `app/` — APK server Android (Java). Buka aplikasi → server jalan di port 5000, IP HP tampil, ketik pesan → terkirim ke semua client.
- `pc/chat.py` — server/client versi Python (cmd).
- `pc/chat_tray.py` — client laptop: strip di taskbar, hanya menampilkan pesan Bos.
- `pc/buat_exe.bat` — membuat `ChatBos.exe` dari `chat_tray.py`.

## Unduh APK
Lihat tab **Releases** — file `ChatBos-Server.apk` dibuat otomatis oleh GitHub Actions setiap ada perubahan.

Pengembang: Okmansyah
