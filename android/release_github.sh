#!/usr/bin/env bash
# =============================================================================
# release_github.sh — sideload APK をビルドして GitHub Releases に公開する
#
# ビルドは android/build_apk.sh に完全委譲する（二重実装しない）。
# このスクリプトがやること: ビルド → タグ → main push → Release 作成 → 公開物の検証
#
# 使い方:
#   bash android/release_github.sh                 # 自動ノートでリリース
#   bash android/release_github.sh --notes-file notes.md
#   bash android/release_github.sh --draft         # draft で作る
#   bash android/release_github.sh --skip-build    # 既存APKを使う
#   bash android/release_github.sh --dry-run       # 何も変更せず計画だけ表示
# =============================================================================
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
KEY_DIR="${XDG_CACHE_HOME:-${HOME}/.cache}/agent-inbox-android"
VERSION_FILE="${KEY_DIR}/version_code"
APK_SRC="${SCRIPT_DIR}/app/build/outputs/apk/sideload/debug/app-sideload-debug.apk"

NOTES_FILE=""
DRAFT="false"
SKIP_BUILD="false"
DRY_RUN="false"

while [[ $# -gt 0 ]]; do
    case "$1" in
        --notes-file)
            [[ $# -ge 2 && -f "$2" ]] || { echo "エラー: --notes-file には既存ファイルを指定してください" >&2; exit 1; }
            NOTES_FILE="$(realpath "$2")"
            shift 2
            ;;
        --draft)     DRAFT="true"; shift ;;
        --skip-build) SKIP_BUILD="true"; shift ;;
        --dry-run)   DRY_RUN="true"; shift ;;
        -h|--help)
            sed -n '2,16p' "$0" | sed 's/^# \{0,1\}//'
            exit 0
            ;;
        *) echo "エラー: 不明な引数: $1" >&2; exit 1 ;;
    esac
done

cd "${REPO_ROOT}"

command -v gh >/dev/null || { echo "エラー: gh が見つかりません" >&2; exit 1; }
gh auth status >/dev/null 2>&1 || { echo "エラー: gh が未認証です（gh auth login）" >&2; exit 1; }

BRANCH="$(git rev-parse --abbrev-ref HEAD)"
if [[ "${BRANCH}" != "main" ]]; then
    echo "エラー: main ブランチで実行してください（現在: ${BRANCH}）" >&2
    exit 1
fi

# 1) ビルド（build_apk.sh が version_code を +1 し latest.json も更新する）
if [[ "${SKIP_BUILD}" != "true" && "${DRY_RUN}" != "true" ]]; then
    bash "${SCRIPT_DIR}/build_apk.sh"
fi

[[ -f "${VERSION_FILE}" ]] || { echo "エラー: ${VERSION_FILE} がありません（先にビルドが必要）" >&2; exit 1; }
[[ -f "${APK_SRC}" ]] || { echo "エラー: APK が見つかりません: ${APK_SRC}" >&2; exit 1; }

CODE="$(cat "${VERSION_FILE}")"
VERSION_NAME="0.1.${CODE}"
TAG="v${VERSION_NAME}"
ASSET_NAME="agent-inbox-${TAG}-sideload.apk"

# 2) タグ重複チェック（ローカル/リモート両方。dry-run では警告のみ）
TAG_EXISTS="false"
if git rev-parse -q --verify "refs/tags/${TAG}" >/dev/null; then
    TAG_EXISTS="true"
elif git ls-remote --exit-code --tags origin "refs/tags/${TAG}" >/dev/null 2>&1; then
    TAG_EXISTS="true"
fi
if [[ "${TAG_EXISTS}" == "true" ]]; then
    if [[ "${DRY_RUN}" == "true" ]]; then
        echo "注意: タグ ${TAG} は既に存在します（本番実行ならここで停止します）"
    else
        echo "エラー: タグ ${TAG} は既に存在します（version_code=${CODE}）" >&2
        exit 1
    fi
fi

# 3) アセット準備
STAGE="$(mktemp -d)"
trap 'rm -rf "${STAGE}"' EXIT
cp "${APK_SRC}" "${STAGE}/${ASSET_NAME}"
SHA256="$(sha256sum "${STAGE}/${ASSET_NAME}" | awk '{print $1}')"
SIZE_BYTES="$(stat -c%s "${STAGE}/${ASSET_NAME}")"
(cd "${STAGE}" && sha256sum "${ASSET_NAME}" > SHA256SUMS.txt)

# 4) リリースノート
if [[ -z "${NOTES_FILE}" ]]; then
    PREV_TAG="$(git describe --tags --abbrev=0 2>/dev/null || true)"
    if [[ -n "${PREV_TAG}" ]]; then
        RANGE="${PREV_TAG}..HEAD"
    else
        RANGE="-20"
    fi
    NOTES_FILE="${STAGE}/notes.md"
    {
        echo "# Agent Inbox ${TAG} (build ${CODE})"
        echo
        echo "## Changes"
        git log --no-merges --pretty='- %s' ${RANGE} || true
        echo
        echo "## Install / Sideload"
        echo "- APK: \`${ASSET_NAME}\` (\`io.github.kirintrop.agentinbox.sideload\`)"
        echo "- SHA-256: \`${SHA256}\`"
        echo "- Compatible with [Obtainium](https://github.com/ImranR98/Obtainium) via this repository URL."
        echo "- Update the bridge on the host as well (\`git pull\` then \`systemctl --user restart agent-inbox-bridge\`)."
    } > "${NOTES_FILE}"
fi

echo "== release plan =="
echo "  tag        : ${TAG}"
echo "  apk        : ${ASSET_NAME} (${SIZE_BYTES} bytes)"
echo "  sha256     : ${SHA256}"
echo "  draft      : ${DRAFT}"
echo "  notes      : ${NOTES_FILE}"
echo "  commits    : $(git rev-list --count origin/main..HEAD 2>/dev/null || echo '?') ahead of origin/main"

if [[ "${DRY_RUN}" == "true" ]]; then
    echo "== dry-run: ここから先（tag/push/release）は実行しません =="
    sed -n '1,20p' "${NOTES_FILE}"
    exit 0
fi

# 5) main とタグを push
if [[ -n "$(git rev-list origin/main..HEAD 2>/dev/null)" ]]; then
    git push origin HEAD:main
fi
git tag -a "${TAG}" -m "Agent Inbox ${TAG} (build ${CODE})"
git push origin "refs/tags/${TAG}"

# 6) Release 作成
DRAFT_ARGS=()
[[ "${DRAFT}" == "true" ]] && DRAFT_ARGS+=(--draft)
gh release create "${TAG}" \
    --verify-tag \
    --title "${TAG}" \
    --notes-file "${NOTES_FILE}" \
    "${DRAFT_ARGS[@]}" \
    "${STAGE}/${ASSET_NAME}" "${STAGE}/SHA256SUMS.txt"

# 7) 公開物の検証（未認証DLで sha 一致を確認）
VERIFY_DIR="$(mktemp -d)"
trap 'rm -rf "${STAGE}" "${VERIFY_DIR}"' EXIT
ASSET_URL="https://github.com/$(gh repo view --json nameWithOwner --jq .nameWithOwner)/releases/download/${TAG}/${ASSET_NAME}"
if [[ "${DRAFT}" == "true" ]]; then
    echo "draft のため公開URL検証はスキップ: ${ASSET_URL}"
else
    curl -sL -o "${VERIFY_DIR}/${ASSET_NAME}" "${ASSET_URL}"
    (cd "${VERIFY_DIR}" && sha256sum -c "${STAGE}/SHA256SUMS.txt")
    echo "verified: ${ASSET_URL}"
fi

echo "Done: $(gh release view "${TAG}" --json url --jq .url)"
