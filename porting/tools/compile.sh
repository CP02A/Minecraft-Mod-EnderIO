#!/bin/bash
# Compile enderio, save errors to porting/eio_err.txt and print a per-package summary.
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"; cd "$ROOT"
./gradlew :enderio:compileJava --console=plain -q > porting/eio_err.txt 2>&1
python porting/tools/errstats.py porting/eio_err.txt "${1:-40}"
