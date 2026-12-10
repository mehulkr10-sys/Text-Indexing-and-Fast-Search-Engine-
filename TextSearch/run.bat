@echo off
cd /d "%~dp0"
if not exist "target\textsearch-1.0.jar" (
    echo Executable JAR not found. Running build first...
    call mvn clean package
    if errorlevel 1 (
        pause
        exit /b 1
    )
)
echo Launching TextSearch...
java -jar "target\textsearch-1.0.jar"
if errorlevel 1 (
    pause
)
