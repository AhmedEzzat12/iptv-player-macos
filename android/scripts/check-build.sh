#!/bin/bash
# The Android counterpart of scripts/test.sh + swift build: unit tests (core on the JVM, Android modules) and debug
# builds of the TV and phone apps. Usage: android/scripts/check-build.sh [extra gradle args]
set -euo pipefail
source "$(dirname "$0")/env.sh"
cd "$ANDROID_DIR"
./gradlew --console=plain :core:test :core:animalsnifferMain :data:testDebugUnitTest :player:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug :mobile:testDebugUnitTest :mobile:assembleDebug "$@"
# JUnit silently skips @Test methods that return a value: make sure every written test ran.
python3 -I scripts/check-tests-ran.py core data player app mobile
