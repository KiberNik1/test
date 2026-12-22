#!/bin/sh
# Tests the loader-independent game rules. Needs only a JDK (17+).
set -e
cd "$(dirname "$0")/.."
out=$(mktemp -d)
javac -d "$out" src/main/java/dev/ninefold/core/*.java src/test/java/CoreTest.java
java -cp "$out" CoreTest
