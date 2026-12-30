#!/bin/bash
# Starts the practice router next to the emulator, then runs the tests that need a phone.
set -e
password=$(openssl rand -hex 8)
fakerouter/build/install/fakerouter/bin/fakerouter 2222 "$password" < /dev/null > router.log 2>&1 &
trap "kill $!" EXIT # a program left behind would keep the job open
timeout 30 bash -c 'until (echo > /dev/tcp/127.0.0.1/2222) 2>/dev/null; do sleep 0.5; done'
./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.routerPassword=$password"
python3 .github/try-release.py "$password"
