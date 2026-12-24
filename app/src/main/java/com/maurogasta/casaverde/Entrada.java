package com.maurogasta.casaverde;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebView;

import java.security.MessageDigest;

/**
 * Entrar una sola vez para todas las apps (24-dic-2026, Mauro: «es el widget que las loguea haciendo el registro una sola vez… si es
 * necesario la confirmación de mail se avisa en la apk a la que se intenta acceder»).
 *
 * Al abrir se le pide a Timón (si está en este teléfono y es el de verdad: se comprueba su firma) la sesión de ESTA app. Timón contesta sólo si
 * reconoce la firma de esta APK. Si hay una sesión nueva, se la deja a la página y se sigue; si falta algo (confirmar el mail, que aprueben el
 * pedido), se muestra el aviso que escribió Timón. Cada sesión se usa UNA vez: «Salir» en la página sigue siendo salir.
 * Sin Timón, sin respuesta o con cualquier error, la app abre como siempre. La contraseña no pasa por acá.
 *
 * Es el MISMO archivo en todas las APK del ecosistema (cambia el paquete): PROTOCOLO-APK de `datos-taller`. Del otro lado: CuentasProveedor.kt de `pizarra`.
 */
final class Entrada {
    private static final String TIMON = "com.maurogasta.pizarra";
    private static final Uri PUERTA = Uri.parse("content://com.maurogasta.pizarra.cuentas");
    private static final String HUELLA_TIMON = "2C7E0C295FA95E19FEE276CA73B641A4DAD836CD133FD6F47CC60827A25373FB";
    private static final long ESPERA_MS = 2500;   // Timón suele contestar en milisegundos; si mira la red, la página no espera más que esto

    private Entrada() {}

    /** Abre `destino` (una dirección https propia) ya con la sesión puesta. `yaCargada`: la página está abierta, sólo se recarga si llegó una sesión nueva. */
    static void abrir(final Activity a, final WebView web, final String destino, final boolean yaCargada) {
        final boolean[] cargada = { yaCargada };
        if (!esTimon(a)) { if (!yaCargada) web.loadUrl(destino); return; }
        final Handler h = new Handler(Looper.getMainLooper());
        final SharedPreferences p = a.getSharedPreferences("entrada", Context.MODE_PRIVATE);
        h.postDelayed(new Runnable() { @Override public void run() {
            if (!cargada[0] && !a.isDestroyed()) { cargada[0] = true; web.loadUrl(destino); }
        } }, ESPERA_MS);
        new Thread(new Runnable() { @Override public void run() {
            Bundle r = null;
            try {
                Bundle e = new Bundle(); e.putLong("usada", p.getLong("usada", 0));
                r = a.getContentResolver().call(PUERTA, "sesion", destino, e);
            } catch (Throwable ignorado) { /* un Timón viejo, o el teléfono no lo deja arrancar: se entra como siempre */ }
            final Bundle b = r;
            h.post(new Runnable() { @Override public void run() {
                if (a.isDestroyed() || a.isFinishing()) return;
                String pagina = b == null ? null : b.getString("pagina");
                if (pagina != null) {
                    p.edit().putLong("usada", b.getLong("cuando")).apply();
                    cargada[0] = true;
                    // Una dirección del mismo sitio que no es la de destino: así seguir a `destino` es siempre abrir una página nueva.
                    web.loadDataWithBaseURL(Uri.parse(destino).buildUpon().path("/entrada-timon").clearQuery().fragment(null).build().toString(), pagina, "text/html", "utf-8", null);
                } else if (!cargada[0]) { cargada[0] = true; web.loadUrl(destino); }
                avisar(a, p, b == null ? "" : b.getString("aviso", ""));
            } });
        } }, "entrada").start();
    }

    private static void avisar(Activity a, final SharedPreferences p, final String texto) {
        if (texto.isEmpty() || texto.equals(p.getString("callado", ""))) return;
        new AlertDialog.Builder(a).setMessage(texto).setPositiveButton("Entendi", null)
            .setNeutralButton("Não avisar mais", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int n) {
                p.edit().putString("callado", texto).apply();
            } }).show();
    }

    @SuppressWarnings("deprecation")
    private static boolean esTimon(Context c) {
        try {
            PackageManager pm = c.getPackageManager();
            Signature[] f;
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo i = pm.getPackageInfo(TIMON, PackageManager.GET_SIGNING_CERTIFICATES);
                f = i.signingInfo == null ? null : i.signingInfo.getApkContentsSigners();
            } else f = pm.getPackageInfo(TIMON, PackageManager.GET_SIGNATURES).signatures;
            if (f == null || f.length != 1) return false;
            StringBuilder s = new StringBuilder();
            for (byte x : MessageDigest.getInstance("SHA-256").digest(f[0].toByteArray())) s.append(String.format("%02X", x));
            return HUELLA_TIMON.contentEquals(s);
        } catch (Exception e) { return false; }   // no está instalado
    }
}
