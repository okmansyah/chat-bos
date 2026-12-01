package id.okman.chatbos;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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

import org.eclipse.paho.client.mqttv3.DisconnectedBufferOptions;
import org.eclipse.paho.client.mqttv3.IMqttActionListener;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.IMqttToken;
import org.eclipse.paho.client.mqttv3.MqttAsyncClient;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Chat Bos — pengirim (HP). Mengirim pesan ke broker MQTT di laptop (port 1883).
 * MQTT (Eclipse Paho): sambung ulang otomatis, pesan saat terputus ditahan lalu dikirim begitu tersambung.
 */
public class MainActivity extends Activity {
    private static final String TOPIK = "chatbos/pesan";
    private static final int PORT = 1883;
    private static final Charset UTF8 = Charset.forName("UTF-8");

    private static final int BIRU = Color.parseColor("#1e88e5");
    private static final int GELAP = Color.parseColor("#121212");
    private static final int HIJAU = Color.parseColor("#66bb6a");
    private static final int MERAH = Color.parseColor("#ef5350");

    private EditText inputIp, input;
    private TextView teksStatus, teksLog;
    private ScrollView gulir;
    private SharedPreferences pref;

    private MqttAsyncClient mqtt;
    private final List<String> antre = new ArrayList<>();   // pesan yang belum terkirim
    private final String sesi = Long.toString(System.currentTimeMillis() / 1000 % 100000);
    private int nomor = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        pref = getSharedPreferences("chatbos", MODE_PRIVATE);
        setContentView(buatTampilan());
        String ip = pref.getString("ip", "");
        inputIp.setText(ip);
        if (ip.length() > 0) sambung(ip);
        else status("Isi IP laptop lalu ketuk Sambung", MERAH);
    }

    // ---------------- MQTT ----------------
    private synchronized void sambung(String ip) {
        putus();
        try {
            String id = "chatbos-hp-" + sesi;
            mqtt = new MqttAsyncClient("tcp://" + ip + ":" + PORT, id, new MemoryPersistence());
            mqtt.setCallback(new MqttCallbackExtended() {
                public void connectComplete(boolean ulang, String uri) {
                    status("Terhubung ke laptop " + uri.replace("tcp://", ""), HIJAU);
                    kirimAntrean();
                }
                public void connectionLost(Throwable t) {
                    status("Terputus — menyambung ulang ...", MERAH);
                }
                public void messageArrived(String t, MqttMessage m) { }
                public void deliveryComplete(IMqttDeliveryToken tok) { }
            });
            MqttConnectOptions opsi = new MqttConnectOptions();
            opsi.setAutomaticReconnect(true);
            opsi.setCleanSession(true);
            opsi.setKeepAliveInterval(15);
            opsi.setConnectionTimeout(5);
            opsi.setMaxReconnectDelay(5000);
            mqtt.setBufferOpts(buffer());
            status("Menyambung ke " + ip + " ...", Color.parseColor("#ffca28"));
            mqtt.connect(opsi, null, new IMqttActionListener() {
                public void onSuccess(IMqttToken t) { }
                public void onFailure(IMqttToken t, Throwable e) {
                    status("Gagal tersambung ke " + ip + " — cek IP & WiFi. Mencoba lagi ...", MERAH);
                    coba_lagi(ip);
                }
            });
        } catch (Exception e) {
            status("IP tidak valid: " + e.getMessage(), MERAH);
        }
    }

    /** Percobaan pertama gagal (laptop belum siap): ulangi tiap 3 detik. */
    private void coba_lagi(final String ip) {
        teksStatus.postDelayed(new Runnable() {
            public void run() {
                if (mqtt != null && !mqtt.isConnected() && ip.equals(pref.getString("ip", ""))) sambung(ip);
            }
        }, 3000);
    }

    private DisconnectedBufferOptions buffer() {
        DisconnectedBufferOptions d = new DisconnectedBufferOptions();
        d.setBufferEnabled(true);
        d.setBufferSize(100);
        d.setPersistBuffer(false);
        d.setDeleteOldestMessages(true);
        return d;
    }

    private synchronized void putus() {
        if (mqtt == null) return;
        try { mqtt.disconnectForcibly(500); } catch (Exception ignored) { }
        try { mqtt.close(); } catch (Exception ignored) { }
        mqtt = null;
    }

    private synchronized void terbitkan(String payload) {
        try {
            if (mqtt == null) throw new IllegalStateException("belum tersambung");
            MqttMessage m = new MqttMessage(payload.getBytes(UTF8));
            m.setQos(1);
            m.setRetained(true);
            mqtt.publish(TOPIK, m);
        } catch (Exception e) {
            synchronized (antre) { antre.add(payload); }   // dikirim saat tersambung lagi
        }
    }

    private void kirimAntrean() {
        List<String> salin;
        synchronized (antre) { salin = new ArrayList<>(antre); antre.clear(); }
        for (String p : salin) terbitkan(p);
    }

    private void kirim() {
        String s = input.getText().toString().trim();
        if (s.length() == 0) return;
        nomor++;
        terbitkan(sesi + "." + nomor + "|" + s);
        String jam = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        teksLog.append(jam + "  " + s + "\n");
        gulir.post(new Runnable() { public void run() { gulir.fullScroll(View.FOCUS_DOWN); } });
        input.setText("");
    }

    private void status(final String s, final int warna) {
        runOnUiThread(new Runnable() {
            public void run() { teksStatus.setText(s); teksStatus.setTextColor(warna); }
        });
    }

    @Override
    protected void onDestroy() {
        putus();
        super.onDestroy();
    }

    // ---------------- Tampilan ----------------
    private View buatTampilan() {
        int p = dp(14);
        LinearLayout akar = new LinearLayout(this);
        akar.setOrientation(LinearLayout.VERTICAL);
        akar.setBackgroundColor(GELAP);
        akar.setPadding(p, p, p, p);

        akar.addView(teks("Chat Bos  v" + versi(), 22, Color.WHITE, true));

        // IP laptop server
        LinearLayout kotakIp = new LinearLayout(this);
        kotakIp.setOrientation(LinearLayout.HORIZONTAL);
        kotakIp.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable latar = new GradientDrawable();
        latar.setColor(Color.parseColor("#0d47a1"));
        latar.setCornerRadius(dp(10));
        kotakIp.setBackground(latar);
        kotakIp.setPadding(dp(12), dp(6), dp(8), dp(6));

        LinearLayout kolom = new LinearLayout(this);
        kolom.setOrientation(LinearLayout.VERTICAL);
        kolom.addView(teks("IP laptop (lihat di ikon Chat Bos laptop):", 12, Color.parseColor("#bbdefb"), false));
        inputIp = new EditText(this);
        inputIp.setTextColor(Color.WHITE);
        inputIp.setTextSize(24);
        inputIp.setTypeface(Typeface.DEFAULT_BOLD);
        inputIp.setHint("192.168.0.xxx");
        inputIp.setHintTextColor(Color.parseColor("#90caf9"));
        inputIp.setSingleLine(true);
        inputIp.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
        kolom.addView(inputIp);
        kotakIp.addView(kolom, new LinearLayout.LayoutParams(0, -2, 1f));

        Button tSambung = new Button(this);
        tSambung.setText("Sambung");
        tSambung.setTextColor(Color.WHITE);
        tSambung.setBackgroundColor(BIRU);
        tSambung.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String ip = inputIp.getText().toString().trim();
                if (ip.length() == 0) return;
                pref.edit().putString("ip", ip).apply();
                sambung(ip);
            }
        });
        kotakIp.addView(tSambung);
        LinearLayout.LayoutParams lpIp = new LinearLayout.LayoutParams(-1, -2);
        lpIp.topMargin = dp(10);
        akar.addView(kotakIp, lpIp);

        teksStatus = teks("-", 14, Color.LTGRAY, true);
        teksStatus.setPadding(0, dp(8), 0, 0);
        akar.addView(teksStatus);

        gulir = new ScrollView(this);
        teksLog = teks("", 15, Color.parseColor("#e0e0e0"), false);
        teksLog.setTypeface(Typeface.MONOSPACE);
        gulir.addView(teksLog);
        GradientDrawable kotak = new GradientDrawable();
        kotak.setColor(Color.parseColor("#1e1e1e"));
        kotak.setCornerRadius(dp(8));
        gulir.setBackground(kotak);
        gulir.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout.LayoutParams lpLog = new LinearLayout.LayoutParams(-1, 0, 1f);
        lpLog.topMargin = dp(10);
        lpLog.bottomMargin = dp(10);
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
                if (e == null || e.getAction() == KeyEvent.ACTION_DOWN) kirim();
                return true;
            }
        });
        baris.addView(input, new LinearLayout.LayoutParams(0, -2, 1f));
        Button tKirim = new Button(this);
        tKirim.setText("Kirim");
        tKirim.setTextColor(Color.WHITE);
        tKirim.setBackgroundColor(BIRU);
        tKirim.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { kirim(); }
        });
        LinearLayout.LayoutParams lpT = new LinearLayout.LayoutParams(-2, -2);
        lpT.leftMargin = dp(8);
        baris.addView(tKirim, lpT);
        akar.addView(baris);

        TextView kredit = teks("Pengembang: Okmansyah", 11, Color.parseColor("#666666"), false);
        kredit.setGravity(Gravity.CENTER);
        akar.addView(kredit);
        return akar;
    }

    private String versi() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (Exception e) { return "?"; }
    }

    private TextView teks(String s, int sp, int warna, boolean tebal) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(warna);
        if (tebal) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
