#!/bin/sh
# Signs the built files as KarimCodes. The first versions were signed with the debug
# key; the "lineage" file proves to Android that the new key replaces it, so updates
# keep the profiles. The keys are not in the repository; LEEN_KEYS says where they are.
set -e
cd "$(dirname "$0")/.."
keys="${LEEN_KEYS:-app-signing-key}"
signer="$(ls -d "${ANDROID_HOME:-$HOME/Android/Sdk}"/build-tools/* | sort -V | tail -1)/apksigner"
mkdir -p app/build/outputs/signed
for abi in arm64-v8a x86_64; do
    out="app/build/outputs/signed/leen-$abi.apk"
    "$signer" sign --out "$out" --v4-signing-enabled false \
        --ks "$keys/debug.keystore" --ks-pass pass:android \
        --next-signer --ks "$keys/leen.keystore" --ks-pass "file:$keys/password" \
        --lineage "$keys/lineage" --rotation-min-sdk-version 28 \
        "app/build/outputs/apk/release/app-$abi-release.apk"
    "$signer" verify "$out"
    echo "$out"
done
