#!/usr/bin/env bash
# Publish a WhisperBoard release: signed APK + SHA-256 checksum, as a GitHub release.
#
#   scripts/release.sh 3.9 [notes.md]
#
# The in-app updater (app/src/main/java/helium314/keyboard/latin/update/) requires BOTH files
# on the release: WhisperBoard_<v>-release.apk and WhisperBoard_<v>-release.apk.sha256.
# Without the .sha256 asset, installed apps refuse to install the update.
#
# Needs: keystore.properties at the repo root (gitignored), the `gh` CLI logged in, a clean tree.
set -euo pipefail

VERSION="${1:?usage: scripts/release.sh <version> [notes.md]}"
NOTES="${2:-}"
TAG="v$VERSION"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if [[ -z "${JAVA_HOME:-}" && -d "/c/Program Files/Android/Android Studio/jbr" ]]; then
  export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"
fi

GRADLE_VERSION="$(sed -n 's/^ *versionName *= *"\(.*\)".*/\1/p' app/build.gradle.kts)"
if [[ "$GRADLE_VERSION" != "$VERSION" ]]; then
  echo "versionName in app/build.gradle.kts is '$GRADLE_VERSION', expected '$VERSION'. Bump it first." >&2
  exit 1
fi
if [[ ! -f keystore.properties ]]; then
  echo "keystore.properties missing: the release would be unsigned and installed apps would reject it." >&2
  exit 1
fi
if [[ -n "$(git status --porcelain)" ]]; then
  echo "Working tree not clean: commit or stash first." >&2
  exit 1
fi
if git rev-parse -q --verify "refs/tags/$TAG" >/dev/null; then
  echo "Tag $TAG already exists." >&2
  exit 1
fi

./gradlew assembleRelease

APK="app/build/outputs/apk/release/WhisperBoard_${VERSION}-release.apk"
[[ -f "$APK" ]] || { echo "APK not found at $APK" >&2; exit 1; }
(cd "$(dirname "$APK")" && sha256sum "$(basename "$APK")" > "$(basename "$APK").sha256")
SHA="$APK.sha256"
cat "$SHA"

git tag -a "$TAG" -m "WhisperBoard $VERSION"
git push origin "$TAG"

if [[ -n "$NOTES" ]]; then
  gh release create "$TAG" "$APK" "$SHA" --title "WhisperBoard $VERSION" --notes-file "$NOTES"
else
  gh release create "$TAG" "$APK" "$SHA" --title "WhisperBoard $VERSION" --generate-notes
fi
echo "Published $TAG with $(basename "$APK") and its .sha256"
