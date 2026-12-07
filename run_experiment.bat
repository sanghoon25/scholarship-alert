@echo off
chcp 65001 >nul
cd /d "%~dp0"

rem ---- find javac (PATH -> JAVA_HOME -> IntelliJ JDK folder) ----
set "JBIN="
where javac >nul 2>nul
if errorlevel 1 (
  if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\javac.exe" set "JBIN=%JAVA_HOME%\bin\"
  )
)
if not defined JBIN (
  where javac >nul 2>nul
  if errorlevel 1 (
    for /d %%D in ("%USERPROFILE%\.jdks\*") do (
      if exist "%%D\bin\javac.exe" set "JBIN=%%D\bin\"
    )
  )
)

if exist out rmdir /s /q out
mkdir out
"%JBIN%javac" -encoding UTF-8 -d out src\alor\*.java
if errorlevel 1 (
  echo.
  echo [ERROR] javac not found or compile failed. Install JDK 11 or later, or open this folder in IntelliJ.
  pause
  exit /b 1
)

if "%~1"=="" (
  "%JBIN%java" -Xmx2g -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out alor.ScholarshipExperiment experiment-data/dataset-B.json
) else (
  "%JBIN%java" -Xmx2g -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out alor.ScholarshipExperiment %*
)
echo.
echo Done. Result files: scholarship_exp1.xlsx, scholarship_exp2.xlsx
pause
