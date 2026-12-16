# ORBIT 3D — Application Android Native (.APK)

Version Android native et **100 % gratuite / open-source / hors-ligne** du jeu d'arcade spatial **ORBIT**, entièrement refaite en **Kotlin**, **OpenGL ES 3.0**, **Jetpack Compose** et **synthèse audio PCM basse latence**.

---

## Fonctionnalités
- **Moteur mobile-first 60/120 FPS** : simulation à pas fixe `60 Hz` avec interpolation, pools mémoire pré-alloués zéro-GC, pause automatique sur appel/verrouillage/arrière-plan, plein écran immersif (*edge-to-edge* + gestion des encoches), **portrait sur smartphones et paysage adaptatif (Hub 2 volets + cadrage 3D/2D dédié) sur toutes les tablettes (`sw600dp+`)**.
- **Rendu dual OpenGL ES 3.0 (3D & 2D)** : bascule instantanée `3D ↔ 2D`, caméra 3D dynamique, 5 vaisseaux 3D, cœur vivant évolutif, biomes (étoiles 3D, nébuleuses additives, poussière), rubans laser, particules, ondes de choc, textes flottants projetés et 3 presets de qualité (*Basse / Moyenne / Haute*).
- **Campagne 100 niveaux (10 chapitres)** : 4 types d'objectifs (Étoiles, Survie, Frôlements, Mini-Boss & Boss à 2 phases), 5 types d'obstacles + rayons balayés avec algorithme d'équité 3 orbites, 4 pouvoirs (*Bouclier*, *Aimant*, *Chrono*, *EMP*), Surcharge de phase (`⚡`), 4 événements dynamiques, **Mode Infini** et **Défi du Jour** (graine déterministe quotidienne).
- **Hangar, Succès & Progression hors-ligne** : 5 améliorations permanentes, 5 vaisseaux, 5 ambiances, 10 succès réclamables, cadeau quotidien `+50 💎`, sauvegarde locale native `SharedPreferences`.
- **Contrôles 100 % tactiles multi-touch & Haptique** : choix entre **Mixte (Tap + Swipe)**, **Swipe ↑↓** ou **Zones Haut/Bas**, bouton dédié `⚡ SURCHARGE` compatible multi-touch, vibrations natives différenciées (désactivables) et mode **Contraste élevé**.
- **Audio procédural basse latence** : séquenceur synthwave adaptatif 32 pas + 18 effets sonores générés en PCM `44,1 kHz` (`AudioTrack`), zéro fichier audio externe.

---

## Installer l'APK sur votre téléphone Android (sans rien installer sur PC)

1. Ouvrez la page **[Releases](https://github.com/ApoNanii/orbit-android/releases)** (ou l'onglet **Actions → Build Android APK → Artifacts** pour le dernier commit).
2. Téléchargez **`orbit-android-release.apk`** directement sur votre smartphone Android (Android 8.0+ / API 26+).
3. Ouvrez le fichier téléchargé. Si Android demande l'autorisation, activez **« Autoriser l'installation depuis cette source »** pour votre navigateur / gestionnaire de fichiers.
4. Appuyez sur **Installer**, puis lancez **ORBIT** — le jeu fonctionne **100 % hors-ligne**.

---

## Compiler localement (100 % gratuit, optionnel)

Outils open-source requis uniquement pour un build local : **OpenJDK 17 ou 21** et **Android SDK (API 35)**.

```bash
# Tests unitaires (28 tests)
./gradlew testDebugUnitTest

# APK Debug
./gradlew assembleDebug

# APK Release (auto-signé gratuitement si keystore configuré, sinon signé debug)
./gradlew assembleRelease
```

### Générer gratuitement votre propre clé de signature Release (`keytool`)
```bash
chmod +x scripts/generate-release-keystore.sh
./scripts/generate-release-keystore.sh
```

Pour utiliser votre clé personnelle dans **GitHub Actions** (optionnel — le workflow génère sinon automatiquement une clé Release auto-signée gratuite avec `keytool`), ajoutez ces 4 secrets dans *Settings → Secrets and variables → Actions* :
- `ORBIT_KEYSTORE_BASE64` (`base64 -w0 orbit-release.jks`)
- `ORBIT_KEYSTORE_PASSWORD`
- `ORBIT_KEY_ALIAS`
- `ORBIT_KEY_PASSWORD`
