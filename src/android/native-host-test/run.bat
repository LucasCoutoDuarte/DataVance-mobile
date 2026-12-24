@echo off
rem Compiles the engine for the desktop and checks its results. Needs g++ (the project's MinGW or one in PATH).
setlocal
set ROOT=%~dp0..\..\..
set PATH=%ROOT%\build_tools\w64devkit\bin;%PATH%
set N=%~dp0..\native
set OUT=%~dp0build
if not exist "%OUT%" mkdir "%OUT%"
setlocal enabledelayedexpansion
set OBJ=
for %%f in ("%N%\core\*.cpp" "%N%\data\*.cpp" "%N%\app\*.cpp" "%~dp0engine_test.cpp") do set OBJ=!OBJ! "%%~f"
g++ -std=c++17 -O1 -Wall !OBJ! -o "%OUT%\engine_test.exe" || exit /b 1
"%OUT%\engine_test.exe" %*
