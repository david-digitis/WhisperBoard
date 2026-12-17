# Projet : WhisperBoard

## Quoi

Clavier Android avec **dictée vocale**, fork de
[HeliBoard](https://github.com/Helium314/HeliBoard). Bouton micro dans la toolbar
et dans la barre d'actions → texte inséré dans le champ courant.

Deux moteurs :

- **Local (défaut)** : **Parakeet Ultra** (NVIDIA Parakeet TDT 0.6B v3 post-entraîné par Moondream,
  CC-BY-4.0, depuis la 3.10 ; sherpa-onnx ≥ 2.0.2 requis, AAR 2.0.4 précompilé dans `app/libs/`), ~640 Mo téléchargés in-app depuis Hugging Face, 25 langues
  détectées, ponctuation auto. Hors-ligne, rien ne sort du téléphone.
- **Cloud (optionnel)** : Deepgram Nova-3 en streaming WebSocket, clé API saisie dans
  les réglages, stockée côté appareil.
- **Auto** : cloud si réseau, sinon local.

Depuis 3.9 (en cours) : texte en direct pendant la parole (VAD Silero embarqué dans
`assets/silero_vad.onnx` + décodage par segments), bouton micro « tap ou maintien »,
nettoyage du texte (ponctuation dictée FR/EN/NL/DE, hésitations, remplacements perso),
mises à jour intégrées depuis les releases GitHub. 3.11 : ordres vocaux « annule » / « envoie »
(`VoiceCommands.actions`, détachés en fin de dictée par `TranscriptPostProcessor.processWithAction`),
modèle gardé en mémoire (`ParakeetHolder` + `ModelKeepAliveService`, opt-in), carte « modèle à
télécharger » (`ModelCard`, `ModelDownloadManager`) et étape modèle dans l'assistant de bienvenue.

## Stack

- **Kotlin / Java** (clavier HeliBoard, UI Compose pour les réglages, logique dictée
  dans `app/src/main/java/helium314/keyboard/latin/whisper/`, updater dans `latin/update/`)
- **Gradle KTS**, JDK 21 (celui d'Android Studio : `C:/Program Files/Android/Android Studio/jbr`)
- Tests unitaires : `./gradlew :app:testDebugUnitTest --tests "helium314.keyboard.latin.whisper.*"`
  (JUnit + Robolectric). Logique testable isolée : `MicPressTracker`, `TranscriptPostProcessor`,
  `ReleaseVersion`, `UpdateChecker.parse`.
- Plus de C++ ni de submodule whisper.cpp depuis la 3.8.

## Release

- `scripts/release.sh <version>` : vérifie `versionName`, build release signé, génère le
  `.sha256`, tag `v<version>`, release GitHub avec APK **et** `.sha256` (l'updater in-app
  refuse une release sans empreinte). Notes en **anglais** : lecteurs MakeUseOf et
  rapporteurs d'issues sont anglophones.
- Le workflow GitHub Actions `build.yml` échoue depuis avril 2026 et ne produirait qu'un
  APK debug : ne pas compter dessus.
- `applicationId` est encore `helium314.keyboard` (celui d'HeliBoard, les deux ne
  s'installent pas côte à côte). Le changer casse la mise à jour des installations
  existantes : décision de David, pas prise au 2026-12-17.

## Sécurité

- `whisperboard-release.jks` et `keystore.properties` (mot de passe) : racine du repo,
  gitignorés, **jamais committés**. L'ancien mot de passe était dans l'historique git public,
  il a été changé le 2026-12-17. Sans ces fichiers le build release sort non signé.
- Jamais de texte dicté dans `FileLogger` (fichier `whisper_debug.log`) : longueurs seulement.
- L'updater ne télécharge que depuis `david-digitis/WhisperBoard`, vérifie le SHA-256 publié,
  et Android impose la même clé de signature. Rien sans un appui de l'utilisateur.
- L'enregistrement est abandonné quand le clavier se ferme (`cancelRecording`).

## Tests sur appareil

- Le téléphone de David (Xiaomi, Android 17) a **Dictus** comme clavier actif. Tant que
  WhisperBoard n'est pas le clavier courant, le `SystemBroadcastReceiver` d'HeliBoard tue le
  processus à chaque réinstallation (HyperOS rejoue l'événement ~1 min) : écran noir.
  Parade : `adb shell ime set helium314.keyboard/.latin.LatinIME` le temps du test.
- Les écrans sécurité HyperOS ignorent `adb shell input tap` ; permission d'installation :
  `adb shell appops set helium314.keyboard REQUEST_INSTALL_PACKAGES allow`.
- Dictée pour les autres claviers : le sous-type « voice » est dans `method_dummy.xml` (le seul
  fichier lu par le système) avec `overridesImplicitlyEnabledSubtype="true"`, sinon Android le
  filtre par langue et les autres claviers ne le voient pas. Testé le 2026-12-17 sur la tablette
  Samsung (Android 16) avec Unexpected Keyboard : touche micro → choix « WhisperBoard dictation »
  → dictée → retour automatique ; champ mot de passe → retour immédiat, sans boucle.

## Concurrents suivis (2026-12)

- [Dictus](https://github.com/getdictus/dictus-android) : dictée + clavier maison basique.
- [Parakeetype](https://github.com/theScrabi/Parakeetype) : dictée seule, texte en direct,
  mode « moteur vocal » pour les autres claviers, sur F-Droid (onnxruntime depuis Maven,
  aucune exception F-Droid). Notre AAR local sherpa-onnx est le blocage F-Droid à lever.

## Liens

- Repo : <https://github.com/david-digitis/WhisperBoard> (public)
- Upstream : <https://github.com/Helium314/HeliBoard> (voir `README-upstream.md`)
- Article : <https://www.makeuseof.com/offline-voice-typing-on-android-with-whisperboard/>
