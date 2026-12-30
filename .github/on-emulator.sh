#!/bin/bash
# Starts the practice router next to the emulator, then runs the tests that need a phone.
set -e
password=$(openssl rand -hex 8)
sleep infinity | fakerouter/build/install/fakerouter/bin/fakerouter 2222 "$password" &
timeout 30 bash -c 'until (echo > /dev/tcp/127.0.0.1/2222) 2>/dev/null; do sleep 0.5; done'
./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.routerPassword=$password"
