@echo off
where ollama >nul 2>nul || (echo Install Ollama from https://ollama.com/download and run this script again. & exit /b 1)
ollama list
choice /M "Download qwen2.5:1.5b and nomic-embed-text"
if errorlevel 2 exit /b 0
ollama pull qwen2.5:1.5b || exit /b 1
ollama pull nomic-embed-text
