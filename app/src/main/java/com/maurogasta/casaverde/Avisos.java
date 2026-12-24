package com.maurogasta.casaverde;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.service.notification.StatusBarNotification;

/** Los avisos en el teléfono: uno por mensaje o consulta. Tocarlo abre esa parte del panel. */
final class Avisos {
    private static final String CANAL = "mensajes";

    private Avisos() {}

    /** Sólo rutas del propio panel: nada de direcciones de afuera. */
    static String rutaSegura(String ruta) {
        if (ruta == null) return "";
        if (!ruta.matches("[A-Za-z0-9_./?=&#%-]{0,200}") || ruta.contains("//") || ruta.contains("..")) return "";
        return ruta;
    }

    /** `grupo` es de dónde viene (la colección); `id`, cuál es: el mismo no se repite. */
    static void mostrar(Context c, String grupo, String id, String titulo, String texto, String ruta) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CANAL, "Mensagens e consultas", NotificationManager.IMPORTANCE_HIGH));
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("ruta", rutaSegura(ruta));
        Notification n = new Notification.Builder(c, CANAL)
            .setSmallIcon(R.drawable.ic_stat_casa)
            .setContentTitle(titulo.isEmpty() ? c.getString(R.string.app_name) : titulo)
            .setContentText(texto)
            .setStyle(new Notification.BigTextStyle().bigText(texto))
            .setContentIntent(PendingIntent.getActivity(c, grupo.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_MESSAGE)
            .setVisibility(Notification.VISIBILITY_PRIVATE)   // con el teléfono bloqueado no se lee
            .build();
        try { nm.notify(grupo + "/" + id, 1, n); } catch (SecurityException sinPermiso) { }
    }

    static void sacar(Context c, String grupo) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        for (StatusBarNotification s : nm.getActiveNotifications()) if (s.getTag() != null && s.getTag().startsWith(grupo + "/")) nm.cancel(s.getTag(), s.getId());
    }
    static void sacarTodos(Context c) { c.getSystemService(NotificationManager.class).cancelAll(); }
}
