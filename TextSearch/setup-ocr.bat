@echo off
where tesseract >nul 2>nul || (echo Install Tesseract using https://tesseract-ocr.github.io/tessdoc/Installation.html and add it to PATH. & exit /b 1)
tesseract --version
tesseract --list-langs
