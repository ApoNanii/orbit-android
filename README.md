# ORBIT — Version Android Native (.APK)

Refonte native Android du jeu d'arcade spatial **ORBIT** en **Kotlin**, **OpenGL ES 3.0**, **Jetpack Compose** et **synthèse audio PCM basse latence** — **100 % gratuit, open-source et hors-ligne**.

## Stack technique (100 % gratuite)
- **Langage** : Kotlin 2.0
- **Rendu** : OpenGL ES 3.0 natif (`GLSurfaceView`) — pipelines 3D & 2D GPU 60/120 FPS
- **Interface** : Jetpack Compose (Material 3, style néon/verre, plein écran immersif & gestion des encoches)
- **Audio** : Synthétiseur procédural PCM natif (`AudioTrack` basse latence, zéro fichier audio externe)
- **Cible Android** : `minSdk 26` (Android 8.0+) / `targetSdk 35` (Android 15), portrait verrouillé

## Télécharger l'APK gratuitement (sans rien installer sur PC)
À chaque push sur `main`, le workflow **GitHub Actions** compile automatiquement les APK **Debug** et **Release auto-signé** :
1. Ouvrez l'onglet **Actions** du dépôt sur GitHub.
2. Cliquez sur la dernière exécution **Build Android APK**.
3. Téléchargez **`orbit-android-release-apk`** (ou `orbit-android-debug-apk`) dans la section **Artifacts**.
4. Transférez le fichier `.apk` sur votre téléphone Android et installez-le.

> Sur chaque tag Git `v*` (ex. `v1.0.0`), l'APK Release est également attaché automatiquement à une **GitHub Release**.

## Compiler localement (optionnel)
Outils gratuits requis uniquement si vous compilez sur votre ordinateur : **OpenJDK 17 ou 21** et **Android SDK (API 35)**.

```bash
# Tests unitaires
./gradlew testDebugUnitTest

# APK Debug
./gradlew assembleDebug

# APK Release (auto-signé gratuitement si keystore configuré, sinon signé debug)
./gradlew assembleRelease
```

### Générer gratuitement sa propre clé de signature Release (`keytool`)
```bash
keytool -genkeypair -v \
  -keystore orbit-release.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias orbit
```
Puis déclarez ces 4 variables d'environnement (ou dans un fichier local `keystore.properties` ignoré par Git) :
- `ORBIT_KEYSTORE_PATH`
- `ORBIT_KEYSTORE_PASSWORD`
- `ORBIT_KEY_ALIAS`
- `ORBIT_KEY_PASSWORD`
