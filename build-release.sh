#!/bin/bash
# Builds the signed, obfuscated package for Google Play:  bash build-release.sh
set -euo pipefail
cd "$(dirname "$0")"

KEYSTORE="${UPLOAD_KEYSTORE:-$HOME/gabl-upload-key.jks}"
KEY_ALIAS="${UPLOAD_KEY_ALIAS:-upload}"

# Use the same JDK as the Gradle build
if [ -z "${JAVA_HOME:-}" ]; then
    JAVA_HOME="$(sed -n 's/^org.gradle.java.home=//p' gradle.properties)"
    export JAVA_HOME
fi

if [ ! -f "$KEYSTORE" ]; then
    echo "No upload key yet. Creating one at $KEYSTORE"
    echo "Choose a password of at least 6 characters and store it safely."
    "$JAVA_HOME/bin/keytool" -genkeypair -v -storetype PKCS12 \
        -keystore "$KEYSTORE" -alias "$KEY_ALIAS" \
        -keyalg RSA -keysize 4096 -validity 10000
    echo "IMPORTANT: back up $KEYSTORE and its password outside this computer."
fi

read -r -s -p "Upload key password: " UPLOAD_KEYSTORE_PASSWORD
echo
export UPLOAD_KEYSTORE="$KEYSTORE" UPLOAD_KEY_ALIAS="$KEY_ALIAS" UPLOAD_KEYSTORE_PASSWORD

# Check the password now instead of at the end of the build
if ! "$JAVA_HOME/bin/keytool" -list -keystore "$KEYSTORE" -alias "$KEY_ALIAS" \
    -storepass:env UPLOAD_KEYSTORE_PASSWORD > /dev/null 2>&1; then
    echo "The password or the key alias is wrong." >&2
    exit 1
fi

sh ./gradlew testDebugUnitTest bundleRelease assembleRelease

echo
echo "For Google Play:      app/build/outputs/bundle/release/app-release.aab"
echo "To test on a phone:   app/build/outputs/apk/release/app-release.apk"
