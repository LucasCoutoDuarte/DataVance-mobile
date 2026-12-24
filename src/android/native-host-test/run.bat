@echo off
rem Compiles the statistical core + Android facade for the desktop and runs the facade checks.
setlocal
set ROOT=%~dp0..\..\..
set PATH=%ROOT%\build_tools\w64devkit\bin;%PATH%
set CPP=%~dp0..\app\src\main\cpp
if not exist "%ROOT%\bin" mkdir "%ROOT%\bin"
g++ -std=c++17 -O2 -Wall -I"%ROOT%\src\core" -I"%ROOT%\src\data" -I"%CPP%" ^
  "%~dp0facade_test.cpp" "%CPP%\dv_facade.cpp" ^
  "%ROOT%\src\core\anova.cpp" "%ROOT%\src\core\mean_tests.cpp" "%ROOT%\src\core\descriptive.cpp" ^
  "%ROOT%\src\core\distributions.cpp" "%ROOT%\src\core\normality.cpp" "%ROOT%\src\core\nonparametric.cpp" ^
  "%ROOT%\src\core\regression.cpp" "%ROOT%\src\core\multivariate.cpp" ^
  -o "%ROOT%\bin\android_facade_test.exe" || exit /b 1
"%ROOT%\bin\android_facade_test.exe"
