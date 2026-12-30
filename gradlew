#!/usr/bin/env sh
# Gradle Wrapper 启动脚本（与 Gradle 8.14.9 配套）
set -e
APP_HOME=$(cd "$(dirname "$0")" && pwd)
if [ -n "$JAVA_HOME" ]; then
    JAVACMD="$JAVA_HOME/bin/java"
else
    JAVACMD=java
fi
if ! command -v "$JAVACMD" >/dev/null 2>&1; then
    echo "ERROR: JAVA_HOME is not set and no 'java' command could be found." >&2
    exit 1
fi
exec "$JAVACMD" -classpath "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" \
    "-Dorg.gradle.appname=gradlew" org.gradle.wrapper.GradleWrapperMain "$@"
