#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
javac -encoding UTF-8 -d "$OUT" app/src/main/java/ru/miklusha/tv/Playlist.java tests/PlaylistTest.java
java -ea -cp "$OUT" ru.miklusha.tv.PlaylistTest
