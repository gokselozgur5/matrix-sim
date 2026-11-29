#!/usr/bin/env bash
# Compare each command with the independent live log and fold its recorded chain.
set -eu
classes=${1:-out}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

matrix() { java -cp "$classes" matrix.Main "$@"; }

matrix --headless --seed 42 --ticks 4700 --sink-at 4600 --reload-at 4600 \
    --chronos "$work/record" > "$work/live"
grep -E '^\[004599\].*reload initiated' "$work/live" >/dev/null
grep -E '^\[004600\].*goes down' "$work/live" >/dev/null
grep -Fx '{"chronos":"command","tick":4600,"cmd":"sink"}' "$work/record"
grep -Fx '{"chronos":"command","tick":4599,"cmd":"reload"}' "$work/record"
grep '^DIGEST ' "$work/live" > "$work/chain"
matrix --audit "$work/record" > "$work/audit"
grep -E '^AUDIT seal tick=4599 epoch=[0-9]+ sha=[0-9a-f]{64} paired$' "$work/audit"
matrix --replay "$work/record" --expect "$work/chain" > "$work/fold"
grep -Fx 'REPLAY OK seed=42 ticks=4700 links=47 commands_applied=2 births_folded=1 seals_verified=1' "$work/fold"
