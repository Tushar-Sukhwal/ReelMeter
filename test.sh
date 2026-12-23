#!/bin/sh
set -eu
cd "$(dirname "$0")"
mkdir -p build/tests
javac -d build/tests app/src/main/java/dev/reelmeter/Counter.java tests/CounterTest.java
java -ea -cp build/tests dev.reelmeter.CounterTest
