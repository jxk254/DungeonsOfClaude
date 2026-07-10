@echo off
REM Launch the roguelike. Uses JDK 21 explicitly.
setlocal
if not defined ROGUELIKE_JDK set "ROGUELIKE_JDK=C:\Tools\Java\jdk-21.0.2"

if not exist "target\ascii-roguelike.jar" (
    echo Building the game first...
    call :build || goto :error
)

"%ROGUELIKE_JDK%\bin\java.exe" -jar target\ascii-roguelike.jar
goto :eof

:build
set "JAVA_HOME=%ROGUELIKE_JDK%"
call mvn -q clean package
exit /b %ERRORLEVEL%

:error
echo Build failed.
exit /b 1
