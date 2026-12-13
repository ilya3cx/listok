#!/usr/bin/env bash
# Запускает эмулятор (если он ещё не запущен), собирает и устанавливает приложение.
set -euo pipefail
source "$(dirname "$0")/android-env.sh"

ADB="$ANDROID_HOME/platform-tools/adb"
EMU="$ANDROID_HOME/emulator/emulator"
AVD="listok_pixel8"
SCREEN="/tmp/opencode/listok-screen.png"
EMU_LOG="/tmp/opencode/listok-emulator.log"

mkdir -p /tmp/opencode

if ! "$ADB" devices | grep -qE '^emulator-[0-9]+\s+device'; then
    echo "→ Запускаю эмулятор $AVD ..."
    QT_QPA_PLATFORM=xcb nohup "$EMU" -avd "$AVD" -gpu auto -no-snapshot -no-boot-anim -no-audio \
        >"$EMU_LOG" 2>&1 &
    "$ADB" wait-for-device
    until [ "$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do
        sleep 2
    done
    echo "→ Эмулятор загрузился"
fi

echo "→ Собираю APK ..."
"$GRADLE_BIN" -p "$PROJECT_DIR" assembleDebug --console=plain -q

APK="$PROJECT_DIR/app/build/outputs/apk/debug/app-debug.apk"
echo "→ Устанавливаю $APK"
"$ADB" install -r "$APK" >/dev/null

"$ADB" shell am force-stop com.listok.app || true
"$ADB" shell am start -n com.listok.app/.MainActivity >/dev/null
sleep 2

# Прокручиваем к началу экрана, чтобы скриншот был предсказуемым
"$ADB" shell input swipe 540 700 540 2200 200 >/dev/null 2>&1 || true
"$ADB" shell input swipe 540 700 540 2200 200 >/dev/null 2>&1 || true
sleep 1

"$ADB" exec-out screencap -p > "$SCREEN" || true
echo "→ Готово. Скриншот: $SCREEN"
