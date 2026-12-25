#!/bin/bash
set -eu
cd "$(dirname "$0")"
cargo test --locked
cargo build --locked
mkdir -p build/tests
javac -encoding UTF-8 -d build/tests src/Plan.java test/PlanTest.java
java -Xcheck:jni -Djava.library.path=target/debug -cp build/tests cn.local.weeklytimer.PlanTest
