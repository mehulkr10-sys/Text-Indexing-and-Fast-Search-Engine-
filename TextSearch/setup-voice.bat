@echo off
cd /d "%~dp0"
python --version || exit /b 1
choice /M "Install Vosk and sounddevice into a local Python virtual environment"
if errorlevel 2 exit /b 0
python -m venv .voice-env || exit /b 1
".voice-env\Scripts\python.exe" -m pip install vosk sounddevice || exit /b 1
echo Download and extract an offline model from https://alphacephei.com/vosk/models
echo Set INDEXORA_VOSK_MODEL to the extracted directory before launching.
