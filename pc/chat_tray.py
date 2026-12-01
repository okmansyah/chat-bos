#!/usr/bin/env python3
"""Client tampilan saja — strip kecil di taskbar menampilkan pesan dari Bos (server).

- Strip di taskbar (dekat ikon baterai/jam): pesan terakhir dari server
- Klik strip         : buka / tutup riwayat pesan
- Ikon tray          : klik kanan -> Keluar
- Atur posisi strip  : GESER (jarak dari tepi kanan layar)

Perlu  : pip install pystray pillow
Jalankan: python chat_tray.py [IP] [nama]
"""
import os, socket, subprocess, sys, threading, queue
import tkinter as tk
from tkinter import simpledialog, messagebox
import pystray
from PIL import Image, ImageDraw

PORT = 5000
LEBAR, TINGGI = 280, 300      # jendela riwayat
MINI_LEBAR = 55               # lebar strip
GESER = 310                   # jarak strip dari tepi kanan layar (perbesar kalau menutupi ikon tray)
WARNA = "#371b12"             # latar strip = warna taskbar (diambil dari tangkapan layar)
BINGKAI = "#000000"           # warna bingkai

def buat_ikon(ada_pesan=False):
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((4, 8, 60, 46), 10, fill="#1e88e5")
    d.polygon([(16, 44), (16, 60), (30, 44)], fill="#1e88e5")
    for x in (18, 32, 46):
        d.ellipse((x - 4, 23, x + 4, 31), fill="white")
    if ada_pesan:
        d.ellipse((40, 0, 64, 24), fill="#e53935")
    return img

IKON_BIASA, IKON_PESAN = buat_ikon(), buat_ikon(True)

def area_kerja(root):
    try:
        import ctypes
        from ctypes import wintypes
        r = wintypes.RECT()
        ctypes.windll.user32.SystemParametersInfoW(48, 0, ctypes.byref(r), 0)
        return r.right, r.bottom
    except Exception:
        return root.winfo_screenwidth(), root.winfo_screenheight() - 48

# ---------- Koneksi ----------
# IP & nama disimpan di chat_config.txt (baris 1 = IP, baris 2 = nama)
FROZEN = getattr(sys, "frozen", False)          # True kalau jalan sebagai .exe
FOLDER = os.path.dirname(sys.executable if FROZEN else os.path.abspath(__file__))
CONFIG = os.path.join(FOLDER, "chat_config.txt")

def baca_config():
    try:
        baris = open(CONFIG, encoding="utf-8").read().splitlines() + ["", ""]
        return baris[0].strip(), baris[1].strip()
    except OSError:
        return "", ""

def simpan_config(ip, nama):
    try:
        open(CONFIG, "w", encoding="utf-8").write(f"{ip}\n{nama}\n")
    except OSError:
        pass

root = tk.Tk()
root.withdraw()
ip, nama = baca_config()
ip = ip or (sys.argv[1] if len(sys.argv) > 1 else "")
nama = nama or (sys.argv[2] if len(sys.argv) > 2 else "") or \
       (simpledialog.askstring("Chat", "Nama Anda:") or "Anonim")
if not ip:
    ip = simpledialog.askstring("Chat", "IP server:", initialvalue="192.168.0.")
while True:                              # gagal terhubung -> minta IP baru
    if not ip:
        sys.exit()
    try:
        sock = socket.create_connection((ip, PORT), timeout=5)
        sock.settimeout(None)
        break
    except OSError:
        ip = simpledialog.askstring("Chat", f"Gagal terhubung ke {ip}.\nMasukkan IP server yang baru:",
                                    initialvalue=ip)
simpan_config(ip, nama)

# ---------- Jendela riwayat (tersembunyi) ----------
root.title("Pesan dari Bos")
root.minsize(200, 120)
root.attributes("-topmost", True)
root.geometry(f"{LEBAR}x{TINGGI}")
layar = tk.Text(root, state="disabled", wrap="word", font=("Segoe UI", 9))
layar.pack(fill="both", expand=True, padx=3, pady=3)
root.protocol("WM_DELETE_WINDOW", root.withdraw)

# ---------- Strip di taskbar ----------
mini = tk.Toplevel(root)
mini.overrideredirect(True)
mini.attributes("-topmost", True)
mini.configure(bg=WARNA, cursor="hand2", highlightthickness=1,
               highlightbackground=BINGKAI, highlightcolor=BINGKAI)
# dua baris: kata pertama di atas, sisanya di bawah (contoh "utara 150")
label = tk.Label(mini, text="", bg=WARNA, fg="#ffffff", font=("Segoe UI", 9, "bold"))
label.pack(expand=True, fill="both")
label2 = tk.Label(mini, text="", bg=WARNA, fg="#ffffff", font=("Segoe UI", 9, "bold"))
label2.pack(expand=True, fill="both")

# ---------- Status koneksi: hanya muncul saat kursor di atas strip ----------
status = f"Terhubung ke {ip}"
tip = tk.Toplevel(root)
tip.overrideredirect(True)
tip.attributes("-topmost", True)
tip.withdraw()
tip_label = tk.Label(tip, bg="#333", fg="white", font=("Segoe UI", 8), padx=6, pady=2)
tip_label.pack()

def tip_muncul(_=None):
    tip_label.config(text=status)
    tip.update_idletasks()
    x = mini.winfo_rootx() + mini.winfo_width() - tip.winfo_reqwidth()
    y = mini.winfo_rooty() - tip.winfo_reqheight() - 4
    tip.geometry(f"+{max(x, 0)}+{y}")
    tip.deiconify()
    tip.lift()

def tip_hilang(_=None):
    tip.withdraw()

for w in (mini, label, label2):
    w.bind("<Enter>", tip_muncul)
    w.bind("<Leave>", tip_hilang)

def taruh_mini():
    lw, lh = root.winfo_screenwidth(), root.winfo_screenheight()
    _, bwh = area_kerja(root)
    tb = lh - bwh
    if tb < 30:
        tb, bwh = 44, lh - 44
    mini.geometry(f"{MINI_LEBAR}x{tb}+{lw - GESER - MINI_LEBAR}+{bwh}")

def tampil(teks):
    layar.config(state="normal")
    layar.insert("end", teks + "\n")
    layar.see("end")
    layar.config(state="disabled")
    isi = teks[4:].strip() if teks.startswith("Bos:") else teks
    atas, _, bawah = isi.partition(" ")
    label.config(text=atas)
    label2.config(text=bawah.strip())

def terlihat():
    return root.state() != "withdrawn"

def tampilkan():
    _, bwh = area_kerja(root)
    w = root.winfo_width() if root.winfo_width() > 1 else LEBAR
    h = root.winfo_height() if root.winfo_height() > 1 else TINGGI
    root.deiconify()
    root.update_idletasks()
    tepi = max(root.winfo_rootx() - root.winfo_x(), 0)
    judul = max(root.winfo_rooty() - root.winfo_y(), 0) or 31
    x = root.winfo_screenwidth() - GESER - (w + 2 * tepi)
    root.geometry(f"{w}x{h}+{max(x, 0)}+{bwh - h - judul - tepi - 4}")
    root.lift()

def buka_tutup():
    ikon.icon = IKON_BIASA
    root.withdraw() if terlihat() else tampilkan()

for w in (mini, label, label2):
    w.bind("<Button-1>", lambda e: buka_tutup())

def keluar():
    ikon.stop()
    try: sock.close()
    except OSError: pass
    root.destroy()

def ganti_ip():
    baru = simpledialog.askstring("Chat", "IP server baru:", initialvalue=ip)
    if baru and baru.strip() != ip:
        simpan_config(baru.strip(), nama)
        subprocess.Popen([sys.executable] if FROZEN else [sys.executable, os.path.abspath(__file__)])
        keluar()

perintah = queue.Queue()
ikon = pystray.Icon("chat", IKON_BIASA, f"Chat - {nama}", menu=pystray.Menu(
    pystray.MenuItem("Buka / tutup riwayat", lambda: perintah.put(buka_tutup), default=True),
    pystray.MenuItem("Ganti IP server", lambda: perintah.put(ganti_ip)),
    pystray.MenuItem("Keluar", lambda: perintah.put(keluar)),
))

# ---------- Terima pesan ----------
pesan_masuk = queue.Queue()
def terima():
    while True:
        try:
            data = sock.recv(1024)
        except OSError:
            data = b""
        if not data:
            pesan_masuk.put("[koneksi terputus]")
            break
        for baris in data.decode(errors="ignore").splitlines():
            if baris.startswith("Bos:") or baris.startswith("["):   # hanya pesan dari server
                pesan_masuk.put(baris)

hitung = 0
def putaran():
    global hitung, status
    while not perintah.empty():
        perintah.get()()
    if not root.winfo_exists():
        return
    while not pesan_masuk.empty():
        teks = pesan_masuk.get()
        if teks.startswith("["):            # pesan status, bukan chat
            status = teks.strip("[]")
            continue
        tampil(teks)
        ikon.icon = IKON_PESAN
    hitung += 1
    if hitung % 10 == 0:                    # jaga strip tetap di atas taskbar
        mini.attributes("-topmost", True)
        mini.lift()
    root.after(100, putaran)

threading.Thread(target=terima, daemon=True).start()
sock.sendall(f"*** {nama} online ***\n".encode())
ikon.run_detached()
taruh_mini()
putaran()
root.mainloop()
