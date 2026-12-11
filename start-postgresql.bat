@echo off
setlocal
call "%~dp0start-project.bat" postgres
exit /b %errorlevel%
