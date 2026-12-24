package com.maurogasta.casaverde;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Avisa de lo nuevo con la app cerrada, sin servidor: cada unos 15 minutos (es el mínimo de Android, y él elige el momento) pregunta con la sesión de esta persona.
 * La página le deja qué mirar al entrar y lo borra al salir. Se guarda la sesión, nunca la contraseña, en el lugar privado de la app y fuera de las copias (allowBackup=false).
 */
public class Vigia extends JobService {
    private static final int TAREA = 71;
    static volatile boolean aLaVista = false;   // con el panel abierto avisa la página

    private static SharedPreferences p(Context c) { return c.getSharedPreferences("vigia", Context.MODE_PRIVATE); }

    /** Lo que mandó la página; vacío = dejar de mirar (salió de la cuenta). */
    static void poner(Context c, String json) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        try {
            JSONObject o = new JSONObject(json);
            boolean otra = !o.getString("yo").equals(p(c).getString("yo", ""));
            SharedPreferences.Editor e = p(c).edit();
            if (otra) e.clear();
            e.putString("yo", o.getString("yo")).putString("sesion", o.getString("sesion")).putString("que", json);
            JSONArray l = o.getJSONArray("mirar");
            for (int i = 0; i < l.length(); i++) {   // lo de antes de entrar no se avisa
                String k = "visto_" + l.getJSONObject(i).getString("col");
                if (otra || !p(c).contains(k)) e.putLong(k, System.currentTimeMillis());
            }
            e.apply();
            if (js.getPendingJob(TAREA) == null) js.schedule(new JobInfo.Builder(TAREA, new ComponentName(c, Vigia.class))
                .setPeriodic(15 * 60 * 1000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build());
        } catch (Exception vacioOMal) {
            js.cancel(TAREA); p(c).edit().clear().apply(); Avisos.sacarTodos(c);
        }
    }

    /** La persona ya leyó hasta `ms` en esa colección (lo dice la página). */
    static void visto(Context c, String col, long ms) {
        if (ms + 1 > p(c).getLong("visto_" + col, 0)) p(c).edit().putLong("visto_" + col, ms + 1).apply();
        Avisos.sacar(c, col);
    }

    @Override public boolean onStartJob(final JobParameters j) {
        new Thread(new Runnable() { @Override public void run() {
            try { mirar(Vigia.this); } catch (Throwable sinSenalOSinPermiso) { /* se prueba en la próxima */ }
            jobFinished(j, false);
        } }, "vigia").start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters j) { return false; }

    private static synchronized void mirar(Context c) throws Exception {
        if (aLaVista) return;
        SharedPreferences p = p(c);
        String yo = p.getString("yo", ""), sesion = p.getString("sesion", "");
        if (yo.isEmpty() || sesion.isEmpty()) return;
        JSONObject o = new JSONObject(p.getString("que", "{}")), t;
        try { t = Red.entrar(o.getString("clave"), sesion); }
        catch (Red.SesionVencida e) { p.edit().remove("sesion").apply(); return; }
        if (!yo.equals(p.getString("yo", ""))) return;   // salió mientras tanto
        p.edit().putString("sesion", t.optString("refresh_token", sesion)).apply();
        JSONArray l = o.getJSONArray("mirar");
        for (int i = 0; i < l.length(); i++) try {
            JSONObject m = l.getJSONObject(i);
            String col = m.getString("col");
            JSONArray n = Red.nuevos(o.getString("proyecto"), t.getString("id_token"), yo, m, p.getLong("visto_" + col, System.currentTimeMillis()));
            if (aLaVista) return;
            for (int k = n.length() - 1; k >= 0; k--) {   // de lo más viejo a lo más nuevo
                JSONObject d = n.getJSONObject(k);
                Avisos.mostrar(c, col, d.getString("id"), d.getString("titulo"), d.getString("texto"), d.getString("ruta"));
                p.edit().putLong("visto_" + col, d.getLong("en") + 1).apply();
            }
        } catch (Exception unaNoDejaSinLaOtra) { /* sin permiso para ésta: sigue la siguiente */ }
    }
}
