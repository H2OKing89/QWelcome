#!/usr/bin/env bash
#
# release.sh — Build the signed app for a version tag and publish it.
#
# GitLab runs this for every vX.Y.Z tag (jobs "release" and "publish" in .gitlab-ci.yml):
#   scripts/release.sh check     tag, version, changelog and secrets are right
#   scripts/release.sh build     signed APK in release/, signed with the known key, and the mapping file for it
#   scripts/release.sh publish   GitHub release with that APK
#
# The app is published on GitHub because every installed phone looks for updates there.

set -euo pipefail

readonly GITHUB_REPOSITORY="H2OKing89/Hello_by_QKing"
# Another address is only for trying the script on a computer. GitLab always talks to GitHub itself.
[ -z "${CI:-}" ] || unset GITHUB_API
readonly GITHUB_API="${GITHUB_API:-https://api.github.com}/repos/$GITHUB_REPOSITORY"
readonly PACKAGE_ID="com.kingpaging.qwelcome"
# The certificate of every version released so far. Phones refuse an update signed with another one.
readonly SIGNING_CERTIFICATE="12498f69595dc4360f43e07eab2d568f7d7f90fb11fa3cfbe4335e230e60f460"
# The app registered in the Firebase console, as Google's crash service knows it. The ID ending in
# 351b802ecee6a11d434a00 in the history no longer exists there. No release was ever built with it: all
# versions up to 2.7.3 contain a made-up configuration.
readonly FIREBASE_PROJECT_ID="qwelcome-7de54187"
readonly FIREBASE_APP_ID="1:485478923777:android:7af7b58405091281434a00"
readonly MIRROR_ATTEMPTS="${MIRROR_ATTEMPTS:-30}"
readonly MIRROR_PAUSE_SECONDS="${MIRROR_PAUSE_SECONDS:-10}"

cd "$(dirname "$0")/.."

fail() {
    echo "Error: $*" >&2
    exit 1
}

readonly TAG="${CI_COMMIT_TAG:?This runs for a version tag only}"
readonly VERSION="${TAG#v}"
readonly APK="release/Hello-by-QKing-v${VERSION}.apk"

property() { sed -n "s/^$1=//p" version.properties | tr -d '\r'; }

changelog() {
    awk -v ver="$VERSION" '
        index($0, "## [" ver "]") == 1 { found = 1; next }
        found && /^## \[/ { exit }
        found { print }
    ' CHANGELOG.md | sed '/./,$!d' | sed -e :a -e '/^[[:space:]]*$/{$d;N;ba' -e '}'
}

check() {
    [[ "$TAG" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || fail "the tag must look like v1.2.3, got $TAG"
    [ "$VERSION" = "$(property VERSION_NAME)" ] ||
        fail "tag $TAG does not match VERSION_NAME $(property VERSION_NAME) in version.properties"
    [ -n "$(changelog)" ] || fail "CHANGELOG.md has no entry for version $VERSION"
    git fetch --quiet origin master
    git merge-base --is-ancestor HEAD FETCH_HEAD || fail "$TAG is not on master"

    local name latest missing=()
    for name in KEYSTORE_BASE64 KEYSTORE_PASSWORD KEY_PASSWORD GOOGLE_SERVICES_JSON_BASE64 GITHUB_RELEASE_TOKEN; do
        [ -n "${!name:-}" ] || missing+=("$name")
    done
    [ ${#missing[@]} -eq 0 ] ||
        fail "missing CI/CD variables: ${missing[*]}. See docs/RELEASE_GUIDE.md, and check that $TAG is a protected tag."

    # Phones only look at the latest release, so an older version must not take its place.
    latest=$(github GET "$GITHUB_API/releases/latest" | jq -er .tag_name) ||
        fail "GitHub did not answer as expected. Check that GITHUB_RELEASE_TOKEN is right and has not expired, and that the repository is still called $GITHUB_REPOSITORY."
    [ "$(printf '%s\n' "$latest" "$TAG" | sort -V | tail -1)" = "$TAG" ] ||
        fail "$latest is already out. Publishing $TAG now would hide it from phones."
    echo "Ready to release $VERSION (code $(property VERSION_CODE))."
}

build() {
    local secrets tools certificates badging resources
    secrets=$(mktemp -d)
    # shellcheck disable=SC2064 # The path is known now and gone later.
    trap "rm -rf '$secrets' app/google-services.json" EXIT

    base64 --decode <<<"$GOOGLE_SERVICES_JSON_BASE64" >app/google-services.json ||
        fail "GOOGLE_SERVICES_JSON_BASE64 is not valid base64"
    [ "$(jq -er .project_info.project_id app/google-services.json)" = "$FIREBASE_PROJECT_ID" ] ||
        fail "GOOGLE_SERVICES_JSON_BASE64 belongs to another Firebase project"
    [ "$(jq -er --arg id "$PACKAGE_ID" '[.client[].client_info
        | select(.android_client_info.package_name == $id).mobilesdk_app_id] | join(" ")' \
        app/google-services.json)" = "$FIREBASE_APP_ID" ] ||
        fail "GOOGLE_SERVICES_JSON_BASE64 belongs to another Firebase app"
    base64 --decode <<<"$KEYSTORE_BASE64" >"$secrets/release.keystore" || fail "KEYSTORE_BASE64 is not valid base64"

    KEYSTORE_FILE="$secrets/release.keystore" KEY_ALIAS="${KEY_ALIAS:-qwelcome}" \
        ./gradlew --no-daemon --max-workers=2 :app:assembleRelease

    mkdir -p release
    cp app/build/outputs/apk/release/app-release.apk "$APK"
    # Turns the shortened names in a crash report back into readable ones. It stays in GitLab.
    gzip -9 <app/build/outputs/mapping/release/mapping.txt >"release/mapping-$TAG.txt.gz"
    tools=$(find "$ANDROID_HOME/build-tools" -mindepth 1 -maxdepth 1 | sort -V | tail -1)
    certificates=$("$tools/apksigner" verify --print-certs "$APK")
    grep -Fq "Signer #1 certificate SHA-256 digest: $SIGNING_CERTIFICATE" <<<"$certificates" ||
        fail "the app is signed with the wrong key. Phones would refuse this update."
    badging=$("$tools/aapt2" dump badging "$APK")
    grep -Fq "package: name='$PACKAGE_ID' versionCode='$(property VERSION_CODE)' versionName='$VERSION'" <<<"$badging" ||
        fail "the app has another package ID or version than expected"
    resources=$("$tools/aapt2" dump resources "$APK")
    # The value is on the next line in build-tools 36, and on the same one in some other versions.
    grep -A1 -E 'string/google_app_id( |$)' <<<"$resources" | grep -F "\"$FIREBASE_APP_ID\"" >/dev/null ||
        fail "the app was built with another Firebase configuration"
    sha256sum "$APK"
}

# github <method> <url> [curl arguments]: prints the answer, or the reason why GitHub refused. The token
# stays out of the process list.
github() {
    local method=$1 url=$2 answer
    shift 2
    answer=$(curl --silent --show-error --fail-with-body --retry 3 --request "$method" \
        --config <(printf 'header = "Authorization: Bearer %s"\n' "$GITHUB_RELEASE_TOKEN") \
        --header "Accept: application/vnd.github+json" --header "X-GitHub-Api-Version: 2022-11-28" \
        "$@" "$url") || {
        echo "$answer" >&2
        return 1
    }
    echo "$answer"
}

publish() {
    local commit releases id draft upload_url asset digest attempt
    commit=$(git rev-parse HEAD)
    digest="sha256:$(sha256sum "$APK" | cut -d' ' -f1)"

    # GitLab copies the tag to GitHub by itself, but never moves one that is already there.
    for ((attempt = 1; ; attempt++)); do
        [ "$(github GET "$GITHUB_API/commits/refs/tags/$TAG" 2>/dev/null | jq -r .sha)" = "$commit" ] && break
        [ "$attempt" -lt "$MIRROR_ATTEMPTS" ] ||
            fail "$TAG is missing on GitHub or points at another commit. See Common Pitfalls in docs/RELEASE_GUIDE.md."
        sleep "$MIRROR_PAUSE_SECONDS"
    done

    # A draft is what an interrupted run leaves behind. A published version is never replaced, but it is
    # fine if it is this one: then only GitHub's last answer was lost.
    releases=$(github GET "$GITHUB_API/releases?per_page=100" |
        jq -r --arg tag "$TAG" --arg name "$(basename "$APK")" '.[] | select(.tag_name == $tag)
            | "\(.id) \(.draft) \(first(.assets[] | select(.name == $name).digest) // "none")"')
    while read -r id draft asset; do
        [ -n "$id" ] || continue
        if [ "$draft" != true ]; then
            [ "$asset" = "$digest" ] || fail "$TAG is already published on GitHub with another APK"
            echo "$TAG is already published with this APK."
            return
        fi
        github DELETE "$GITHUB_API/releases/$id" >/dev/null
    done <<<"$releases"

    # Phones only see the release once it is no longer a draft, so they never find one without the app.
    asset=$(release_notes | jq -Rs --arg tag "$TAG" \
        '{tag_name: $tag, name: "Hello by QKing \($tag)", body: ., draft: true}' |
        github POST "$GITHUB_API/releases" --data @-)
    id=$(jq -er .id <<<"$asset")
    upload_url=$(jq -er '.upload_url | sub("\\{.*"; "")' <<<"$asset")
    asset=$(github POST "$upload_url?name=$(basename "$APK")" \
        --header "Content-Type: application/vnd.android.package-archive" --data-binary "@$APK")
    [ "$(jq -r .digest <<<"$asset")" = "$digest" ] || fail "GitHub received another file than the one that was built"
    github PATCH "$GITHUB_API/releases/$id" --data '{"draft": false, "make_latest": "true"}' | jq -r .html_url
}

release_notes() {
    cat <<EOF
## Hello by QKing $TAG

$(changelog)

### Installation
1. Download \`$(basename "$APK")\`
2. Open the file. If Android asks, allow your browser or file app to install unknown apps, then go back
3. Tap **Install**
EOF
}

case "${1:-}" in
    check | build | publish) "$1" ;;
    *) fail "usage: scripts/release.sh <check|build|publish>" ;;
esac
