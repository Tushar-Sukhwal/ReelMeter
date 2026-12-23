#!/bin/sh
set -eu
cd "$(dirname "$0")"
mkdir -p build/tests
src=app/src/main/java/dev/reelmeter
javac -d build/tests "$src/Counter.java" "$src/Batch.java" "$src/LogCsv.java" tests/*.java
java -ea -cp build/tests dev.reelmeter.CounterTest
java -ea -cp build/tests dev.reelmeter.StorageTest
