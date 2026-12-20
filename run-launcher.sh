#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
exec java -jar build/libs/flix-client-launcher-3.1.0.jar
