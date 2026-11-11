#!/bin/bash
# Compile enderio main + datagen sources together (datagen can't compile alone while main is broken).
# Writes porting/dg_err.txt (all errors) and prints the datagen-only error count + per-file summary.
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"; cd "$ROOT"
./gradlew :enderio:compileJava -PeioDatagenInMain --console=plain -q > porting/dg_err.txt 2>&1
echo "datagen errors: $(grep -cE 'src[\/]datagen[\/].*: error' porting/dg_err.txt)"
echo "main errors:    $(grep -cE 'src[\/]main[\/].*: error' porting/dg_err.txt)"
grep -oE 'datagen[\/][^:]+\.java:[0-9]+: error' porting/dg_err.txt | sed -E 's/:[0-9]+: error//' | sort | uniq -c | sort -rn | head -"${1:-40}"
