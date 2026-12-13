@echo off
setlocal EnableDelayedExpansion

set "BASE_DIR=%~dp0"
set "PROPS_FILE=%BASE_DIR%.mvn\wrapper\maven-wrapper.properties"
set "DISTRIBUTION_URL="

for /f "usebackq tokens=1,* delims==" %%A in ("%PROPS_FILE%") do (
    if "%%A"=="distributionUrl" set "DISTRIBUTION_URL=%%B"
)

if "%DISTRIBUTION_URL%"=="" (
    echo Error: distributionUrl not found in %PROPS_FILE% 1>&2
    exit /b 1
)

for %%F in ("%DISTRIBUTION_URL%") do set "ZIP_NAME=%%~nxF"
set "MAVEN_DIR_NAME=%ZIP_NAME:-bin.zip=%"
set "WRAPPER_DISTS=%USERPROFILE%\.m2\wrapper\dists"
set "MAVEN_HOME=%WRAPPER_DISTS%\%MAVEN_DIR_NAME%"
set "TMP_ZIP=%WRAPPER_DISTS%\%ZIP_NAME%"

if not exist "%MAVEN_HOME%\bin\mvn.cmd" (
    if not exist "%WRAPPER_DISTS%" mkdir "%WRAPPER_DISTS%"
    echo Downloading %DISTRIBUTION_URL%...
    powershell -NoProfile -ExecutionPolicy Bypass -Command ^
        "$ErrorActionPreference = 'Stop'; [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12; Invoke-WebRequest -Uri '%DISTRIBUTION_URL%' -OutFile '%TMP_ZIP%'; Expand-Archive -Path '%TMP_ZIP%' -DestinationPath '%WRAPPER_DISTS%' -Force; Remove-Item '%TMP_ZIP%' -Force"
    if errorlevel 1 (
        echo Error: Failed to download or extract Maven. 1>&2
        exit /b 1
    )
)

call "%MAVEN_HOME%\bin\mvn.cmd" %*
exit /b %ERRORLEVEL%
