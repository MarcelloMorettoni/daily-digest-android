# Contributing to Daily Digest Edge

Thanks for your interest! This is a small, privacy-first Android app and contributions
are very welcome — bug fixes, new source connectors, device-specific model presets,
translations, UI polish, and especially anything that strengthens the privacy story.

## Guiding principles

1. **On-device first.** Inference, narration, and storage must stay local. Any change
   that introduces a server round-trip for user content will not be accepted.
2. **No tracking.** No analytics, crash reporting, ads, or third-party SDKs that phone
   home. Keep the dependency list lean and auditable.
3. **Be honest in [PRIVACY.md](PRIVACY.md).** If a change alters what touches the
   network, update that document in the same PR.

## Building

Requirements: Android Studio Ladybug (2024.2)+ or a JDK 17–21 + the Android SDK
(platform 35, build-tools 34). A physical device with ≥ 6 GB RAM is recommended to run
the LLM.

```bash
# Android Studio: Open the project and let it sync.

# Command line (no Android Studio needed):
./gradlew assembleGemma3Debug      # Gemma 3 / MediaPipe flavor
./gradlew assembleGemma4Debug      # Gemma 4 / LiteRT-LM flavor

# Or build both into ./gemma3 and ./gemma4 with the helper script:
scripts/build-apk.sh both debug
```

The Gradle wrapper is committed, so you don't need a local Gradle install.

## Product flavors

One codebase, two flavors so both can be installed and A/B tested side-by-side:

| Flavor | applicationId | Engine | Model format |
|---|---|---|---|
| `gemma3` | `com.dailydigest.edge.gemma3` | MediaPipe LLM Inference | `.task` |
| `gemma4` | `com.dailydigest.edge.gemma4` | LiteRT-LM | `.litertlm` |

Each engine's dependency is isolated in its own source set (`app/src/gemma3`,
`app/src/gemma4`). Shared code in `app/src/main` is engine-agnostic and goes through the
`LlmEngine` interface + a per-flavor `LocalEngineFactory`. Per-flavor model defaults are
injected via `BuildConfig`.

## Toolchain pinning (please don't "upgrade" these without reading)

These versions are deliberate; bumping them naively breaks the `gemma4` build:

- **Kotlin 2.2.21 + KSP 2.2.21-2.0.5** — the highest Kotlin with a published KSP.
- **`-Xskip-metadata-version-check`** — LiteRT-LM ships Kotlin-2.3.0 metadata, one
  minor ahead of our toolchain.
- **No Room / no KSP annotation processing for our own code.** KSP2 crashes parsing
  LiteRT-LM's bytecode (`unexpected jvm signature V`), so history/config persist as
  plain JSON (`DigestStore`, `ConfigStore`). Please don't reintroduce KSP while
  LiteRT-LM is a dependency.

## Code style

- Kotlin, Jetpack Compose, Material 3. Match the existing structure and comment density.
- Keep modules focused: `data/`, `sources/`, `llm/`, `tts/`, `pipeline/`, `ui/`.

## Pull requests

- Keep PRs focused and describe the change and how you tested it (device + which flavor).
- For a new source type, add a connector under `sources/` returning normalised items and
  wire it into the pipeline, mirroring `RssFetcher`.
- By contributing, you agree your contributions are licensed under the project's
  [Apache-2.0 License](LICENSE).
