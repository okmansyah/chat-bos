# Chat Bos

Chat jaringan lokal (LAN/WiFi) sederhana: **Bos** mengirim pesan singkat (mis. `utara 150`) dari HP, semua laptop client menampilkannya di strip kecil di taskbar.

## Isi
Versi 2 memakai **MQTT** (Eclipse Paho + amqtt) agar stabil:
- `pc/chat_tray.py` — laptop: menjalankan broker MQTT (port 1883) + strip di taskbar yang menampilkan pesan Bos.
- `app/` — APK HP (pengirim): isi IP laptop, ketik pesan → terkirim (sambung ulang otomatis, pesan saat putus ditahan lalu dikirim).
- `pc/chat.py` — versi lama (TCP port 5000), tidak dipakai lagi.
- `pc/buat_exe.bat` — membuat `ChatBos.exe` dari `chat_tray.py`.

## Unduh APK
Lihat tab **Releases** — file `ChatBos-Server.apk` dibuat otomatis oleh GitHub Actions setiap ada perubahan.

Pengembang: Okmansyah
