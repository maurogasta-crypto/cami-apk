package com.maurogasta.casaverde;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pregunta a la base si hay algo nuevo, por la API REST y con la sesión de la persona (las reglas deciden qué ve). Sin nada de Android: se prueba en una PC.
 * Qué mirar y qué decir lo manda la página (`vigilancia` de mensajes.js, repo Cami).
 */
final class Red {
    static String TOKEN = "https://securetoken.googleapis.com/v1/token", BASE = "https://firestore.googleapis.com/v1/";
    /** La sesión ya no vale (cambió la contraseña, la cuenta no existe): no se vuelve a probar hasta que se entre de nuevo. */
    static final class SesionVencida extends IOException { SesionVencida() { super("sesión vencida"); } }

    private Red() {}

    /** Cambia el token guardado por uno de una hora. Devuelve {id_token, refresh_token}. */
    static JSONObject entrar(String clave, String sesion) throws Exception {
        return new JSONObject(pedir(TOKEN + "?key=" + URLEncoder.encode(clave, "UTF-8"), "application/x-www-form-urlencoded", null,
            "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(sesion, "UTF-8"), true));
    }

    /** Lo escrito desde `desde` (milisegundos) en una colección, lo más nuevo primero, sin lo propio: [{id, en, titulo, texto, ruta}]. */
    static JSONArray nuevos(String proyecto, String idToken, String yo, JSONObject m, long desde) throws Exception {
        String col = limpio(m.getString("col")), hora = limpio(m.getString("hora"));
        JSONObject campo = new JSONObject().put("fieldPath", hora);
        JSONObject q = new JSONObject().put("structuredQuery", new JSONObject()
            .put("from", new JSONArray().put(new JSONObject().put("collectionId", col)))
            .put("where", new JSONObject().put("fieldFilter", new JSONObject().put("field", campo).put("op", "GREATER_THAN_OR_EQUAL")
                .put("value", new JSONObject().put("timestampValue", Instant.ofEpochMilli(desde).toString()))))
            .put("orderBy", new JSONArray().put(new JSONObject().put("field", campo).put("direction", "DESCENDING")))
            .put("limit", 5));
        JSONArray r = new JSONArray(pedir(BASE + "projects/" + limpio(proyecto) + "/databases/(default)/documents:runQuery", "application/json", idToken, q.toString(), false)), l = new JSONArray();
        for (int i = 0; i < r.length(); i++) {
            JSONObject d = r.getJSONObject(i).optJSONObject("document"), f = d == null ? null : d.optJSONObject("fields");
            if (f == null || yo.equals(texto(f, "de"))) continue;
            String nombre = d.getString("name"), cuerpo = armar(m.optString("texto"), f);
            l.put(new JSONObject().put("id", nombre.substring(nombre.lastIndexOf('/') + 1)).put("en", Instant.parse(f.getJSONObject(hora).getString("timestampValue")).toEpochMilli())
                .put("titulo", armar(m.optString("titulo"), f)).put("texto", cuerpo.isEmpty() ? m.optString("vacio") : cuerpo).put("ruta", m.optString("ruta")));
        }
        return l;
    }

    private static String limpio(String s) {
        if (!s.matches("[A-Za-z0-9_-]{1,60}")) throw new IllegalArgumentException("nombre raro");
        return s;
    }
    private static String texto(JSONObject f, String c) { JSONObject v = f.optJSONObject(c); return v == null ? "" : v.optString("stringValue", ""); }
    /** «{nombre} escreveu» → «Ana escreveu». */
    private static String armar(String molde, JSONObject f) {
        Matcher m = Pattern.compile("\\{(\\w+)\\}").matcher(molde);
        StringBuffer s = new StringBuffer();
        while (m.find()) m.appendReplacement(s, Matcher.quoteReplacement(texto(f, m.group(1))));
        m.appendTail(s);
        String t = s.toString().trim();
        return t.length() > 240 ? t.substring(0, 239) + "…" : t;
    }

    private static String pedir(String url, String tipo, String idToken, String cuerpo, boolean esSesion) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(15000); c.setReadTimeout(15000); c.setRequestMethod("POST"); c.setDoOutput(true);
            c.setRequestProperty("Content-Type", tipo);
            if (idToken != null) c.setRequestProperty("Authorization", "Bearer " + idToken);
            c.getOutputStream().write(cuerpo.getBytes("UTF-8"));
            int n = c.getResponseCode();
            if (n == 400 && esSesion) throw new SesionVencida();
            if (n != 200) throw new IOException("contestó " + n);
            InputStream e = c.getInputStream();
            ByteArrayOutputStream s = new ByteArrayOutputStream(); byte[] b = new byte[8192];
            for (int k; (k = e.read(b)) > 0 && s.size() < 2_000_000; ) s.write(b, 0, k);
            return s.toString("UTF-8");
        } finally { c.disconnect(); }
    }
}
