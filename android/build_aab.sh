#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
SIGNING_DIR="${XDG_CONFIG_HOME:-${HOME}/.config}/agent-inbox/android-signing"
GRADLE_CACHE="${XDG_CACHE_HOME:-${HOME}/.cache}/agent-inbox-gradle"
VERSION_FILE="${SIGNING_DIR}/play_version_code"
SDK_IMAGE="${ANDROID_SDK_IMAGE:-ghcr.io/cirruslabs/android-sdk:36}"

mkdir -p "${SIGNING_DIR}" "${GRADLE_CACHE}"
chmod 700 "${SIGNING_DIR}"

KEYSTORE_FILE="${SIGNING_DIR}/upload.keystore"
SIGNING_ENV="${SIGNING_DIR}/signing.env"

if [ ! -f "${KEYSTORE_FILE}" ] || [ ! -f "${SIGNING_ENV}" ]; then
    echo "Generating new Play upload keystore in ${SIGNING_DIR} (outside git repo)..."
    GEN_PASS="$(python3 -c 'import secrets; print(secrets.token_urlsafe(24))')"
    cat > "${SIGNING_ENV}" <<EOF
ANDROID_KEY_ALIAS=upload
ANDROID_KEYSTORE_PASSWORD=${GEN_PASS}
ANDROID_KEY_PASSWORD=${GEN_PASS}
EOF
    chmod 600 "${SIGNING_ENV}"
    rm -f "${KEYSTORE_FILE}"
    docker run --rm -u "$(id -u):$(id -g)" -v "${SIGNING_DIR}:/signing" \
        "${SDK_IMAGE}" \
        keytool -genkeypair -v -keystore /signing/upload.keystore \
        -storepass "${GEN_PASS}" -alias upload -keypass "${GEN_PASS}" \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=AgentInboxUpload,O=AgentInbox,C=JP"
    chmod 600 "${KEYSTORE_FILE}"
fi

# shellcheck disable=SC1090
source "${SIGNING_ENV}"

if [ -n "${APP_VERSION_CODE:-}" ]; then
    NEXT_CODE="${APP_VERSION_CODE}"
elif [ -f "${VERSION_FILE}" ]; then
    NEXT_CODE=$(( $(cat "${VERSION_FILE}") + 1 ))
else
    NEXT_CODE=1
fi
VERSION_NAME="${APP_VERSION_NAME:-0.1.${NEXT_CODE}}"

echo "Building Play Release AAB versionCode=${NEXT_CODE} (${VERSION_NAME})..."

docker run --rm -u "$(id -u):$(id -g)" \
    -e GRADLE_USER_HOME=/gradle-cache \
    -e ANDROID_KEYSTORE_PATH=/signing/upload.keystore \
    -e ANDROID_KEYSTORE_PASSWORD="${ANDROID_KEYSTORE_PASSWORD}" \
    -e ANDROID_KEY_ALIAS="${ANDROID_KEY_ALIAS}" \
    -e ANDROID_KEY_PASSWORD="${ANDROID_KEY_PASSWORD}" \
    -v "${GRADLE_CACHE}:/gradle-cache" \
    -v "${SIGNING_DIR}:/signing:ro" \
    -v "${SCRIPT_DIR}:/work" \
    -w /work \
    "${SDK_IMAGE}" \
    ./gradlew bundlePlayRelease \
    -PappVersionCode="${NEXT_CODE}" \
    -PappVersionName="${VERSION_NAME}" \
    --no-daemon

AAB_PATH="${SCRIPT_DIR}/app/build/outputs/bundle/playRelease/app-play-release.aab"
SHA256="$(sha256sum "${AAB_PATH}" | awk '{print $1}')"
SIZE_BYTES="$(stat -c%s "${AAB_PATH}")"

echo "Verifying AAB signature..."
docker run --rm -u "$(id -u):$(id -g)" \
    -v "${SCRIPT_DIR}:/work:ro" \
    "${SDK_IMAGE}" \
    jarsigner -verify "/work/app/build/outputs/bundle/playRelease/app-play-release.aab"

echo "${NEXT_CODE}" > "${VERSION_FILE}"
echo "Done: ${AAB_PATH} (v${VERSION_NAME}, code=${NEXT_CODE}, size=${SIZE_BYTES}, sha256=${SHA256})"