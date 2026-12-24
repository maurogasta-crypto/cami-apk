#!/usr/bin/env bash
# crear-llave.sh — crea la llave de firma de una APK y la carga en los secretos del repo, de un tirón (Termux o cualquier Linux).
#   bash herramientas/crear-llave.sh <dueño/repo> <alias>
#   ejemplo:  bash herramientas/crear-llave.sh maurogasta-crypto/casaverde-apk casaverde
# Antes, una sola vez:  pkg install -y openjdk-17 gh   y   gh auth login
# Pide UNA contraseña (no se ve al escribirla) y la usa para el almacén y para la llave. Nada pasa por la línea de comandos
# ni por un chat: las contraseñas viajan por variables de entorno y por la entrada estándar.
set -euo pipefail
REPO="${1:?falta <dueño/repo>}"; ALIAS="${2:?falta <alias>}"
command -v keytool >/dev/null || { echo "Falta Java: pkg install -y openjdk-17"; exit 1; }
command -v gh >/dev/null || { echo "Falta gh: pkg install -y gh"; exit 1; }
gh auth status >/dev/null 2>&1 || { echo "Falta iniciar sesión: gh auth login"; exit 1; }
DIR="$HOME/.llaves"; mkdir -p "$DIR"; chmod 700 "$DIR"
JKS="$DIR/$ALIAS.jks"
[ -e "$JKS" ] && { echo "Ya existe $JKS. Si es la misma app, NO la reemplaces: perderías la posibilidad de actualizar. Salgo."; exit 1; }
read -r -s -p "Contraseña de la llave (se usa para las dos; anotala en tu gestor): " CLAVE; echo
read -r -s -p "Repetila: " CLAVE2; echo
[ "$CLAVE" = "$CLAVE2" ] && [ "${#CLAVE}" -ge 8 ] || { echo "No coinciden o tienen menos de 8 caracteres."; exit 1; }
export CLAVE
keytool -genkeypair -keystore "$JKS" -alias "$ALIAS" -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass:env CLAVE -keypass:env CLAVE -dname "CN=$ALIAS, OU=apk, O=ecosistema, C=BR"
chmod 600 "$JKS"
base64 -w0 "$JKS" | gh secret set FIRMA_JKS -R "$REPO"
printf %s "$CLAVE" | gh secret set FIRMA_STORE_PASS -R "$REPO"
printf %s "$CLAVE" | gh secret set FIRMA_KEY_PASS -R "$REPO"
unset CLAVE CLAVE2
echo; gh secret list -R "$REPO"
echo; echo "Listo. La llave quedó en $JKS (permisos 600)."
echo "Falta: 1) copia de ese archivo FUERA del teléfono; 2) después de la primera compilación, fijar la huella (HUELLA_ESPERADA)."
