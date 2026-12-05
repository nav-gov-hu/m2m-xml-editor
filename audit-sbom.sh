#!/usr/bin/env sh
set -eu
PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
cd "$PROJECT_DIR"
if [ ! -f target/sbom/sbom.json ]; then
  echo "HIBA: hianyzik a target/sbom/sbom.json. Futtasd el elobb a generate-sbom.sh szkriptet." >&2
  exit 1
fi
mvn -pl nav-xsd-parser-tool-sbom org.codehaus.mojo:exec-maven-plugin:3.5.1:java@quality "-Dexec.args=$PROJECT_DIR/target/sbom/sbom.json $PROJECT_DIR/target/sbom" "$@"
mvn -Psecurity-audit org.owasp:dependency-check-maven:13.0.0:aggregate "$@"
