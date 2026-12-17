<h1 align="center">WhisperBoard</h1>

<p align="center">
  <strong>A full Android keyboard with private, on-device voice dictation.</strong><br>
  <em>HeliBoard's keyboard + NVIDIA Parakeet speech recognition. Speak in any app, nothing leaves your phone.</em>
</p>

<p align="center">
  <a href="https://github.com/david-digitis/WhisperBoard/releases/latest"><img src="https://img.shields.io/github/v/release/david-digitis/WhisperBoard?style=flat-square&color=22d3ee" alt="Latest release"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-blue?style=flat-square" alt="License: GPL-3.0"></a>
  <img src="https://img.shields.io/badge/Android-5.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 5.0+">
  <img src="https://img.shields.io/badge/speech%20recognition-100%25%20on--device-blueviolet?style=flat-square" alt="Speech recognition: 100% on-device">
  <a href="https://github.com/david-digitis/WhisperBoard/stargazers"><img src="https://img.shields.io/github/stars/david-digitis/WhisperBoard?style=social" alt="GitHub stars"></a>
</p>

<p align="center">
  <a href="https://github.com/david-digitis/WhisperBoard/releases/latest"><strong>Download APK</strong></a> ·
  <a href="https://github.com/david-digitis/WhisperBoard/releases">Release notes</a> ·
  <a href="https://www.makeuseof.com/offline-voice-typing-on-android-with-whisperboard/">Featured on MakeUseOf</a> ·
  <a href="https://github.com/david-digitis/WhisperBoard/issues">Report a bug</a>
</p>

<p align="center">
  <img src="screenshots/demo-dictation.gif" alt="Demo: tap the mic, speak, the text appears while you talk and is cleaned up when you stop" width="720">
  <br>
  <em>Tap the mic, speak, tap again. Text appears while you talk, punctuation included.</em>
</p>

---

## The problem

Voice typing on Android means Gboard, and Gboard means your voice goes to Google. The open-source
alternatives are dictation-only apps: you switch keyboards to dictate, then switch back to type.

**WhisperBoard is one keyboard that does both.** The complete [HeliBoard](https://github.com/Helium314/HeliBoard)
keyboard (layouts, autocorrect, glide typing, clipboard history) with a mic button that runs
[Parakeet Ultra](https://huggingface.co/moondream/parakeet-ultra) on the phone itself. No account,
no telemetry, and the audio never leaves the device unless you opt into the cloud engine.

---

## See it in action

### Dictate a message

Tap the mic in the toolbar and talk. With the local engine, provisional text shows up about once a
second; when you stop, the final transcript replaces it with punctuation and capitals in place.

<p align="center">
  <img src="screenshots/live-text.png" alt="Live text while speaking: the provisional transcript is underlined, the mic is red" width="720">
</p>

### Say what you want done

Finish with **"send"** (or *envoie*, *verstuur*, *senden*) and WhisperBoard presses the field's Send
or Enter key for you. Say **"cancel"** (*annule*) to drop what you just dictated, or say it alone to
take the previous dictation back. Dictating over a selection replaces it.

### Clean text, your words

"Point d'interrogation", "new line" and "Fragezeichen" become the symbol. Hesitations (euh, um, ähm)
are dropped. Your own replacements fix the names the model keeps mishearing (`digitisse => Digitis`).

<p align="center">
  <img src="screenshots/settings.png" alt="Voice input settings: engine, language, mic button mode, live text, text cleanup, local model" width="720">
</p>

---

## Features at a glance

| | What it does |
|---|---|
| **On-device speech recognition** | Parakeet Ultra (NVIDIA Parakeet TDT 0.6B v3, post-trained by Moondream) through sherpa-onnx. 25 European languages, detected automatically. Works offline. |
| **Live text** | Provisional text while you speak, replaced by the final transcript when you stop. Can be turned off on slow phones. |
| **Full keyboard** | Everything HeliBoard offers: layouts, dictionaries, autocorrect, glide typing, themes, clipboard history, one-handed and split modes. |
| **Mic button, your way** | Quick tap to start and stop, or hold to talk and release. Three modes in the settings. |
| **Voice orders** | "send" presses Send or Enter, "cancel" takes the dictation back. French, English, Dutch, German. |
| **Text cleanup** | Spoken punctuation in four languages, hesitations removed, personal word replacements, language-aware spacing. |
| **Voice input for other keyboards** | WhisperBoard registers as a voice input method. The mic key of HeliBoard, OpenBoard, Unexpected Keyboard and others hands over to it, then your keyboard comes back by itself. |
| **Keep the model loaded** (opt-in) | A small foreground service keeps Parakeet in memory while you use another keyboard, so dictation starts at once. |
| **Cloud engine** (opt-in) | Deepgram Nova-3 streaming, about 300 ms latency, with your own API key. Auto mode: cloud when online, local otherwise. |
| **AI actions** (opt-in) | Translate, fix grammar or turn selected text into a French or English email, with your own Gemini key. |
| **In-app updates** | New releases are offered in the settings, downloaded from this repository only, checked against the published SHA-256, installed by Android after your tap. |

---

## How it compares

| | WhisperBoard | [Dictus](https://github.com/getdictus/dictus-android) | [Parakeetype](https://github.com/theScrabi/Parakeetype) | Gboard voice typing |
|---|:---:|:---:|:---:|:---:|
| Full typing keyboard (autocorrect, glide, clipboard) | **Yes** | Basic (AZERTY/QWERTY, FR+EN predictions) | No, dictation only | Yes |
| On-device speech recognition | **Yes** | Yes | Yes | Some languages |
| Live text while speaking | **Yes** | – | Yes | Yes |
| Spoken punctuation and personal replacements | **Yes** | – | – | Partial |
| Voice orders (send, cancel) | **Yes** | – | – | – |
| Voice input for other keyboards | **Yes** | – | Yes, plus system speech recognizer | – |
| Optional cloud engine | Deepgram | – | – | Google |
| In-app updates | **Yes** | – | – | Play Store |
| Minimum Android | 5.0 | 10 | 12 | – |
| Open source | GPL-3.0 | MIT | GPL-3.0 | No |

> Read from each project's README on 2026-12-17. "–" means the feature is not advertised there;
> corrections are welcome in an issue. Parakeetype has no internet permission at all, which is a
> real privacy point in its favour: WhisperBoard needs the network for the model download, the update
> check and the optional cloud engine.

---

## Quick start

### 1. Install

Download `WhisperBoard_<version>-release.apk` from the [**Releases page**](https://github.com/david-digitis/WhisperBoard/releases/latest)
and open it. Android asks once to allow installs from your browser.

### 2. Enable the keyboard

**Settings > System > Languages & input > On-screen keyboard**: turn on WhisperBoard, then pick it
in any text field. The welcome screen in the app walks you through these steps.

### 3. Download the model

The welcome screen (or **WhisperBoard settings > Whisper Voice Input**) offers the Parakeet Ultra
download: about 640 MB, once, from Hugging Face. Plan for Wi-Fi, 700 MB of free storage and a phone
with 4 GB of RAM or more.

That's it. Tap the mic and talk.

<details>
<summary><strong>Keep your current keyboard, use WhisperBoard only for voice</strong></summary>

Enable WhisperBoard as above but keep your usual keyboard selected. Its mic key (HeliBoard, OpenBoard,
Unexpected Keyboard, AOSP-style keyboards) now lists **WhisperBoard dictation**: pick it, recording
starts at once, the text is typed, and your keyboard comes back. Password fields are refused.
</details>

<details>
<summary><strong>Cloud engine (optional)</strong></summary>

1. Create an account at [deepgram.com](https://deepgram.com) (free credit included).
2. Generate an API key in the dashboard.
3. **WhisperBoard settings > Whisper Voice Input**: mode **Cloud** or **Auto**, paste the key.

Audio is streamed to Deepgram in this mode. The key stays on your device. Deepgram bills about
$0.0077 per minute after the free credit.
</details>

<details>
<summary><strong>Updates</strong></summary>

When you open the settings, WhisperBoard checks GitHub at most once a day and shows a card when a new
release exists. The APK comes from this repository only, is verified against the published SHA-256
file, and is then handed to the Android installer, which requires the same signing key as the
installed app. Nothing is downloaded or installed without your tap. The check can be turned off under
**About**. [Obtainium](https://github.com/ImranR98/Obtainium) users can track this repository too.
</details>

---

## Privacy

| What | Where it goes |
|------|---------------|
| **Your voice** | **Nowhere**, with the default local engine. With the optional cloud engine, to Deepgram, and only while you record. |
| **Dictated text** | Stays in the text field. Sent to Gemini **only** when you tap an AI action. |
| **API keys** | On your device, in the app's private storage. |
| **Network use** | Model download from Hugging Face, release check on GitHub (can be turned off), and the two optional cloud services above. |
| **Logs** | The debug log records durations and sizes, never what you said. |

No account, no analytics, no telemetry.

---

## Build from source

Requirements: Android Studio, or JDK 21 with the Android SDK (API 35).

```bash
git clone https://github.com/david-digitis/WhisperBoard.git
cd WhisperBoard
./gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. Unit tests for the dictation logic:

```bash
./gradlew :app:testDebugUnitTest --tests "helium314.keyboard.latin.whisper.*"
```

Release builds are signed with a keystore described by `keystore.properties` at the repository root
(gitignored); without it the release APK is unsigned. Maintainers publish with
`scripts/release.sh <version> <notes.md>`, which uploads the APK and its `.sha256` together: the
in-app updater refuses a release without the checksum.

---

## Tech stack

| Component | Technology |
|-----------|-----------|
| Keyboard | [HeliBoard](https://github.com/Helium314/HeliBoard) (Kotlin / Java, Compose settings) |
| Local speech recognition | [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) 2.0.4, [Parakeet Ultra](https://huggingface.co/csukuangfj/sherpa-onnx-nemo-parakeet-tdt-0.6b-ultra-int8) int8 |
| Voice activity detection | [Silero VAD](https://github.com/snakers4/silero-vad), bundled |
| Cloud speech (optional) | [Deepgram Nova-3](https://deepgram.com), WebSocket streaming |
| AI actions (optional) | [Gemini](https://ai.google.dev/) |
| Updates | GitHub Releases API, SHA-256 check, Android package installer |

Voice code lives in `app/src/main/java/helium314/keyboard/latin/whisper/`, the updater in
`latin/update/`. See [CONTRIBUTING.md](CONTRIBUTING.md) for a map.

---

## Roadmap

- [x] Live text while speaking
- [x] Voice input for other keyboards
- [x] In-app updates
- [x] Voice orders ("send", "cancel")
- [ ] System speech recognizer, so any app's mic button can use WhisperBoard
- [ ] Thread count adapted to the phone's CPU
- [ ] F-Droid (needs a reproducible sherpa-onnx build)

Have an idea? [Open an issue](https://github.com/david-digitis/WhisperBoard/issues), feature requests are welcome.

---

## Contributing

Bug reports with the app version, phone model and the steps to reproduce are the most useful thing
you can send. Pull requests are welcome too: see [CONTRIBUTING.md](CONTRIBUTING.md) for the layout
of the voice code, the tests and the few rules (one topic per PR, never log dictated text, no secrets).

---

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

Built by David at [Digitis](https://digitis.be).

---

<p align="center">
  <strong>If WhisperBoard saves you some typing, a :star: helps others find it.</strong>
</p>
