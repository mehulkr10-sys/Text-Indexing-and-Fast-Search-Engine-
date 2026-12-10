@echo off
cd /d "%~dp0"
echo Building TextSearch - Text Indexing and Fast Search Engine...
call mvn clean package
if errorlevel 1 (
    echo Build failed! Check Java 17/21 and Maven 3.9+ on PATH.
    pause
    exit /b 1
)
echo Build succeeded: target\textsearch-1.0.jar
pause
