@echo off
rem KindInject - CLIENT INJECTOR launcher (Windows)
rem Needs a full JDK 21+ (the attach API lives in the jdk.attach module, which a JRE does not have).
setlocal
set "HERE=%~dp0"
set "AGENT=%HERE%..\agent\MinecraftClientAgent.jar"
if not exist "%AGENT%" set "AGENT=%HERE%MinecraftClientAgent.jar"

set "JAVA_EXE="
if defined KINDINJECT_JAVA set "JAVA_EXE=%KINDINJECT_JAVA%"
if not defined JAVA_EXE if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
if not defined JAVA_EXE for %%J in (java.exe) do set "JAVA_EXE=%%~$PATH:J"
if not defined JAVA_EXE (
  echo [ERROR] No Java found. Install JDK 21+ and set JAVA_HOME, or set KINDINJECT_JAVA to its java.exe.
  pause
  exit /b 1
)
"%JAVA_EXE%" -jar "%HERE%MinecraftInjector.jar" --agent "%AGENT%" %*
if errorlevel 1 pause
endlocal
