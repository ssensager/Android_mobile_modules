@echo off
cd /d "%~dp0"
python -u remote\serve.py
if errorlevel 1 pause
