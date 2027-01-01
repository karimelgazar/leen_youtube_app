#!/bin/sh
# Builds the app and signs it as KarimCodes. Earlier versions were signed with the
# debug key; the "lineage" file proves to Android that the new key replaces it, so
# updates keep the profiles. The keys are not in this repository.
set -e
cd "$(dirname "$0")/.."
keys="$HOME/.android/karimcodes"
signer="$(ls -d "$HOME"/Android/Sdk/build-tools/* | sort -V | tail -1)/apksigner"
mise exec -- ./gradlew assembleRelease testDebugUnitTest --console=plain
mkdir -p app/build/outputs/signed
for abi in arm64-v8a x86_64; do
    out="app/build/outputs/signed/leen-$abi.apk"
    mise exec -- "$signer" sign --out "$out" --v4-signing-enabled false \
        --ks "$HOME/.android/debug.keystore" --ks-pass pass:android \
        --next-signer --ks "$keys/leen.keystore" --ks-pass "file:$keys/password" \
        --lineage "$keys/lineage" --rotation-min-sdk-version 28 \
        "app/build/outputs/apk/release/app-$abi-release.apk"
    echo "$out"
done
