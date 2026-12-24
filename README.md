# Kamilly (APK)

La app de Android del panel de Kamilly: una ventana que abre `https://maurogasta-crypto.github.io/Cami/panel.html`. Hecha con la plantilla de https://github.com/maurogasta-crypto/casaverde-apk (procedimiento: `protocolos/PROTOCOLO-APK.md` del repo privado `datos-taller`). El sitio y el panel viven en el repo `Cami`.

- **Se actualiza sola**: abre la página publicada; sólo hace falta una APK nueva cuando cambia la parte de Android, y la app avisa.
- **Avisa con la app cerrada** (`Vigia.java`, `Red.java`): cada unos 15 minutos pregunta a la base, con la sesión de la persona, si hay mensajes o consultas nuevas. Sin servidor. **Qué mira y qué dice lo manda la página** (`vigilancia`, en `mensajes.js` de `Cami`). Guarda la sesión, nunca la contraseña, en el lugar privado de la app; al salir de la cuenta se borra. Si el teléfono duerme la app (Xiaomi), se la deja «sin restricciones» de batería.
- **Cámara**: el botón 📷 del panel abre la cámara (desde Android 10; antes, el selector). La foto queda en la galería.
- **Textos en portugués.** No se muestra sobre el bloqueo, y con el teléfono bloqueado el aviso no muestra el mensaje.
- Lo propio de la app está en `app.properties`. El paquete `com.maurogasta.cami` no cambia nunca.
- **La firma** vive sólo en los secretos del repo (`FIRMA_JKS`, `FIRMA_STORE_PASS`, `FIRMA_KEY_PASS`; alias `cami`). No hay llave ni credencial en el código.
- **Entrar una sola vez** (`Entrada.java`): si Timón está en el teléfono y conoce esta app, le pide la sesión. Sin Timón, abre como siempre.
- Se baja de https://github.com/maurogasta-crypto/cami-apk/releases/download/ultimo/Kamilly.apk
