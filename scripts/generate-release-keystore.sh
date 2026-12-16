#!/usr/bin/env bash
set -euo pipefail

# Génère gratuitement une clé de signature Android Release auto-signée (RSA 2048)
# et crée un fichier local keystore.properties (ignoré par Git).

KEYSTORE_FILE="${1:-orbit-release.jks}"
ALIAS="${2:-orbit}"

if [ -f "${KEYSTORE_FILE}" ]; then
  echo "Erreur : ${KEYSTORE_FILE} existe déjà. Supprimez-le ou choisissez un autre nom."
  exit 1
fi

read -rsp "Mot de passe du keystore (min. 6 caractères) : " STORE_PASS
echo
read -rsp "Confirmer le mot de passe : " STORE_PASS_CONFIRM
echo

if [ "${STORE_PASS}" != "${STORE_PASS_CONFIRM}" ] || [ "${#STORE_PASS}" -lt 6 ]; then
  echo "Erreur : mots de passe différents ou trop courts (min. 6 caractères)."
  exit 1
fi

keytool -genkeypair -v \
  -keystore "${KEYSTORE_FILE}" \
  -storepass "${STORE_PASS}" \
  -keypass "${STORE_PASS}" \
  -alias "${ALIAS}" \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -dname "CN=ORBIT Android, OU=Arcade, O=ApoNanii, L=Paris, C=FR"

cat > keystore.properties <<EOF
storeFile=${KEYSTORE_FILE}
storePassword=${STORE_PASS}
keyAlias=${ALIAS}
keyPassword=${STORE_PASS}
EOF

echo ""
echo "Clé générée avec succès : ${KEYSTORE_FILE}"
echo "Fichier local keystore.properties créé (ignoré par Git)."
echo "Vous pouvez maintenant compiler votre APK Release signé : ./gradlew assembleRelease"
