#!/usr/bin/env python3
"""Client tampilan saja — strip kecil di taskbar menampilkan pesan dari Bos (server).

- Strip di taskbar (dekat ikon baterai/jam): pesan terakhir dari server
- Klik strip         : buka / tutup riwayat pesan
- Ikon tray          : klik kanan -> Keluar
- Atur posisi strip  : GESER (jarak dari tepi kanan layar)

Perlu  : pip install pystray pillow
Jalankan: python chat_tray.py [IP] [nama]
"""
import os, socket, sys, threading, time, queue
import tkinter as tk
from tkinter import simpledialog, messagebox
import pystray
from PIL import Image, ImageDraw

PORT = 5000
LEBAR, TINGGI = 280, 300      # jendela riwayat
MINI_LEBAR = 55               # lebar strip (tetap); pesan lama bergeser ke kiri lalu terpotong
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

LOG = os.path.join(FOLDER, "chat_error.log")

def catat(teks):
    try:
        with open(LOG, "a", encoding="utf-8") as f:
            f.write(time.strftime("%Y-%m-%d %H:%M:%S ") + teks + "\n")
    except OSError:
        pass

def catat_error():
    import traceback
    catat(traceback.format_exc())

# error tak terduga di mana pun ikut dicatat (supaya tahu kenapa aplikasi tertutup)
sys.excepthook = lambda t, v, tb: catat("CRASH " + "".join(__import__("traceback").format_exception(t, v, tb)))
threading.excepthook = lambda a: catat("CRASH thread " + "".join(
    __import__("traceback").format_exception(a.exc_type, a.exc_value, a.exc_traceback)))

root = tk.Tk()
root.withdraw()
root.report_callback_exception = lambda t, v, tb: catat("CRASH tk " + "".join(
    __import__("traceback").format_exception(t, v, tb)))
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
# dua baris: kata pertama di atas, sisanya di bawah (contoh "utara 150").
# Pesan baru di kanan, pesan lama bergeser ke kiri (huruf rata, jarak 1 spasi).
import tkinter.font as tkfont
HURUF = tkfont.Font(root=root, family="Consolas", size=9, weight="bold")
label = tk.Label(mini, text="", bg=WARNA, fg="#ffffff", font=HURUF, anchor="e", justify="left")
label.pack(expand=True, fill="both", padx=3)
label2 = tk.Label(mini, text="", bg=WARNA, fg="#ffffff", font=HURUF, anchor="e", justify="left")
label2.pack(expand=True, fill="both", padx=3)
mini.pack_propagate(False)        # ukuran strip tetap, teks yang kepanjangan terpotong di kiri
daftar = []                       # [(atas, bawah), ...] dari lama ke baru
posisi = {"x_kanan": 0, "y": 0, "tinggi": 44}

# ---------- Status koneksi: hanya muncul saat kursor di atas strip ----------
status = f"Terhubung ke {ip}"
tip = tk.Toplevel(root)
tip.overrideredirect(True)
tip.attributes("-topmost", True)
tip.withdraw()
tip_label = tk.Label(tip, bg="#333", fg="white", font=("Segoe UI", 8), padx=6, pady=2)
tip_label.pack()

def tip_muncul(_=None):
    tip_label.config(text=f"{status}  •  {jumlah_pesan[0]} pesan diterima")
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
    posisi.update(x_kanan=lw - GESER, y=bwh, tinggi=tb)
    atur_lebar(MINI_LEBAR)

def atur_lebar(lebar):
    """Lebar strip mengikuti isi; tepi kanan tetap di tempat."""
    mini.geometry(f"{lebar}x{posisi['tinggi']}+{posisi['x_kanan'] - lebar}+{posisi['y']}")

def susun(kolom):
    atas = bawah = ""
    for a, b in kolom:
        w = max(len(a), len(b))
        atas += a.ljust(w) + " "
        bawah += b.ljust(w) + " "
    return atas.rstrip(), bawah.rstrip()

def tampil(teks):
    layar.config(state="normal")
    layar.insert("end", teks + "\n")
    layar.see("end")
    layar.config(state="disabled")
    isi = teks[4:].strip() if teks.startswith("Bos:") else teks
    a, _, b = isi.partition(" ")
    daftar.append((a, b.strip()))
    del daftar[:-20]                          # simpan 20 pesan terakhir saja
    atas, bawah = susun(daftar)
    w = max(len(atas), len(bawah))            # rata kanan: pesan terbaru di ujung kanan
    label.config(text=atas.ljust(w))
    label2.config(text=bawah.ljust(w))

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
    root.withdraw() if terlihat() else tampilkan()

for w in (mini, label, label2):
    w.bind("<Button-1>", lambda e: buka_tutup())

hidup = True

def tutup_sock():
    try: sock.close()
    except OSError: pass

def keluar():
    global hidup
    hidup = False
    ikon.stop()
    tutup_sock()
    root.destroy()

def ganti_ip():
    global ip
    baru = simpledialog.askstring("Chat", "IP server baru:", initialvalue=ip)
    if baru and baru.strip() != ip:
        ip = baru.strip()
        simpan_config(ip, nama)
        tutup_sock()                     # koneksi lama diputus, otomatis sambung ke IP baru

perintah = queue.Queue()
ikon = pystray.Icon("chat", IKON_BIASA, f"Chat - {nama}", menu=pystray.Menu(
    pystray.MenuItem("Buka / tutup riwayat", lambda: perintah.put(buka_tutup), default=True),
    pystray.MenuItem("Ganti IP server", lambda: perintah.put(ganti_ip)),
    pystray.MenuItem("Keluar", lambda: perintah.put(keluar)),
))

# ---------- Terima pesan ----------
pesan_masuk = queue.Queue()
def keepalive(s):
    """Deteksi cepat kalau HP/WiFi mati (Windows: cek tiap 10 detik)."""
    s.setsockopt(socket.SOL_SOCKET, socket.SO_KEEPALIVE, 1)
    try: s.ioctl(socket.SIO_KEEPALIVE_VALS, (1, 10000, 3000))
    except (AttributeError, OSError): pass

import re
POLA_BOS = re.compile(r"^Bos(?:#(\w+)\.(\d+))?:\s*(.*)$")
terima_terakhir = ["", 0]                 # [sesi server, nomor pesan terakhir]

def terima():
    """Terima pesan; kalau terputus, coba sambung lagi tiap 3 detik selamanya."""
    global sock
    s = sock
    while hidup:
        try:
            keepalive(s)
            s.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
            s.sendall(f"*** {nama} online ***\n".encode())
            pesan_masuk.put(f"[Terhubung ke {ip}]")
            sisa = b""
            s.settimeout(8)                      # server berdetak tiap 1 detik; 8 detik sepi = putus
            terakhir_kirim = time.time()
            ada_detak = False                    # server lama (tanpa detak) tetap didukung
            while hidup:
                try:
                    data = s.recv(1024)
                except socket.timeout:
                    if ada_detak:
                        raise                    # server berdetak tapi diam 8 detik = putus
                    s.sendall(b"\n")             # server lama: cek koneksi dengan kirim detak
                    terakhir_kirim = time.time()
                    continue
                if not data:
                    break
                if b"\n" in data and not data.strip():
                    ada_detak = True
                if time.time() - terakhir_kirim > 2:   # balas detak agar WiFi laptop tetap aktif
                    s.sendall(b"\n")
                    terakhir_kirim = time.time()
                sisa += data
                *baris_baris, sisa = sisa.split(b"\n")
                for baris in baris_baris:
                    teks = baris.decode(errors="ignore").strip()
                    m = POLA_BOS.match(teks)          # hanya pesan dari server
                    if not m:
                        continue
                    sesi, nomor, isi = m.group(1), m.group(2), m.group(3)
                    if nomor:                         # pesan bernomor: lewati yang sudah tampil
                        nomor = int(nomor)
                        if sesi == terima_terakhir[0] and nomor <= terima_terakhir[1]:
                            continue
                        terima_terakhir[:] = [sesi, nomor]
                    pesan_masuk.put("Bos: " + isi)
        except OSError as e:
            if hidup: catat(f"putus dari {ip}: {e!r}")
        else:
            if hidup: catat(f"putus dari {ip}: server menutup koneksi")
        try: s.close()
        except OSError: pass
        while hidup:                             # sambung ulang
            pesan_masuk.put(f"[Terputus — mencoba sambung ke {ip} ...]")
            time.sleep(3)
            try:
                s = socket.create_connection((ip, PORT), timeout=5)
                s.settimeout(None)
                sock = s
                break
            except OSError:
                continue

hitung = 0
def putaran():
    try:
        langkah()
    except Exception:
        catat_error()
    if hidup:
        try: root.after(50, putaran)
        except tk.TclError: pass

jumlah_pesan = [0]

def langkah():
    global hitung, status
    while not perintah.empty():
        perintah.get()()
        if not hidup:                   # sudah keluar
            return
    while not pesan_masuk.empty():
        teks = pesan_masuk.get()
        if teks.startswith("["):            # pesan status, bukan chat
            status = teks.strip("[]")
            warna = BINGKAI if status.startswith("Terhubung") else "#e53935"
            mini.configure(highlightbackground=warna, highlightcolor=warna)   # merah = terputus
            continue
        tampil(teks)
        jumlah_pesan[0] += 1
    hitung += 1
    if hitung % 10 == 0:                    # jaga strip tetap di atas taskbar
        mini.attributes("-topmost", True)
        mini.lift()

threading.Thread(target=terima, daemon=True).start()
ikon.run_detached()
taruh_mini()
putaran()
try:
    root.mainloop()
except Exception:
    catat_error()
if hidup:
    catat("aplikasi berhenti tanpa menu Keluar")
