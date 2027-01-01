#!/bin/bash
# Usage: ./build.sh path/to/paper-26.3-xxx.jar     (needs JDK 25 or newer)
# Unpacks Paper to get the API and server classes, compiles, runs the rules tests, writes build/CashTycoon-<version>.jar
set -euo pipefail
[ $# -eq 1 ] || { echo "Usage: ./build.sh path/to/paper-26.3-xxx.jar"; exit 1; }
paper="$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"
cd "$(dirname "$0")"
version="$(sed -n 's/^version: *//p' resources/paper-plugin.yml)"
bin="${JAVA_HOME:+$JAVA_HOME/bin/}"
rm -rf build/classes build/test
mkdir -p build/paper build/classes build/test
[ -d build/paper/libraries ] || (cd build/paper && "${bin}java" -Dpaperclip.patchonly=true -jar "$paper")
cp="$(find "$PWD/build/paper/libraries" "$PWD/build/paper/versions" -name '*.jar' | tr '\n' ':')"
"${bin}javac" --release 25 -cp "$cp" -d build/classes src/cashtycoon/*.java
"${bin}javac" --release 25 -cp "$cp:build/classes" -d build/test test/*.java
"${bin}java" -cp "$cp:build/classes:build/test" cashtycoon.RulesTest
"${bin}java" -cp "$cp:build/classes:build/test" cashtycoon.WalkTest
"${bin}java" -cp "$cp:build/classes:build/test" cashtycoon.BaronsTest
"${bin}jar" --create --file "build/CashTycoon-$version.jar" -C build/classes . -C resources .
echo "Built build/CashTycoon-$version.jar"
