#!/usr/bin/env python3
"""Chat minimalis via jaringan (LAN/WiFi).

Server : python chat.py server
Client : python chat.py <IP_SERVER> <nama>
Keluar : ketik /keluar
"""
import os, socket, sys, threading, time

PORT = 5000

def server():
    s = socket.socket()
    s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    s.bind(("0.0.0.0", PORT))
    s.listen()
    klien = []
    print(f"Server jalan di port {PORT}. IP komputer ini: {socket.gethostbyname(socket.gethostname())}")

    def tangani(c):
        while True:
            try:
                data = c.recv(1024)
            except OSError:
                data = b""
            if not data:
                break
            teks = data.decode(errors="ignore").strip()
            if teks:                       # abaikan detak (baris kosong)
                print(teks)
            for k in list(klien):          # kirim ke semua klien lain
                if k is not c:
                    try: k.sendall(data)
                    except OSError: pass
        klien.remove(c)
        c.close()

    def terima_klien():
        while True:
            c, alamat = s.accept()
            klien.append(c)
            print(f"[+] {alamat[0]} bergabung")
            threading.Thread(target=tangani, args=(c,), daemon=True).start()

    threading.Thread(target=terima_klien, daemon=True).start()

    def detak():                           # tiap 1 detik, jaga WiFi tetap aktif
        while True:
            time.sleep(1)
            for k in list(klien):
                try: k.sendall(b"\n")
                except OSError: pass
    threading.Thread(target=detak, daemon=True).start()
    print("Ketik pesan untuk semua client, Enter untuk kirim.")
    while True:                            # bos mengetik di sini
        pesan = input()
        if pesan.strip():
            for k in list(klien):
                try: k.sendall(f"Bos: {pesan}\n".encode())
                except OSError: pass

def pojok_kanan_bawah(lebar=420, tinggi=300):
    """Windows: kecilkan jendela cmd & taruh di kanan bawah, di atas taskbar."""
    try:
        import ctypes
        from ctypes import wintypes
        u = ctypes.windll.user32          # gagal di luar Windows -> lewati
        os.system("title Chat & mode con: cols=50 lines=15")
        r = wintypes.RECT()
        u.SystemParametersInfoW(48, 0, ctypes.byref(r), 0)   # area kerja tanpa taskbar
        hwnd = ctypes.windll.kernel32.GetConsoleWindow()
        u.MoveWindow(hwnd, r.right - lebar, r.bottom - tinggi, lebar, tinggi, True)
    except Exception:
        pass   # bukan Windows: biarkan apa adanya

def client(ip, nama):
    pojok_kanan_bawah()
    s = socket.create_connection((ip, PORT))
    print(f"Terhubung ke {ip}. Ketik pesan, /keluar untuk berhenti.")

    def terima():
        while True:
            data = s.recv(1024)
            if not data:
                print("Koneksi terputus."); break
            print("\r" + data.decode(errors="ignore").strip() + "\n> ", end="")

    threading.Thread(target=terima, daemon=True).start()
    s.sendall(f"*** {nama} bergabung ***\n".encode())
    while True:
        pesan = input("> ")
        if pesan == "/keluar":
            break
        if pesan:
            s.sendall(f"{nama}: {pesan}\n".encode())
    s.close()

if __name__ == "__main__":
    if len(sys.argv) >= 2 and sys.argv[1] == "server":
        server()
    elif len(sys.argv) >= 2:
        client(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else "Anonim")
    else:
        print(__doc__)
