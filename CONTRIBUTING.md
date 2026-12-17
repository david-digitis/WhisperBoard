# Contributing to WhisperBoard

WhisperBoard is [HeliBoard](https://github.com/Helium314/HeliBoard) plus voice dictation. Everything
about the keyboard itself (layouts, suggestions, themes) is HeliBoard code: for those parts, HeliBoard's
[contributing guide](https://github.com/Helium314/HeliBoard/blob/main/CONTRIBUTING.md) applies, and a
fix that is not dictation-specific is best sent upstream first.

## Build and test

Android Studio, or JDK 21 with the Android SDK (API 35):

```bash
./gradlew assembleDebug                                                   # app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest --tests "helium314.keyboard.latin.whisper.*"   # dictation logic
```

Release builds need a `keystore.properties` file at the repository root (gitignored). Without it the
release APK is unsigned, which is fine for testing.

## Where the voice code is

```
app/src/main/java/helium314/keyboard/
├── latin/whisper/
│   ├── WhisperManager.kt          # recording, engine choice, results, voice orders
│   ├── DictationPrefs.kt          # the dictation settings, read in one place
│   ├── MicPressTracker.kt         # tap / hold / toggle semantics of the mic button
│   ├── AudioRecorder.kt           # 16 kHz mono PCM capture
│   ├── SherpaClient.kt            # Parakeet Ultra via sherpa-onnx
│   ├── ParakeetHolder.kt          # process-wide model instance
│   ├── ModelKeepAliveService.kt   # optional foreground service keeping the model loaded
│   ├── StreamingTranscriber.kt    # Silero VAD segmentation + live partial results
│   ├── SherpaModelManager.kt      # model download from Hugging Face
│   ├── ModelDownloadManager.kt    # download state shared by the settings screens
│   ├── DeepgramClient.kt          # Deepgram Nova-3 WebSocket client
│   ├── TranscriptPostProcessor.kt # replacements, fillers, spoken punctuation, spacing, joins
│   ├── VoiceCommands.kt           # per-language punctuation, filler and order tables
│   ├── GeminiClient.kt            # AI actions
│   └── ActionBarController.kt     # mic + AI action buttons above the keyboard
├── latin/update/                  # in-app updater: check, download, verify, install
├── latin/LatinIME.java            # where dictation results are committed to the text field
└── settings/screens/              # WhisperScreen, DictationBehaviorSettings, ModelCard, UpdateCard
app/libs/sherpa-onnx-2.0.4.aar     # prebuilt sherpa-onnx (k2-fsa)
app/src/main/assets/silero_vad.onnx
app/src/main/res/xml/method_dummy.xml   # the voice input subtype other keyboards see
```

Pure logic (`MicPressTracker`, `TranscriptPostProcessor`, `VoiceCommands`, `ReleaseVersion`,
`UpdateChecker.parse`) has unit tests in `app/src/test/.../whisper/`. A change there comes with a test.

## Rules

- **One topic per pull request**, with a description of what changes for the user.
- **Never log dictated text.** `FileLogger` records durations and sizes only. Toasts and logcat lines
  must not contain what the user said either.
- **No secrets** in the code or the repository: API keys are typed by the user and stay in the app's
  private preferences.
- **Nothing on the network without a reason the user can see.** The app talks to Hugging Face (model),
  GitHub (updates), and the cloud services the user opted into. Adding another endpoint is a discussion
  first.
- **Keep functions and files short** (about 80 lines per function, 400 per file): split rather than
  grow.
- **Release notes and strings in English**; translations go through HeliBoard's Weblate for the
  keyboard strings, and in `res/values-*/strings.xml` for the dictation strings.

## Reporting a bug

Open an [issue](https://github.com/david-digitis/WhisperBoard/issues/new/choose) with the app version
(Settings > About), the phone model and Android version, the engine (local, cloud, auto), and the steps
to reproduce. For crashes, the keyboard offers to share a crash report at the next start: attach it.
