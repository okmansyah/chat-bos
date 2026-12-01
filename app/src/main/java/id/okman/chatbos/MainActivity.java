package id.okman.chatbos;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;

public class MainActivity extends Activity implements Server.Listener {
    private TextView teksIp, teksKlien, teksLog;
    private ScrollView gulir;
    private EditText input;

    private static final int BIRU = Color.parseColor("#1e88e5");
    private static final int GELAP = Color.parseColor("#121212");

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
        setContentView(buatTampilan());
        mulaiServer();
    }

    private void mulaiServer() {
        Intent i = new Intent(this, ServerService.class);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
    }

    private View buatTampilan() {
        int p = dp(14);
        LinearLayout akar = new LinearLayout(this);
        akar.setOrientation(LinearLayout.VERTICAL);
        akar.setBackgroundColor(GELAP);
        akar.setPadding(p, p, p, p);

        TextView judul = teks("Chat Bos • Server  v" + versi(), 22, Color.WHITE, true);
        akar.addView(judul);

        // kotak IP besar + tombol salin (untuk diketik di client laptop)
        LinearLayout kotakIp = new LinearLayout(this);
        kotakIp.setOrientation(LinearLayout.HORIZONTAL);
        kotakIp.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable latarIp = new GradientDrawable();
        latarIp.setColor(Color.parseColor("#0d47a1"));
        latarIp.setCornerRadius(dp(10));
        kotakIp.setBackground(latarIp);
        kotakIp.setPadding(dp(12), dp(10), dp(8), dp(10));

        LinearLayout kolomIp = new LinearLayout(this);
        kolomIp.setOrientation(LinearLayout.VERTICAL);
        kolomIp.addView(teks("IP server (isi di client laptop):", 12, Color.parseColor("#bbdefb"), false));
        teksIp = teks("-", 30, Color.WHITE, true);
        teksIp.setTextIsSelectable(true);
        kolomIp.addView(teksIp);
        kotakIp.addView(kolomIp, new LinearLayout.LayoutParams(0, -2, 1f));

        Button salin = new Button(this);
        salin.setText("Salin");
        salin.setTextColor(Color.WHITE);
        salin.setBackgroundColor(BIRU);
        salin.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { salinIp(); }
        });
        kotakIp.addView(salin);

        LinearLayout.LayoutParams lpIp = new LinearLayout.LayoutParams(-1, -2);
        lpIp.topMargin = dp(10);
        lpIp.bottomMargin = dp(6);
        akar.addView(kotakIp, lpIp);

        teksKlien = teks("Client terhubung: 0", 14, Color.parseColor("#bbbbbb"), false);
        akar.addView(teksKlien);

        gulir = new ScrollView(this);
        teksLog = teks("", 14, Color.parseColor("#e0e0e0"), false);
        teksLog.setTypeface(Typeface.MONOSPACE);
        teksLog.setTextIsSelectable(true);
        gulir.addView(teksLog);
        GradientDrawable kotak = new GradientDrawable();
        kotak.setColor(Color.parseColor("#1e1e1e"));
        kotak.setCornerRadius(dp(8));
        gulir.setBackground(kotak);
        gulir.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout.LayoutParams lpLog = new LinearLayout.LayoutParams(-1, 0, 1f);
        lpLog.topMargin = dp(12);
        lpLog.bottomMargin = dp(12);
        akar.addView(gulir, lpLog);

        LinearLayout baris = new LinearLayout(this);
        baris.setOrientation(LinearLayout.HORIZONTAL);
        baris.setGravity(Gravity.CENTER_VERTICAL);

        input = new EditText(this);
        input.setHint("Ketik pesan, mis. utara 150");
        input.setHintTextColor(Color.parseColor("#777777"));
        input.setTextColor(Color.WHITE);
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int id, KeyEvent e) {
                kirim();
                return true;
            }
        });
        baris.addView(input, new LinearLayout.LayoutParams(0, -2, 1f));

        Button tombol = new Button(this);
        tombol.setText("Kirim");
        tombol.setTextColor(Color.WHITE);
        tombol.setBackgroundColor(BIRU);
        tombol.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { kirim(); }
        });
        LinearLayout.LayoutParams lpT = new LinearLayout.LayoutParams(-2, -2);
        lpT.leftMargin = dp(8);
        baris.addView(tombol, lpT);
        akar.addView(baris);

        Button stop = new Button(this);
        stop.setText("Hentikan server & keluar");
        stop.setTextColor(Color.parseColor("#ef9a9a"));
        stop.setBackgroundColor(Color.TRANSPARENT);
        stop.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                stopService(new Intent(MainActivity.this, ServerService.class));
                finishAndRemoveTask();
            }
        });
        akar.addView(stop);

        TextView kredit = teks("Pengembang: Okmansyah", 11, Color.parseColor("#666666"), false);
        kredit.setGravity(Gravity.CENTER);
        akar.addView(kredit);
        return akar;
    }

    private void salinIp() {
        String ip = ipHp();
        teksIp.setText(ip);
        android.content.ClipboardManager cm =
                (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(android.content.ClipData.newPlainText("IP", ip));
        android.widget.Toast.makeText(this, "IP " + ip + " disalin", android.widget.Toast.LENGTH_SHORT).show();
    }

    private void kirim() {
        String s = input.getText().toString().trim();
        if (s.length() == 0) return;
        Server.get().kirim(s);
        input.setText("");
    }

    @Override
    protected void onResume() {
        super.onResume();
        teksIp.setText(ipHp());
        teksLog.setText(Server.get().getRiwayat());
        gulirBawah();
        Server.get().setListener(this);
    }

    @Override
    protected void onPause() {
        Server.get().setListener(null);
        super.onPause();
    }

    @Override
    public void onLog(final String baris) {
        runOnUiThread(new Runnable() {
            public void run() {
                teksLog.append(baris + "\n");
                gulirBawah();
            }
        });
    }

    @Override
    public void onJumlahKlien(final int jumlah) {
        runOnUiThread(new Runnable() {
            public void run() { teksKlien.setText("Client terhubung: " + jumlah); }
        });
    }

    private void gulirBawah() {
        gulir.post(new Runnable() {
            public void run() { gulir.fullScroll(View.FOCUS_DOWN); }
        });
    }

    /** IP WiFi / hotspot HP (IPv4 lokal). */
    public static String ipHp() {
        String cadangan = "tidak ada WiFi";
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) {
                        String nama = ni.getName();
                        if (nama.startsWith("wlan") || nama.startsWith("ap") || nama.startsWith("swlan")) {
                            return a.getHostAddress();
                        }
                        cadangan = a.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) { }
        return cadangan;
    }

    private TextView teks(String s, int sp, int warna, boolean tebal) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(warna);
        if (tebal) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private String versi() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (Exception e) { return "?"; }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
