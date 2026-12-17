# WhisperBoard

Android keyboard with **voice dictation**, on-device or cloud-powered. A fork of
[HeliBoard](https://github.com/Helium314/HeliBoard) (the full keyboard) with
[Parakeet Ultra](https://huggingface.co/csukuangfj/sherpa-onnx-nemo-parakeet-tdt-0.6b-ultra-int8) (NVIDIA Parakeet TDT 0.6B v3, post-trained by Moondream)
running through [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) for private local speech
recognition, and [Deepgram Nova-3](https://deepgram.com) as an optional cloud engine.

[Download latest APK](https://github.com/david-digitis/WhisperBoard/releases/latest)

## Screenshots

<p align="center">
  <img src="screenshots/recording.jpg" width="200" alt="Recording — mic button turns red"/>
  <img src="screenshots/transcribing.jpg" width="200" alt="Transcribing — mic button turns orange"/>
  <img src="screenshots/result.jpg" width="200" alt="Result — text inserted"/>
  <img src="screenshots/whisper-settings.jpg" width="200" alt="Voice input settings"/>
</p>

**Left to right:** Recording (red mic) | Transcribing (orange mic) | Result | Settings

## Features

- **Local engine (default):** Parakeet Ultra, 100% on-device, works offline, nothing leaves the
  phone. Automatic punctuation and capitalization, 25 European languages detected automatically.
  About 640 MB, downloaded once from the settings.
- **Live text:** with the local engine, provisional text appears while you speak and is replaced
  by the final transcript when you stop (can be turned off on slow phones).
- **Cloud engine (optional):** Deepgram Nova-3, ~300 ms latency, streaming. Needs your own API key.
- **Auto mode:** cloud when online, local otherwise.
- **Mic button:** quick tap starts and the next tap stops, or keep it pressed to talk and release
  to stop. Three modes in settings (tap or hold, hold only, tap only).
- **Text cleanup:** spoken punctuation in French, English, Dutch and German ("point
  d'interrogation", "new line", "Fragezeichen"), hesitations removed (euh, um, ähm), your own word
  replacements (`digitisse => Digitis`), language-aware spacing and sentence capitals.
- **Voice orders:** end with "envoie" / "send" to press the field's Send or Enter key; say "annule" /
  "cancel" to drop what you just said, or alone to take the previous dictation back. Dictating over
  a selection replaces it.
- **Keep the model loaded** (optional): a small foreground service keeps Parakeet in memory while
  you use another keyboard, so dictation starts instantly. Costs ~700 MB of RAM and a notification.
- **AI actions** (optional, Gemini API key): translate, fix grammar, or turn selected text into a
  French or English email, from the action bar above the keyboard.
- **Voice input for other keyboards:** WhisperBoard registers as a voice input method. The mic
  key of HeliBoard, OpenBoard, AOSP-style and many other keyboards switches to it, you dictate,
  and the previous keyboard comes back by itself.
- **In-app updates** from GitHub releases, verified by checksum and signature, never without a tap.
- Everything HeliBoard offers: layouts, autocorrect, gesture typing, themes, clipboard history.

## How it works

1. Tap the **mic button** in the toolbar (short vibration).
2. Speak. With the local engine, text appears as you go.
3. Tap again (longer vibration), or release if you were holding the button.
4. The final text replaces the provisional one.

Recordings started with a tap stop by themselves after 3 minutes. Closing the keyboard while
recording drops the audio: nothing is transcribed or typed behind your back.

## Setup

1. Download the latest APK from [Releases](https://github.com/david-digitis/WhisperBoard/releases/latest)
   and install it (Android asks you to allow installs from this source once).
2. **Settings > System > Languages & input > On-screen keyboard**: enable WhisperBoard.
3. Switch to WhisperBoard in any text field.
4. WhisperBoard settings > **Whisper Voice Input** > **Download** the Parakeet model (~640 MB,
   plan for Wi-Fi and 700 MB free). Needs about 4 GB of RAM to run comfortably.

### Cloud engine (optional)

1. Create a free account at [deepgram.com](https://deepgram.com) ($200 of free credit).
2. Generate an API key in your dashboard.
3. WhisperBoard settings > **Whisper Voice Input** > mode **Cloud** or **Auto**, paste the key.

The key is stored on your device only. Audio is streamed to Deepgram's servers in this mode;
if that is a concern, stay on **Local**. Cost is about $0.0077 per minute.

### Updates

WhisperBoard checks GitHub once a day when you open its settings and offers new releases under
**Settings > About > Check for updates**. The APK is downloaded from this repository only,
verified against the published SHA-256 checksum, then handed to the Android installer, which
also requires it to be signed with the same key as the installed app. Nothing is downloaded or
installed without your tap. The check can be disabled in About.

[Obtainium](https://github.com/ImranR98/Obtainium) users can track this repository too.

## Build from source

Requirements: Android Studio or JDK 21 with the Android SDK (API 35).

```bash
git clone https://github.com/david-digitis/WhisperBoard.git
cd WhisperBoard
./gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. Release builds are signed with a keystore
described by a `keystore.properties` file at the repository root (gitignored); without it the
release APK is unsigned. Maintainers publish with `scripts/release.sh <version>`, which uploads
the APK and its `.sha256` together (the in-app updater refuses a release without the checksum).

## Architecture

```
app/src/main/java/helium314/keyboard/
├── latin/whisper/
│   ├── WhisperManager.kt          # orchestrates recording, engine choice, results
│   ├── MicPressTracker.kt         # tap / hold / toggle semantics of the mic button
│   ├── AudioRecorder.kt           # 16 kHz mono PCM capture
│   ├── SherpaClient.kt            # Parakeet Ultra via sherpa-onnx, Silero VAD loader
│   ├── StreamingTranscriber.kt    # VAD segmentation + live partial results
│   ├── SherpaModelManager.kt      # model download (Hugging Face), atomic multi-file
│   ├── DeepgramClient.kt          # Deepgram Nova-3 WebSocket streaming client
│   ├── TranscriptPostProcessor.kt # replacements, fillers, spoken punctuation, spacing
│   ├── VoiceCommands.kt           # per-language command and filler tables
│   ├── GeminiClient.kt            # AI actions (translate, grammar, email)
│   └── ActionBarController.kt     # mic + AI action buttons above the keyboard
├── latin/update/                  # in-app updater (check, download, verify, install)
└── settings/screens/              # WhisperScreen, DictationBehaviorSettings, UpdateCard
app/libs/sherpa-onnx-2.0.4.aar     # prebuilt sherpa-onnx (k2-fsa)
app/src/main/assets/silero_vad.onnx# Silero voice activity detection model
```

## Credits

- [HeliBoard](https://github.com/Helium314/HeliBoard), the keyboard (GPL-3.0)
- [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx), on-device inference runtime (Apache-2.0)
- [Parakeet Ultra](https://huggingface.co/moondream/parakeet-ultra) by Moondream, post-trained from
  [Parakeet TDT 0.6B v3](https://huggingface.co/nvidia/parakeet-tdt-0.6b-v3) by NVIDIA (both CC-BY-4.0),
  int8 export by [csukuangfj](https://huggingface.co/csukuangfj)
- [Silero VAD](https://github.com/snakers4/silero-vad), voice activity detection (MIT)
- [Deepgram](https://deepgram.com), cloud speech-to-text API
- [OkHttp](https://square.github.io/okhttp/), HTTP and WebSocket client

## License

[GPL-3.0](LICENSE), like HeliBoard.
