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

# File order preserves receipt order, including the pre-purge seal.
awk '/"cmd":"sink"/ {sink=NR} /"cmd":"reload"/ {reload=NR}
     /"chronos":"snapshot"/ {seal=NR} /"kind":"reload"/ {boundary=NR}
     END {exit !(sink && sink < reload && reload < seal && seal < boundary)}' "$work/record"

# A sink at the final simulated tick executes. The next tick's order stays pending.
awk '{print} /^DIGEST tick=4600 / {exit}' "$work/chain" > "$work/through"
matrix --replay "$work/record" --expect "$work/through" > "$work/fold"
grep -Fx 'REPLAY OK seed=42 ticks=4600 links=46 commands_applied=2 births_folded=1 seals_verified=1' "$work/fold"
head -n 1 "$work/record" > "$work/genesis"
cp "$work/genesis" "$work/pending"
echo '{"chronos":"command","tick":101,"cmd":"sink"}' >> "$work/pending"
head -n 1 "$work/chain" > "$work/through"
matrix --replay "$work/pending" --expect "$work/through" > "$work/fold"
grep -Fx 'REPLAY OK seed=42 ticks=100 links=1 commands_applied=0 births_folded=0 commands_after_horizon=1' "$work/fold"

# The order is the final line. It witnesses the boundary before the birth at 1299.
matrix --headless --seed 42 --ticks 1500 --sink-at 1299 --chronos "$work/birth" > "$work/live"
grep '^BIRTH tick=1299 ' "$work/live"
awk '{print} /"cmd":"sink"/ {exit}' "$work/birth" > "$work/prefix"
grep '^DIGEST ' "$work/live" > "$work/through"
matrix --replay "$work/prefix" --expect "$work/through" > "$work/fold"
grep -Fx 'REPLAY OK seed=42 ticks=1500 links=15 commands_applied=1 births_folded=0' "$work/fold"
