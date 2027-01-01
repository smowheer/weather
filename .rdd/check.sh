#!/bin/sh
# Checks this project's RDD artifacts. Installed by rdd-metamodel.
# Usage: sh .rdd/check.sh [--status]
# The checker is built once per revision and then reused from the cache.
set -eu

revision=2b79939e1062c0ac9c06949c7d8a842dc994fc7cce706fbd08dce25ff7f44a74
source_url=${RDD_METAMODEL_URL:-https://github.com/smowheer/rdd-metamodel}

root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cache=${XDG_CACHE_HOME:-$HOME/.cache}/rdd-checker/$revision
checker=$cache/bin/rdd-checker

if [ ! -x "$checker" ]; then
    if ! command -v cargo >/dev/null 2>&1; then
        echo "RDD artifacts were NOT checked: building the checker needs Rust (https://rustup.rs)." >&2
        exit 3
    fi
    echo "Building the RDD checker (first run only)..." >&2
    source=$(mktemp -d)
    trap 'rm -rf "${source:?}"' EXIT
    # Git fetches the source because Cargo cannot read SHA-256 repositories.
    # Building outside the project keeps the project's Rust settings out.
    git clone --quiet "$source_url" "$source/rdd-metamodel"
    git -C "$source/rdd-metamodel" checkout --quiet --detach "$revision"
    (cd "$source/rdd-metamodel" && CARGO_TARGET_DIR="$source/target" \
        cargo install --quiet --locked --path . --root "$cache") >&2
    rm -rf "${source:?}"
    trap - EXIT
fi

exec "$checker" "$@" "$root"
