#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
# Solo resuelve las dependencias; no arranca Spring ni ejecuta pruebas.
./mvnw -q dependency:build-classpath -Dmdep.includeScope=runtime -Dmdep.outputFile=target/reset-classpath.txt
exec java -cp "$(cat target/reset-classpath.txt)" scripts/RestablecerClaves.java "$@"
