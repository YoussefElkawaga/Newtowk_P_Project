@echo off
setlocal enabledelayedexpansion

set BASE=%~dp0
set SRC=%BASE%src
set OUT=%BASE%out
set JAVA_HOME=C:\Program Files\Java\jdk-22
set PATH=%JAVA_HOME%\bin;%PATH%

echo =============================================
echo  Building Chat Application
echo  Source: %SRC%
echo  Output: %OUT%
echo  JDK:    %JAVA_HOME%
echo =============================================
echo.

:: Clean output
if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%" 2>nul

:: Find all .java files
set JAVAFILES=
for /r "%SRC%" %%f in (*.java) do set JAVAFILES=!JAVAFILES! "%%f"

if "%JAVAFILES%"=="" (
    echo No Java files found!
    exit /b 1
)

echo Compiling %JAVAFILES% ...
echo.

javac -d "%OUT%" -sourcepath "%SRC%" %JAVAFILES%

if %ERRORLEVEL% equ 0 (
    echo.
    echo =============================================
    echo  BUILD SUCCESSFUL
    echo =============================================
    echo.
    echo To run:
    echo   Server GUI: java -cp "%OUT%" server.ServerGUI
    echo   Server CLI: java -cp "%OUT%" server.Server -p 747
    echo   Client:     java -cp "%OUT%" client.ClientGUI -p 747
    echo   Bots:       java -cp "%OUT%" simulation.SimulatedClientManager -n 5
    echo.
) else (
    echo.
    echo =============================================
    echo  BUILD FAILED - see errors above
    echo =============================================
    exit /b 1
)

endlocal
