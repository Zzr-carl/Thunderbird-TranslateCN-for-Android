#!/usr/bin/env bash
set -euo pipefail
BASELINE=ac6fee2ad83642008491e2db964b3e482baae805
ROOT=$(cd "$(dirname "$0")/.." && pwd)
SRC=${1:-"$ROOT/../thunderbird-android"}
if [ ! -d "$SRC/.git" ]; then
  echo "Clone upstream first"; exit 1
fi
cd "$SRC"
git fetch --depth 1 origin "$BASELINE" || true
git checkout "$BASELINE"
rsync -a "$ROOT/overlay/" ./
echo "Overlay applied on $BASELINE"
