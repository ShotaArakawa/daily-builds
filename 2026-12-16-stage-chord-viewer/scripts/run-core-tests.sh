#!/usr/bin/env bash
# Android SDK なしで core パッケージ(純Java)の単体テストを走らせる。
# JUnit 4 の jar を JUNIT_JAR / HAMCREST_JAR で指定(未指定なら Gradle 同梱のものを探す)。
set -euo pipefail
cd "$(dirname "$0")/.."
GL=$(dirname "$(readlink -f "$(command -v gradle)")")/../lib
JUNIT_JAR=${JUNIT_JAR:-$(ls "$GL"/junit-4*.jar | head -1)}
HAMCREST_JAR=${HAMCREST_JAR:-$(ls "$GL"/hamcrest-core-*.jar | head -1)}
OUT=$(mktemp -d)
CP="$JUNIT_JAR:$HAMCREST_JAR"
PKG=app/src/main/java/com/shotaarakawa/stagesheet/core
TPKG=app/src/test/java/com/shotaarakawa/stagesheet/core
javac -encoding UTF-8 --release 11 -Xlint:all -d "$OUT" $PKG/*.java
javac -encoding UTF-8 --release 11 -cp "$OUT:$CP" -d "$OUT" $TPKG/*.java
CLASSES=$(cd $TPKG && ls *Test.java | sed 's/\.java$//; s/^/com.shotaarakawa.stagesheet.core./')
java -cp "$OUT:$CP" org.junit.runner.JUnitCore $CLASSES
