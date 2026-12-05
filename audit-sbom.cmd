@echo off
setlocal EnableExtensions DisableDelayedExpansion
set "PROJECT_DIR=%~dp0"
cd /d "%PROJECT_DIR%"
if not exist "%PROJECT_DIR%target\sbom\sbom.json" (
  echo HIBA: Hianyzik a target\sbom\sbom.json. Futtasd el elobb a generate-sbom.cmd szkriptet.
  exit /b 1
)
call mvn -pl nav-xsd-parser-tool-sbom org.codehaus.mojo:exec-maven-plugin:3.5.1:java@quality "-Dexec.args=%PROJECT_DIR%target/sbom/sbom.json %PROJECT_DIR%target/sbom" %*
if errorlevel 1 exit /b 1
call mvn -Psecurity-audit org.owasp:dependency-check-maven:13.0.0:aggregate %*
exit /b %errorlevel%
