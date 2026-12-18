#!/bin/bash
# Sequentially captures raw screenshots for the given languages (each takes ~9 min: 5 backups need distinct minutes).
cd "$(dirname "$0")/../.."
for l in "$@"; do
  echo "== $l $(date +%T)"
  python store/tools/capture.py "$l" || echo "FAILED $l"
done
echo ALLDONE
