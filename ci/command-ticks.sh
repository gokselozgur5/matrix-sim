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

refused() {
    local reason=$1 mode status
    for mode in --audit --replay; do
        status=0
        matrix "$mode" "$work/invalid" > "$work/verdict" || status=$?
        if [[ $mode == --audit ]]; then [[ $status == 1 ]]; else [[ $status == 2 ]]; fi
        grep -F "$reason" "$work/verdict"
    done
}

# An unmarked legacy recording can still replay a sealed, immediate reload at genesis.
matrix --headless --seed 42 --ticks 100 --reload-at 0 --chronos "$work/zero" > "$work/live"
sed 's/,"commandAddressing":"effect-tick-v1"//' "$work/zero" > "$work/legacy"
grep '^DIGEST ' "$work/live" > "$work/through"
matrix --audit "$work/legacy" > "$work/audit"
matrix --replay "$work/legacy" --expect "$work/through" > "$work/fold"
grep -Fx 'REPLAY OK seed=42 ticks=100 links=1 commands_applied=1 births_folded=0 seals_verified=1' "$work/fold"
cp "$work/legacy" "$work/invalid"
echo '{"chronos":"command","tick":1,"cmd":"sink now"}' >> "$work/invalid"
refused 'legacy sink addressing'
sed 's/effect-tick-v1/unknown/' "$work/genesis" > "$work/invalid"
refused 'unknown commandAddressing'
for value in '{"commandAddressing":"effect-tick-v1"}' '"effect-tick-v1"false'; do
    sed "s/\"effect-tick-v1\"/$value/" "$work/genesis" > "$work/invalid"
    refused 'unknown commandAddressing'
done
sed 's/}$//' "$work/genesis" > "$work/invalid"
refused 'unknown commandAddressing'

for tick in 0 -9223372036854775808; do
    cp "$work/genesis" "$work/invalid"
    printf '{"chronos":"command","tick":%s,"cmd":"sink"}\n' "$tick" >> "$work/invalid"
    refused 'sink target precedes tick 1'
done
cp "$work/genesis" "$work/invalid"
echo '{"chronos":"flush","tick":1,"spawns":1,"removes":0,"replaces":0}' >> "$work/invalid"
echo '{"chronos":"command","tick":1,"cmd":"sink"}' >> "$work/invalid"
refused 'record boundaries run backward'
cp "$work/genesis" "$work/pending"
echo '{"chronos":"command","tick":9223372036854775807,"cmd":"sink"}' >> "$work/pending"
matrix --audit "$work/pending" > "$work/audit"
matrix --replay "$work/pending" --ticks 1 > "$work/fold"
grep -Fx 'CHAIN seed=42 ticks=1 links=0' "$work/fold"
