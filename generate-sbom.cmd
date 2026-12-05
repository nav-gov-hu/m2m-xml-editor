@echo off
setlocal EnableExtensions DisableDelayedExpansion
set "PROJECT_DIR=%~dp0"
cd /d "%PROJECT_DIR%"
set "RELEASE_VALUE="
if exist "%PROJECT_DIR%RELEASE" set /p "RELEASE_VALUE="<"%PROJECT_DIR%RELEASE"
if not defined RELEASE_VALUE set "RELEASE_VALUE=development"
set "SBOM_VERSION=2.9.3"
call mvn org.cyclonedx:cyclonedx-maven-plugin:%SBOM_VERSION%:makeAggregateBom -Dcyclonedx.skipAttach=true %*
if errorlevel 1 exit /b 1
call mvn -pl nav-xsd-parser-tool-sbom org.codehaus.mojo:exec-maven-plugin:3.5.1:java "-Dexec.args=target/bom.json target/sbom %RELEASE_VALUE%" %*
exit /b %errorlevel%
