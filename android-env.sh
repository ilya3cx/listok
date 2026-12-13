# Общие пути для сборки и запуска приложения «Листок».
# Подключается из build.sh / run.sh, вручную: source android-env.sh

export JAVA_HOME=/var/home/kim/.local/share/jdk-21
export ANDROID_HOME=/var/home/kim/Android/Sdk
export ANDROID_AVD_HOME=/var/home/kim/.android/avd
export GRADLE_USER_HOME=/var/home/kim/.gradle
export GRADLE_BIN=/var/home/kim/.local/share/gradle/gradle-9.9.4/bin/gradle
export PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
