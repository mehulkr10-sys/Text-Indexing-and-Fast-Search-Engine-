@echo off
setlocal
cd /d "%~dp0"
set "packageType=%~1"
if "%packageType%"=="" set "packageType=app-image"
if /i not "%packageType%"=="app-image" if /i not "%packageType%"=="msi" (
    echo Usage: package-windows.bat [app-image^|msi]
    exit /b 2
)
where jpackage >nul 2>nul || (echo Install a JDK with jpackage and add its bin folder to PATH. & exit /b 1)
if not exist target\textsearch-1.0.jar (
    call mvn package || exit /b 1
)
if not exist target\installer-input mkdir target\installer-input
copy /y target\textsearch-1.0.jar target\installer-input\textsearch-1.0.jar >nul || exit /b 1
jpackage --type "%packageType%" --name IndexoraAI --app-version 1.0.0 ^
    --input target\installer-input --main-jar textsearch-1.0.jar --dest target\windows ^
    --add-modules java.se,java.net.http,jdk.httpserver,jdk.crypto.ec,jdk.unsupported
exit /b %errorlevel%
