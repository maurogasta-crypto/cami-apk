package com.maurogasta.casaverde;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

/**
 * El panel de Kamilly dentro de un WebView. Abre la página PUBLICADA, así cada cambio llega sin reinstalar la APK.
 * Sólo cambia la parte de Android (permisos, avisos, cámara) cuando hay que instalar una APK nueva. Los textos, en portugués.
 * No se muestra sobre el bloqueo: el panel tiene datos de clientes.
 */
public class MainActivity extends Activity {
    private static final String HOST = BuildConfig.HOST;       // de app.properties
    private static final String BASE = BuildConfig.INICIO;      // de app.properties (termina en /)
    private static final int ARCHIVO = 7;
    private WebView web;
    private ValueCallback<Uri[]> alElegir;
    private Uri foto;   // donde la cámara deja la que se está sacando

    private static boolean esNuestra(Uri u) {
        if (u == null || !"https".equals(u.getScheme())) return false;
        String h = u.getHost();
        return h != null && h.equals(HOST) && u.getPath() != null && u.getPath().startsWith(Uri.parse(BASE).getPath());
    }

    private String destino(Intent i) {
        String ruta = i == null ? "" : Avisos.rutaSegura(i.getStringExtra("ruta"));
        return BASE + (ruta.isEmpty() ? BuildConfig.PAGINA : ruta.startsWith("/") ? ruta.substring(1) : ruta);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        web.addJavascriptInterface(new Puente(), "CasaNativa");
        Actualizador.buscar(this, false);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (esNuestra(u)) return false;
                // Lo de afuera (WhatsApp, teléfono, mapas, otros sitios) se abre con la app del teléfono, no adentro.
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); }
                catch (ActivityNotFoundException e) { Toast.makeText(MainActivity.this, "Não há com o que abrir esse link", Toast.LENGTH_SHORT).show(); }
                return true;
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) {
                    v.loadDataWithBaseURL(null, "<html><body style='font-family:sans-serif;text-align:center;padding:48px 24px'>"
                        + "<h2>Sem conexão</h2><p>Não foi possível abrir o painel. Confira o sinal.</p>"
                        + "<p><a href='" + BASE + BuildConfig.PAGINA + "'>Tentar de novo</a></p></body></html>", "text/html", "utf-8", null);
                }
            }
        });
        // Un <input type="file"> no hace nada dentro de un WebView: se abre el selector del teléfono (galería, archivos, cámara).
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (alElegir != null) alElegir.onReceiveValue(null);
                alElegir = cb; foto = null;
                // «📷» pide la cámara: el selector que arma Android solo no la abre. Antes de Android 10 haría falta un permiso: ahí va el selector.
                if (p.isCaptureEnabled() && Build.VERSION.SDK_INT >= 29) try {
                    foto = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, new ContentValues());
                    startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, foto).addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION), ARCHIVO);
                    return true;
                } catch (Exception sinCamara) { tirarFoto(); }
                try { startActivityForResult(p.createIntent().putExtra(Intent.EXTRA_ALLOW_MULTIPLE, p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE), ARCHIVO); }
                catch (ActivityNotFoundException e) { alElegir = null; cb.onReceiveValue(null); return false; }
                return true;
            }
        });
        if (b != null) web.restoreState(b);
        Entrada.abrir(this, web, destino(getIntent()), b != null);   // con la sesión que registró Timón, si hay
        pedirPermisoAvisos();
    }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); web.saveState(b); }

    /** Tocar un aviso con la app abierta: va a la pantalla que traía. */
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        Entrada.abrir(this, web, destino(i), false);
    }

    private void pedirPermisoAvisos() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, 1);
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == ARCHIVO && alElegir != null) {
            alElegir.onReceiveValue(res == RESULT_OK ? elegidas(data) : null);
            alElegir = null;
            if (res != RESULT_OK) tirarFoto();
            foto = null;
        }
    }
    private Uri[] elegidas(Intent data) {
        if (foto != null) return new Uri[] { foto };
        if (data == null) return null;
        ClipData c = data.getClipData();
        if (c == null) return data.getData() == null ? null : new Uri[] { data.getData() };
        Uri[] l = new Uri[c.getItemCount()];
        for (int i = 0; i < l.length; i++) l[i] = c.getItemAt(i).getUri();
        return l;
    }
    /** Se canceló la cámara: no queda una foto vacía en la galería. */
    private void tirarFoto() {
        if (foto != null) try { getContentResolver().delete(foto, null, null); } catch (Exception yaNoEsta) { }
        foto = null;
    }

    @Override protected void onResume() { super.onResume(); Vigia.aLaVista = true; web.onResume(); }
    @Override protected void onPause() { Vigia.aLaVista = false; web.onPause(); super.onPause(); }

    @Override public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    /** Lo que la página puede pedirle a la app. Sólo se abre una dirección propia, así que sólo el panel lo usa. */
    private class Puente {
        /** La app existe y sabe de avisos (la página lo pregunta antes de usar el resto). */
        @JavascriptInterface public String version() { return "1.0"; }
        /** Número de compilación instalado (sube con cada APK nueva). */
        @JavascriptInterface public int compilacion() { return BuildConfig.VERSION_CODE; }
        /** Botón «Buscar actualización» del panel: avisa si hay APK nueva o dice que ya está al día. */
        @JavascriptInterface public void buscarActualizacion() { Actualizador.buscar(MainActivity.this, true); }

        /** Qué mirar con la app cerrada y con qué sesión (JSON de `vigilancia`, en mensajes.js); vacío al salir de la cuenta. */
        @JavascriptInterface public void vigilar(String json) { Vigia.poner(MainActivity.this, json == null ? "" : json); }
        /** La persona ya leyó esa parte hasta `ms`: se van sus avisos. */
        @JavascriptInterface public void visto(String col, double ms) { if (col != null) Vigia.visto(MainActivity.this, col, (long) ms); }

        @JavascriptInterface public boolean permiso() {
            return Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        }
        @JavascriptInterface public void pedirPermiso() { runOnUiThread(new Runnable() { @Override public void run() { pedirPermisoAvisos(); } }); }
    }
}
