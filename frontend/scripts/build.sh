#!/usr/bin/env bash
set -euo pipefail
project_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$project_root"
rm -rf -- "$project_root/build/classes"
mkdir -p build/classes
find src -name '*.java' -print > build/sources.list
find ../src -name '*.java' -print | sort >> build/sources.list
find ../game -maxdepth 1 -type f -name '*.java' \
    ! -name '*Test.java' -print | sort >> build/sources.list
javac --release 21 -encoding UTF-8 -Xlint:all -d build/classes @build/sources.list
cp resources/knowledge-questions.txt build/classes/
cp -R ../game/resources/. build/classes/
