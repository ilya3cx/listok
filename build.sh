#!/usr/bin/env bash
# Собирает debug APK.
set -euo pipefail
source "$(dirname "$0")/android-env.sh"
exec "$GRADLE_BIN" -p "$PROJECT_DIR" assembleDebug --console=plain
