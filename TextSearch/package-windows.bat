@echo off
setlocal
cd /d "%~dp0"
set "packageType=%~1"
set "installerOptions="
if "%packageType%"=="" set "packageType=app-image"
if /i not "%packageType%"=="app-image" if /i not "%packageType%"=="msi" (
    echo Usage: package-windows.bat [app-image^|msi]
    exit /b 2
)

tasklist /FI "IMAGENAME eq Indexora.exe" 2>nul | find /I "Indexora.exe" >nul
if %errorlevel%==0 (
    echo Indexora.exe is currently running. Please close Indexora before packaging.
    exit /b 1
)
tasklist /FI "IMAGENAME eq IndexoraAI.exe" 2>nul | find /I "IndexoraAI.exe" >nul
if %errorlevel%==0 (
    echo IndexoraAI.exe is currently running. Please close it before packaging.
    exit /b 1
)

where jpackage >nul 2>nul || (echo Install a JDK with jpackage and add its bin folder to PATH. & exit /b 1)
if /i "%packageType%"=="msi" (
    where candle >nul 2>nul || (echo WiX 3 candle.exe is required for MSI packaging with JDK 21. & exit /b 1)
    where light >nul 2>nul || (echo WiX 3 light.exe is required for MSI packaging with JDK 21. & exit /b 1)
    set "installerOptions=--win-per-user-install --win-menu --win-upgrade-uuid 74ad4861-43ba-46d0-a90d-69cdadb4e2f2 --java-options -Dindexora.installed=true"
)
if not exist target\textsearch-1.0.jar (
    call mvn package || exit /b 1
)
if not exist target\installer-input mkdir target\installer-input
copy /y target\textsearch-1.0.jar target\installer-input\textsearch-1.0.jar >nul || exit /b 1
if not exist dist\windows mkdir dist\windows
jpackage --type "%packageType%" --name Indexora --app-version 1.0.0 ^
    --input target\installer-input --main-jar textsearch-1.0.jar --dest dist\windows ^
    --add-modules java.se,java.net.http,jdk.httpserver,jdk.crypto.ec,jdk.unsupported %installerOptions%
exit /b %errorlevel%
