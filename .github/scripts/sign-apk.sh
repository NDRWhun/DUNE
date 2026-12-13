#!/usr/bin/env bash
# Signs an APK with zipalign and apksigner from the runner's Android SDK, with the same key settings as the release
# signing config in app/build.gradle.kts, and prints the signing certificate. Nothing from the project's build runs
# here.
#
# build.yml runs this in the release job, with the release key, and in every other run with a throwaway key, so the
# release signing is tried out in each pull request.
#
# Usage: sign-apk.sh <unsigned APK> <signed APK>
# Environment:
#   DUNE_KEYSTORE_FILE      PKCS #12 keystore
#   DUNE_KEYSTORE_PASSWORD  password of the keystore and of the key
#   DUNE_KEY_ALIAS          alias of the key (optional, "dune" by default)
set -euo pipefail

unsigned=$1
signed=$2

: "${DUNE_KEYSTORE_FILE:?DUNE_KEYSTORE_FILE is not set}"
: "${DUNE_KEYSTORE_PASSWORD:?DUNE_KEYSTORE_PASSWORD is not set}"

# The newest stable build tools
build_tools=$(find "$ANDROID_HOME/build-tools" -mindepth 1 -maxdepth 1 -type d -regextype posix-extended \
	-regex '.*/[0-9]+\.[0-9]+\.[0-9]+' | sort -V | tail -n 1)
if [ -z "$build_tools" ]; then
	echo "No Android build tools found in $ANDROID_HOME/build-tools" >&2
	exit 1
fi

aligned=$(mktemp --suffix=.apk)
trap 'rm -f "$aligned"' EXIT

"$build_tools/zipalign" -f -P 16 4 "$unsigned" "$aligned"
"$build_tools/apksigner" sign \
	--ks "$DUNE_KEYSTORE_FILE" \
	--ks-pass env:DUNE_KEYSTORE_PASSWORD \
	--key-pass env:DUNE_KEYSTORE_PASSWORD \
	--ks-key-alias "${DUNE_KEY_ALIAS:-dune}" \
	--v4-signing-enabled false \
	--out "$signed" \
	"$aligned"
"$build_tools/apksigner" verify --print-certs "$signed" | grep -E 'certificate (DN|SHA-256 digest)'
