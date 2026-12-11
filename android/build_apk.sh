#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
KEY_DIR="${XDG_CACHE_HOME:-${HOME}/.cache}/agent-inbox-android"
GRADLE_CACHE="${XDG_CACHE_HOME:-${HOME}/.cache}/agent-inbox-gradle"
VERSION_FILE="${KEY_DIR}/version_code"
SDK_IMAGE="${ANDROID_SDK_IMAGE:-ghcr.io/cirruslabs/android-sdk:36}"

mkdir -p "${KEY_DIR}" "${GRADLE_CACHE}"

if [ ! -f "${KEY_DIR}/debug.keystore" ]; then
    docker run --rm -u "$(id -u):$(id -g)" -v "${KEY_DIR}:/keys" \
        "${SDK_IMAGE}" \
        keytool -genkeypair -v -keystore /keys/debug.keystore \
        -storepass android -alias androiddebugkey -keypass android \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=AgentInboxDebug,O=AgentInbox,C=JP"
fi

if [ -f "${VERSION_FILE}" ]; then
    NEXT_CODE=$(( $(cat "${VERSION_FILE}") + 1 ))
else
    NEXT_CODE=2
fi
VERSION_NAME="0.1.${NEXT_CODE}"

echo "Building Agent Inbox Sideload APK versionCode=${NEXT_CODE} (${VERSION_NAME})..."

docker run --rm -u "$(id -u):$(id -g)" \
    -e GRADLE_USER_HOME=/gradle-cache \
    -v "${GRADLE_CACHE}:/gradle-cache" \
    -v "${KEY_DIR}:/keys:ro" \
    -v "${SCRIPT_DIR}:/work" \
    -w /work \
    "${SDK_IMAGE}" \
    ./gradlew assembleSideloadDebug \
    -PappVersionCode="${NEXT_CODE}" \
    -PappVersionName="${VERSION_NAME}" \
    --no-daemon

APK_PATH="${SCRIPT_DIR}/app/build/outputs/apk/debug/app-debug.apk"
SIDELOAD_APK_PATH="${SCRIPT_DIR}/app/build/outputs/apk/sideload/debug/app-sideload-debug.apk"
META_PATH="${SCRIPT_DIR}/app/build/outputs/apk/debug/latest.json"

# The bridge serves app/build/outputs/apk/debug/app-debug.apk, but this script
# builds the "sideload" flavor. Mirror the sideload APK into the path the bridge
# reads so in-app updates actually ship the fresh build.
mkdir -p "$(dirname "${APK_PATH}")"
cp "${SIDELOAD_APK_PATH}" "${APK_PATH}"

SHA256="$(sha256sum "${APK_PATH}" | awk '{print $1}')"
SIZE_BYTES="$(stat -c%s "${APK_PATH}")"
BUILT_AT="$(date -u +"%Y-%m-%dT%H:%M:%SZ")"

cat > "${META_PATH}" <<EOF
{
  "version_code": ${NEXT_CODE},
  "version_name": "${VERSION_NAME}",
  "apk_url": "/api/v1/app/apk",
  "size_bytes": ${SIZE_BYTES},
  "sha256": "${SHA256}",
  "built_at": "${BUILT_AT}"
}
EOF

echo "${NEXT_CODE}" > "${VERSION_FILE}"
echo "Done: ${APK_PATH} (v${VERSION_NAME}, code=${NEXT_CODE}, sha256=${SHA256})"