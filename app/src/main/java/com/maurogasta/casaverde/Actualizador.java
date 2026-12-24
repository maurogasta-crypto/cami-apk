package com.maurogasta.casaverde;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Averigua si hay una APK más nueva: lee version.json del release «ultimo» del repo (público) y lo compara con la compilación instalada.
 * Si hay una nueva, ofrece descargarla (la baja el navegador y Android la instala encima, porque lleva la misma firma).
 * Android no deja actualizar una APK de afuera sin que la persona toque «Instalar»: por eso es un aviso con botón, no algo silencioso.
 * Automático: al abrir la app, como mucho cada 6 horas. Manual: CasaNativa.buscarActualizacion() (ignora el intervalo).
 */
final class Actualizador {
    private static final long INTERVALO = 6L * 3600 * 1000;
    private static volatile boolean ofrecida = false;

    private Actualizador() {}

    static void buscar(final Activity a, final boolean manual) {
        final SharedPreferences sp = a.getSharedPreferences("actualizador", Context.MODE_PRIVATE);
        long ahora = System.currentTimeMillis();
        if (!manual && ahora - sp.getLong("ultima", 0) < INTERVALO) return;
        new Thread(new Runnable() {
            @Override public void run() {
                int nueva = 0;
                try {
                    String base = "https://github.com/" + BuildConfig.REPO + "/releases/download/ultimo/";
                    HttpURLConnection c = (HttpURLConnection) new URL(base + "version.json").openConnection();
                    c.setConnectTimeout(8000); c.setReadTimeout(8000); c.setInstanceFollowRedirects(true);
                    if (c.getResponseCode() == 200) {
                        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
                        StringBuilder s = new StringBuilder(); String l;
                        while ((l = r.readLine()) != null && s.length() < 500) s.append(l);
                        r.close();
                        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"versionCode\"\\s*:\\s*(\\d+)").matcher(s);
                        if (m.find()) nueva = Integer.parseInt(m.group(1));
                    }
                    c.disconnect();
                    sp.edit().putLong("ultima", System.currentTimeMillis()).apply();
                } catch (Exception e) {
                    if (manual) aviso(a, "Não foi possível ver se há uma versão nova. Tente com conexão.");
                    return;
                }
                if (nueva > BuildConfig.VERSION_CODE) ofrecer(a, "https://github.com/" + BuildConfig.REPO + "/releases/download/ultimo/" + BuildConfig.APK);
                else if (manual) aviso(a, "Você já tem a última versão.");
            }
        }).start();
    }

    private static void aviso(final Activity a, final String t) {
        a.runOnUiThread(new Runnable() { @Override public void run() { Toast.makeText(a, t, Toast.LENGTH_LONG).show(); } });
    }

    private static void ofrecer(final Activity a, final String url) {
        if (ofrecida) return;
        ofrecida = true;
        a.runOnUiThread(new Runnable() {
            @Override public void run() {
                if (a.isFinishing()) { ofrecida = false; return; }
                new AlertDialog.Builder(a)
                    .setTitle("Há uma versão nova")
                    .setMessage("O telefone baixa a versão nova. Quando terminar, toque no arquivo para instalar por cima; nada se perde.")
                    .setPositiveButton("Atualizar", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            ofrecida = false;
                            try { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception e) { /* sin navegador: nada que hacer */ }
                        }
                    })
                    .setNegativeButton("Depois", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { ofrecida = false; }
                    })
                    .setOnCancelListener(new DialogInterface.OnCancelListener() {
                        @Override public void onCancel(DialogInterface d) { ofrecida = false; }
                    })
                    .show();
            }
        });
    }
}
