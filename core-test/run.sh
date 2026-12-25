#!/bin/sh
# Compila e prova il motore senza Android.
set -e
cd "$(dirname "$0")/.."
rm -rf build/core && mkdir -p build/core
javac --release 17 -d build/core app/src/main/java/app/monete/core/*.java core-test/CoreTest.java
java -Xmx2g -cp build/core CoreTest
