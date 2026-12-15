@echo off
REM SmartRecruitAssistant Windows launcher
REM Double-click this file, or run from Command Prompt:
REM   scripts\start-local.bat

cd /d "%~dp0.."
powershell -ExecutionPolicy Bypass -File "%~dp0start-local.ps1"
pause
