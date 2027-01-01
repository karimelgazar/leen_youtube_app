#!/bin/sh
# Builds, tests and signs the app on this computer. Releases are built by GitHub.
set -e
cd "$(dirname "$0")/.."
mise exec -- ./gradlew assembleRelease testDebugUnitTest --console=plain
mise exec -- tools/sign.sh
