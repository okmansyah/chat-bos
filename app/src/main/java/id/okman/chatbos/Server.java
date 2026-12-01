package id.okman.chatbos;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.Charset;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Server chat TCP port 5000 — sama protokolnya dengan chat.py (teks per baris, UTF-8). */
public class Server {
    public static final int PORT = 5000;
    private static final Charset UTF8 = Charset.forName("UTF-8");

    public interface Listener {
        void onLog(String baris);
        void onJumlahKlien(int jumlah);
    }

    private static Server instance;
    public static synchronized Server get() {
        if (instance == null) instance = new Server();
        return instance;
    }

    private final List<Socket> klien = new CopyOnWriteArrayList<>();
    private final StringBuilder riwayat = new StringBuilder();
    // pesan bernomor "Bos#sesi.n: isi" — client yang sempat putus menerima ulang pesan yang terlewat
    private final String sesi = Long.toString(System.currentTimeMillis() / 1000 % 100000);
    private final java.util.LinkedList<String> terakhir = new java.util.LinkedList<>();
    private int nomor = 0;
    private volatile Listener listener;
    private ServerSocket server;
    private boolean jalan;

    public synchronized void setListener(Listener l) {
        listener = l;
        if (l != null) l.onJumlahKlien(klien.size());
    }

    public synchronized String getRiwayat() { return riwayat.toString(); }
    public int getJumlahKlien() { return klien.size(); }
    public boolean isJalan() { return jalan; }

    private synchronized void log(String s) {
        riwayat.append(s).append('\n');
        if (riwayat.length() > 20000) riwayat.delete(0, riwayat.length() - 15000);
        Listener l = listener;
        if (l != null) l.onLog(s);
    }

    private void updateJumlah() {
        Listener l = listener;
        if (l != null) l.onJumlahKlien(klien.size());
    }

    public synchronized void mulai() {
        if (jalan) return;
        jalan = true;
        new Thread(new Runnable() {
            public void run() { terimaKlien(); }
        }, "server").start();
        // detak tiap 1 detik: menjaga WiFi HP & laptop tetap "bangun" agar pesan langsung sampai
        new Thread(new Runnable() {
            public void run() {
                byte[] detak = "\n".getBytes(UTF8);
                while (jalan) {
                    try { Thread.sleep(1000); } catch (InterruptedException e) { break; }
                    for (Socket s : klien) tulis(s, detak);
                    updateJumlah();
                }
            }
        }, "detak").start();
    }

    /** Tulis ke satu client; kalau gagal, client dianggap putus. */
    private void tulis(Socket s, byte[] data) {
        try {
            synchronized (s) {
                OutputStream out = s.getOutputStream();
                out.write(data);
                out.flush();
            }
        } catch (Exception e) {
            klien.remove(s);
            try { s.close(); } catch (Exception ignored) { }
        }
    }

    private void terimaKlien() {
        try {
            server = new ServerSocket(PORT);
            server.setReuseAddress(true);
            log("Server jalan di port " + PORT);
            while (jalan) {
                final Socket s = server.accept();
                try { s.setTcpNoDelay(true); s.setKeepAlive(true); } catch (Exception ignored) { }
                synchronized (terakhir) {          // kirim ulang 10 pesan terakhir
                    for (String b : terakhir) tulis(s, b.getBytes(UTF8));
                }
                klien.add(s);
                log("[+] " + s.getInetAddress().getHostAddress() + " bergabung");
                updateJumlah();
                new Thread(new Runnable() {
                    public void run() { tangani(s); }
                }).start();
            }
        } catch (Exception e) {
            if (jalan) log("Server error: " + e.getMessage());
        }
        jalan = false;
    }

    private void tangani(Socket s) {
        try {
            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), UTF8));
            String baris;
            while ((baris = in.readLine()) != null) {
                if (baris.trim().length() > 0) log(baris.trim());
            }
        } catch (Exception ignored) {
        }
        klien.remove(s);
        try { s.close(); } catch (Exception ignored) { }
        log("[-] " + s.getInetAddress().getHostAddress() + " keluar");
        updateJumlah();
    }

    /** Kirim "Bos: pesan" ke semua client (dijalankan di thread terpisah). */
    public void kirim(final String pesan) {
        final byte[] data;
        synchronized (terakhir) {
            nomor++;
            String baris = "Bos#" + sesi + "." + nomor + ": " + pesan + "\n";
            terakhir.add(baris);
            while (terakhir.size() > 10) terakhir.removeFirst();
            data = baris.getBytes(UTF8);
        }
        log("Bos: " + pesan);
        new Thread(new Runnable() {
            public void run() {
                for (Socket s : klien) tulis(s, data);
                updateJumlah();
            }
        }).start();
    }

    public synchronized void berhenti() {
        jalan = false;
        try { if (server != null) server.close(); } catch (Exception ignored) { }
        for (Socket s : klien) { try { s.close(); } catch (Exception ignored) { } }
        klien.clear();
        updateJumlah();
        log("Server berhenti");
    }
}
