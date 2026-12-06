#!/usr/bin/env bash
set -euo pipefail

# CinePixel Release Helper (Git Bash / Linux / macOS)
# Usage:
#   ./scripts/release.sh [--version 1.0.2] [--version-code 2] [--branch main]
#                        [--remote origin] [--message "Release notes"]
#                        [--dry-run] [--no-push] [--force] [--allow-dirty]

VERSION=""
VERSION_CODE=""
BRANCH=""
REMOTE="origin"
MESSAGE=""
DRY_RUN="false"
NO_PUSH="false"
FORCE="false"
ALLOW_DIRTY="false"

while [[ $# -gt 0 ]]; do
  case "$1" in
    -v|--version) VERSION="$2"; shift 2 ;;
    --version-code) VERSION_CODE="$2"; shift 2 ;;
    -b|--branch) BRANCH="$2"; shift 2 ;;
    -r|--remote) REMOTE="$2"; shift 2 ;;
    -m|--message) MESSAGE="$2"; shift 2 ;;
    --dry-run) DRY_RUN="true"; shift ;;
    --no-push) NO_PUSH="true"; shift ;;
    --force) FORCE="true"; shift ;;
    --allow-dirty) ALLOW_DIRTY="true"; shift ;;
    -h|--help)
      sed -n '3,9p' "$0"
      exit 0
      ;;
    *)
      echo "Argumen tidak dikenal: $1" >&2
      exit 1
      ;;
  esac
done

REPO_ROOT="$(git rev-parse --show-toplevel)"
cd "$REPO_ROOT"

GRADLE_FILE="app/build.gradle.kts"
if [[ ! -f "$GRADLE_FILE" ]]; then
  echo "File tidak ditemukan: $GRADLE_FILE" >&2
  exit 1
fi

CURRENT_BRANCH="$(git rev-parse --abbrev-ref HEAD)"
if [[ "$CURRENT_BRANCH" == "HEAD" ]]; then
  echo "Repositori dalam kondisi detached HEAD." >&2
  exit 1
fi
TARGET_BRANCH="${BRANCH:-$CURRENT_BRANCH}"

if [[ "$ALLOW_DIRTY" != "true" ]] && [[ -n "$(git status --porcelain)" ]]; then
  echo "Working tree belum bersih. Commit/stash dulu atau pakai --allow-dirty." >&2
  git status -s >&2
  exit 1
fi

CURRENT_CODE="$(grep -E 'versionCode\s*=\s*[0-9]+' "$GRADLE_FILE" | head -n1 | sed -E 's/.*=\s*([0-9]+).*/\1/')"
CURRENT_NAME="$(grep -E 'versionName\s*=\s*"[^"]+"' "$GRADLE_FILE" | head -n1 | sed -E 's/.*"([^"]+)".*/\1/')"

# Determine highest version across Gradle and remote v* tags
REMOTE_TAGS="$(git ls-remote --tags "$REMOTE" 'refs/tags/v*' 2>/dev/null | awk -F'refs/tags/' '{print $2}' | sed 's/\^{}$//' | sort -u || true)"

if [[ -z "$VERSION" ]]; then
  HIGHEST="$(printf "%s\n%s\n" "$CURRENT_NAME" "$(echo "$REMOTE_TAGS" | sed 's/^v//')" | grep -E '^[0-9]+\.[0-9]+\.[0-9]+$' | sort -V | tail -n1)"
  IFS='.' read -r MAJ MIN PAT <<< "$HIGHEST"
  TARGET_VERSION="${MAJ}.${MIN}.$((PAT + 1))"
else
  TARGET_VERSION="${VERSION#v}"
  if [[ ! "$TARGET_VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-[0-9A-Za-z.-]+)?$ ]]; then
    echo "Format --version tidak valid: $VERSION" >&2
    exit 1
  fi
fi

TARGET_TAG="v${TARGET_VERSION}"
TARGET_CODE="${VERSION_CODE:-$((CURRENT_CODE + 1))}"
TAG_MSG="${MESSAGE:-Release CinePixel ${TARGET_TAG}}"

echo "==> Rencana Rilis"
echo "    Tag         : $TARGET_TAG"
echo "    versionName : $CURRENT_NAME -> $TARGET_VERSION"
echo "    versionCode : $CURRENT_CODE -> $TARGET_CODE"
echo "    Push branch : $REMOTE/$TARGET_BRANCH"

if [[ "$FORCE" != "true" ]]; then
  if git rev-parse -q --verify "refs/tags/$TARGET_TAG" >/dev/null 2>&1 || echo "$REMOTE_TAGS" | grep -qx "$TARGET_TAG"; then
    echo "Tag $TARGET_TAG sudah ada. Gunakan --version lain atau --force." >&2
    exit 1
  fi
fi

if [[ "$NO_PUSH" != "true" ]]; then
  REMOTE_SHA="$(git ls-remote --heads "$REMOTE" "refs/heads/$TARGET_BRANCH" | awk '{print $1}' | head -n1 || true)"
  if [[ -n "$REMOTE_SHA" ]] && ! git merge-base --is-ancestor "$REMOTE_SHA" HEAD 2>/dev/null; then
    echo "WARN: Branch lokal ($CURRENT_BRANCH) tertinggal dari $REMOTE/$TARGET_BRANCH (${REMOTE_SHA:0:7})." >&2
    echo "      Jalankan: git fetch $REMOTE $TARGET_BRANCH && git merge $REMOTE/$TARGET_BRANCH" >&2
    if [[ "$DRY_RUN" != "true" ]]; then
      exit 1
    fi
  fi
fi

if [[ "$DRY_RUN" == "true" ]]; then
  echo "==> DRY RUN: tidak ada perubahan yang ditulis atau di-push."
  exit 0
fi

# Update versionCode & versionName
sed -i.bak -E "s/(versionCode[[:space:]]*=[[:space:]]*)[0-9]+/\1${TARGET_CODE}/" "$GRADLE_FILE"
sed -i.bak -E "s/(versionName[[:space:]]*=[[:space:]]*\")[^\"]+(\")/\1${TARGET_VERSION}\2/" "$GRADLE_FILE"
rm -f "${GRADLE_FILE}.bak"

git add -- "$GRADLE_FILE"
if ! git diff --cached --quiet -- "$GRADLE_FILE"; then
  git commit -m "release: $TARGET_TAG"
fi

if [[ "$FORCE" == "true" ]]; then
  git tag -fa "$TARGET_TAG" -m "$TAG_MSG"
else
  git tag -a "$TARGET_TAG" -m "$TAG_MSG"
fi

if [[ "$NO_PUSH" == "true" ]]; then
  echo "==> Selesai lokal (--no-push). Push manual:"
  echo "    git push $REMOTE HEAD:$TARGET_BRANCH"
  echo "    git push $REMOTE refs/tags/$TARGET_TAG"
  exit 0
fi

git push "$REMOTE" "HEAD:$TARGET_BRANCH"
if [[ "$FORCE" == "true" ]]; then
  git push "$REMOTE" "refs/tags/$TARGET_TAG" --force
else
  git push "$REMOTE" "refs/tags/$TARGET_TAG"
fi

echo "==> Push selesai! GitHub Actions akan membuild APK & mempublikasikan Release $TARGET_TAG."
