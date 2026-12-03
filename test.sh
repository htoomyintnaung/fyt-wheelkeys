#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build/tests
TASK_JAVA="${JAVA_HOME:+$JAVA_HOME/bin/}"
"${TASK_JAVA}javac" --release 8 -encoding UTF-8 -d build/tests app/src/main/java/dev/wheelkeys/editor/{Actions,KeyConfig,KeyFiles}.java tests/ConfigTest.java
"${TASK_JAVA}java" -cp build/tests dev.wheelkeys.editor.ConfigTest
