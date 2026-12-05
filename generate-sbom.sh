#!/usr/bin/env sh
set -eu
PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
cd "$PROJECT_DIR"
RELEASE_VALUE=development
if [ -f "$PROJECT_DIR/RELEASE" ]; then
  IFS= read -r RELEASE_VALUE < "$PROJECT_DIR/RELEASE" || [ -n "$RELEASE_VALUE" ]
fi
mvn org.cyclonedx:cyclonedx-maven-plugin:2.9.3:makeAggregateBom -Dcyclonedx.skipAttach=true "$@"
mvn -pl nav-xsd-parser-tool-sbom org.codehaus.mojo:exec-maven-plugin:3.5.1:java "-Dexec.args=$PROJECT_DIR/target/bom.json $PROJECT_DIR/target/sbom $RELEASE_VALUE" "$@"
