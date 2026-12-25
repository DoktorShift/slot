#!/bin/sh
# Runs Zapstore's own server on this computer, with empty data, for slot's tests. Needs Go and git. Stop it with Ctrl+C.
set -e
here=$(cd "$(dirname "$0")" && pwd)
work="$here/../../build/teststore"
relay=9229935f4f83d82830544195501cf8fe3de9867e
steroid=473195a5824e7c3e80a4edb8700c4c02282ff926
mkdir -p "$work"
[ -d "$work/relay" ] || git clone -q https://github.com/zapstore/relay "$work/relay"
[ -d "$work/steroid" ] || git clone -q https://github.com/zapstore/steroid "$work/steroid"
cd "$work/relay"
git checkout -q "$relay"
git -C "$work/steroid" checkout -q "$steroid"
# One of its libraries needs a newer Go than the relay asks for. Go fetches that version by itself.
go mod edit -go=1.27.3 -replace github.com/zapstore/steroid="$work/steroid"
mkdir -p cmd_slottest && cp "$here/main.go" cmd_slottest/main.go
go build -mod=mod -o "$work/server" ./cmd_slottest
rm -rf "$work/data" && mkdir -p "$work/data" && cd "$work"
export DATA_DIR="$work/data" RELAY_HOSTNAME=localhost RELAY_ADDRESS=127.0.0.1:3334 RELAY_URL=ws://localhost:3334 \
  BLOSSOM_HOSTNAME=localhost BLOSSOM_ADDRESS=localhost:3335 BLOSSOM_PRUNE_INTERVAL=0 LOG_LEVEL=info \
  RATE_INITIAL_TOKENS=100000 RATE_MAX_TOKENS=100000 RATE_TOKENS_PER_INTERVAL=100000 \
  ADMIN_PUBKEYS=1111111111111111111111111111111111111111111111111111111111111111 \
  SIGN_WITH=0000000000000000000000000000000000000000000000000000000000000003 # a public test key, worth nothing
echo "Test store on ws://127.0.0.1:3334 (files on 3335, admissions on 3337)"
exec ./server
