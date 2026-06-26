# Daily Digest Edge

**A private, on-device daily news briefing for Android.** It gathers the sources you
care about, summarises them into a spoken briefing with an LLM that runs **entirely on
your phone**, and reads it aloud — **no backend, no account, no cloud AI, no tracking.**

![License](https://img.shields.io/badge/license-Apache--2.0-blue)
![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-green)
![AI](https://img.shields.io/badge/AI-100%25%20on--device-purple)
![Privacy](https://img.shields.io/badge/telemetry-none-brightgreen)

> This is a **data-privacy project.** The entire point is to get a useful, personalised
> briefing *without* handing your interests, your reading habits, or the result to any
> server. The summarisation model runs locally; after a one-time model download the app
> works fully offline. See **[PRIVACY.md](PRIVACY.md)** for the precise, honest threat
> model.

```
RSS sources ──► on-device LLM (Gemma 3 / Gemma 4) ──► spoken briefing ──► on-device TTS
   OkHttp + XmlPull        Google AI Edge / LiteRT-LM                  Android TextToSpeech
                         (no network — runs on your phone)
```

## Why it exists

Most "AI news summary" apps send what you read to a cloud model. This one doesn't.
Everything that touches your content — gathering, summarising, narrating, storing —
happens on the device. The only bytes that ever leave your phone are (1) fetching the
public RSS feeds you configure and (2) a **one-time** model download (which you can
even sideload to avoid). Nothing else. No analytics. No identifiers. No backend.

## Features

- **Sources** — RSS/Atom feeds grouped by category (Technology, Geopolitics, EU,
  Markets), fetched and parsed on-device. Add / remove / toggle / test your own.
- **On-device synthesis** — a local Gemma model turns the day's headlines into a
  flowing spoken briefing. Two engines (see flavors below).
- **On-device narration** — Android's built-in Text-to-Speech reads it aloud.
- **Local history** — every briefing is stored on the device (plain JSON), never synced.
- **Fully offline** after the model is in place — airplane-mode friendly.
- **Open source & auditable** — the only networking code is two small files.

## Two builds: Gemma 3 and Gemma 4

One codebase ships as **two product flavors** with distinct app IDs, so you can install
both and compare them side-by-side:

| Flavor | App | Engine | Model | Download |
|---|---|---|---|---|
| **gemma3** | Daily Digest (G3) | MediaPipe LLM Inference | Gemma 3 1B (`.task`) | ~550 MB |
| **gemma4** | Daily Digest (G4) | LiteRT-LM | Gemma 4 E2B (`.litertlm`) | ~2.6 GB |

Gemma 4 (LiteRT-LM) is Google's newer on-device stack; Gemma 3 (MediaPipe) is lighter
and runs on more modest devices. A third engine, **Gemini Nano via AICore**, is wired
behind the same interface but disabled by default (gated SDK / limited devices).

## Build

Requirements: Android Studio Ladybug (2024.2)+ **or** a JDK 17–21 + Android SDK
(platform 35, build-tools 34). A device with ≥ 6 GB RAM is recommended for the LLM.

```bash
# Android Studio: Open the project and sync.

# Command line (the Gradle wrapper is committed — no local Gradle needed):
./gradlew assembleGemma3Debug
./gradlew assembleGemma4Debug

# Or build both into ./gemma3 and ./gemma4 with the helper script:
scripts/build-apk.sh both debug
```

Install both side-by-side:

```bash
adb install -r gemma3/daily-digest-gemma3.apk
adb install -r gemma4/daily-digest-gemma4.apk
```

## Getting a model

The app ships **without** model weights (keeps the APK small; respects model terms).
Set the model up in **Settings → Model**:

- **Download in-app** — the default URL points at the matching model on Hugging Face.
  Paste a Hugging Face token if the repo is gated. Gemma weights are governed by the
  [Gemma Terms of Use](https://ai.google.dev/gemma/terms); accept them on the model page
  if prompted (some repos are gated and require a one-time "Acknowledge license" click).
- **Sideload** — fastest for the big Gemma 4 file, and keeps even the model off the
  network:
  ```bash
  adb push gemma-4-E2B-it.litertlm /sdcard/Download/
  ```
  then **Settings → Model → Import file**.

For best speed on Gemma 4, point the model URL at a device-specific `.litertlm` variant
(e.g. `gemma-4-E2B-it_qualcomm_sm8750.litertlm`); the app otherwise falls back from GPU
to CPU automatically.

## Privacy

The privacy model is the product. Read **[PRIVACY.md](PRIVACY.md)** for exactly what
does and doesn't leave your device — including the honest edges (feed publishers see a
request; the model is downloaded once). All inference and narration are on-device; there
is no backend and no telemetry.

## Architecture

```
app/src/main/java/com/dailydigest/edge/
  DailyDigestApp.kt        Application + tiny DI container
  MainActivity.kt          Compose host + bottom navigation
  data/                    Config + JSON stores (ConfigStore, DigestStore)
  sources/                 RSS/Atom fetch + parse (the only feed-network code)
  llm/                     LlmEngine interface, PromptBuilder, ModelManager (one-time download)
  tts/                     Narrator (Android TextToSpeech)
  pipeline/                DigestPipeline (gather → synthesise → parse)
  ui/                      Compose screens (Briefing / Sources / History / Settings)
app/src/gemma3/            MediaPipeLlmEngine (Gemma 3) + LocalEngineFactory
app/src/gemma4/            LiteRtLmEngine (Gemma 4) + LocalEngineFactory
```

## Relation to the server version

This is the mobile, fully-on-device sibling of a self-hosted server project that did the
same thing with Ollama + Piper. Here the cloud/server pieces are replaced by on-device
equivalents: Ollama → Gemma (MediaPipe / LiteRT-LM), Piper → Android TextToSpeech,
SQLite/FastAPI → local JSON + Jetpack Compose.

## Contributing

Contributions welcome — see **[CONTRIBUTING.md](CONTRIBUTING.md)**. Please keep it
on-device and tracking-free, and update `PRIVACY.md` if a change affects the network.

## License

[Apache License 2.0](LICENSE). Model weights are not included and remain subject to their
own terms (see [NOTICE](NOTICE)).
