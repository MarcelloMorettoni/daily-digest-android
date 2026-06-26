#!/usr/bin/env bash
#
# build-apk.sh — headless APK builder for Daily Digest Edge.
#
# Builds the two product flavors and drops each APK in its own output folder:
#   gemma3/  → Gemma 3 via MediaPipe LLM Inference   (applicationId …​.gemma3)
#   gemma4/  → Gemma 4 via LiteRT-LM                 (applicationId …​.gemma4)
# Distinct applicationIds → both install side-by-side on one device.
#
# Detects a compatible JDK (17–21) and Android SDK, bootstraps Gradle + the
# wrapper if needed, then assembles. No Android Studio GUI required.
#
# Usage:
#   scripts/build-apk.sh                 # both flavors, debug (default)
#   scripts/build-apk.sh gemma3          # just gemma3, debug
#   scripts/build-apk.sh gemma4 release  # just gemma4, release (unsigned)
#   scripts/build-apk.sh both release    # both, release
#
# Override detection with env vars:
#   JAVA_HOME=/path/to/jdk21 ANDROID_SDK_ROOT=/path/to/Sdk scripts/build-apk.sh
#
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$PROJECT_DIR"

GRADLE_VERSION="8.9"
GRADLE_DIST_DIR="$PROJECT_DIR/.gradle-dist"

log()  { printf '\033[1;36m[build]\033[0m %s\n' "$*"; }
warn() { printf '\033[1;33m[warn ]\033[0m %s\n' "$*"; }
die()  { printf '\033[1;31m[error]\033[0m %s\n' "$*" >&2; exit 1; }

# --- 0. Parse args (flavor + build type, order-independent) -------------------
FLAVORS=""; BUILD_TYPE="debug"
for a in "$@"; do
  case "$a" in
    gemma3|gemma4) FLAVORS="$FLAVORS $a" ;;
    both|all)      FLAVORS="gemma3 gemma4" ;;
    debug)         BUILD_TYPE="debug" ;;
    release)       BUILD_TYPE="release" ;;
    *)             die "Unknown arg '$a' (use: gemma3|gemma4|both, debug|release)" ;;
  esac
done
[ -n "${FLAVORS// /}" ] || FLAVORS="gemma3 gemma4"
# Capitalise build type for Gradle task names (debug→Debug).
BT_CAP="$(tr '[:lower:]' '[:upper:]' <<<"${BUILD_TYPE:0:1}")${BUILD_TYPE:1}"

# --- 1. Find a JDK whose major version is 17..21 (AGP 8.5.2 requirement) ------
java_major() {
  "$1/bin/java" -version 2>&1 | awk -F'"' '/version/{print $2}' | awk -F. '{print ($1=="1")?$2:$1}'
}
detect_jdk() {
  local candidates=(
    "${JAVA_HOME:-}"
    "$HOME/.local/jdk"
    "/data/wsl_home_backup/snap/firefox/common/Downloads/android-studio/jbr"
    "/opt/android-studio/jbr"
    "$HOME/android-studio/jbr"
  )
  for d in /usr/lib/jvm/*; do candidates+=("$d"); done
  for c in "${candidates[@]}"; do
    [ -n "$c" ] && [ -x "$c/bin/java" ] || continue
    local v; v="$(java_major "$c" 2>/dev/null || echo 0)"
    if [ "$v" -ge 17 ] && [ "$v" -le 21 ]; then echo "$c"; return 0; fi
  done
  return 1
}
JAVA_HOME="$(detect_jdk)" || die "No JDK 17–21 found. Set JAVA_HOME to a compatible JDK."
export JAVA_HOME
log "JDK: $JAVA_HOME (major $(java_major "$JAVA_HOME"))"

# --- 2. Find the Android SDK --------------------------------------------------
detect_sdk() {
  local candidates=(
    "${ANDROID_SDK_ROOT:-}" "${ANDROID_HOME:-}"
    "/data/wsl_home_backup/Android/Sdk"
    "$HOME/Android/Sdk" "$HOME/Android/sdk"
    "/opt/android-sdk" "/usr/lib/android-sdk"
  )
  for c in "${candidates[@]}"; do
    [ -n "$c" ] && [ -d "$c/platforms" ] && { echo "$c"; return 0; }
  done
  return 1
}
ANDROID_SDK_ROOT="$(detect_sdk)" || die "No Android SDK found (need a dir with platforms/). Set ANDROID_SDK_ROOT."
export ANDROID_SDK_ROOT
export ANDROID_HOME="$ANDROID_SDK_ROOT"
log "Android SDK: $ANDROID_SDK_ROOT"
printf 'sdk.dir=%s\n' "$ANDROID_SDK_ROOT" > "$PROJECT_DIR/local.properties"

# --- 3. Ensure a Gradle launcher ---------------------------------------------
GRADLE=""
if [ -f "$PROJECT_DIR/gradlew" ] && [ -f "$PROJECT_DIR/gradle/wrapper/gradle-wrapper.jar" ]; then
  GRADLE="$PROJECT_DIR/gradlew"; log "Using project Gradle wrapper"
elif command -v gradle >/dev/null 2>&1; then
  GRADLE="gradle"; log "Using system Gradle: $(command -v gradle)"
else
  local_gradle="$GRADLE_DIST_DIR/gradle-$GRADLE_VERSION/bin/gradle"
  if [ ! -x "$local_gradle" ]; then
    log "No Gradle found — downloading Gradle $GRADLE_VERSION…"
    mkdir -p "$GRADLE_DIST_DIR"
    zip="$GRADLE_DIST_DIR/gradle-$GRADLE_VERSION-bin.zip"
    url="https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip"
    if command -v curl >/dev/null 2>&1; then curl -fL --retry 3 -o "$zip" "$url"
    elif command -v wget >/dev/null 2>&1; then wget -O "$zip" "$url"
    else die "Need curl or wget to download Gradle."; fi
    command -v unzip >/dev/null 2>&1 || die "Need 'unzip' to extract Gradle."
    unzip -q -o "$zip" -d "$GRADLE_DIST_DIR"
  fi
  GRADLE="$local_gradle"; log "Bootstrapped Gradle: $GRADLE"
  log "Generating Gradle wrapper…"
  "$GRADLE" -q wrapper --gradle-version "$GRADLE_VERSION" --no-daemon || warn "wrapper generation failed; continuing"
  [ -f "$PROJECT_DIR/gradlew" ] && [ -f "$PROJECT_DIR/gradle/wrapper/gradle-wrapper.jar" ] && GRADLE="$PROJECT_DIR/gradlew"
fi

# --- 4. Build each requested flavor and collect its APK ----------------------
ADB="$ANDROID_SDK_ROOT/platform-tools/adb"
TASKS=()
for f in $FLAVORS; do TASKS+=("assemble${f^}${BT_CAP}"); done   # e.g. assembleGemma3Debug
log "Gradle tasks: clean ${TASKS[*]}"
"$GRADLE" --no-daemon clean "${TASKS[@]}"

echo
RESULTS=()
for f in $FLAVORS; do
  outdir="$PROJECT_DIR/$f"
  mkdir -p "$outdir"
  apk="$(find "$PROJECT_DIR/app/build/outputs/apk/$f/$BUILD_TYPE" -name '*.apk' 2>/dev/null | sort | tail -1 || true)"
  if [ -n "$apk" ]; then
    dest="$outdir/daily-digest-$f.apk"
    cp -f "$apk" "$dest"
    sz="$(du -h "$dest" | cut -f1)"
    RESULTS+=("$f  ->  $dest  ($sz)")
    log "✅ $f: $dest ($sz)"
  else
    warn "$f: no APK found under app/build/outputs/apk/$f/$BUILD_TYPE"
  fi
done

echo
log "==================== SUMMARY ===================="
for r in "${RESULTS[@]}"; do log "$r"; done
[ ${#RESULTS[@]} -gt 0 ] && {
  log "Install both side-by-side:"
  for f in $FLAVORS; do
    [ -f "$PROJECT_DIR/$f/daily-digest-$f.apk" ] && \
      log "  \"$ADB\" install -r \"$PROJECT_DIR/$f/daily-digest-$f.apk\""
  done
}
log "================================================="
[ ${#RESULTS[@]} -gt 0 ] || die "No APKs were produced."
