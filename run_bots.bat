@echo off
setlocal
set BASE=%~dp0
set JAVA_HOME=C:\Program Files\Java\jdk-22
set PATH=%JAVA_HOME%\bin;%PATH%

if not exist "%BASE%out\simulation\SimulatedClientManager.class" (
    echo Compiling project first...
    call "%BASE%build.bat"
    if errorlevel 1 exit /b 1
)

echo.
echo =============================================
echo  Starting Simulated Bot Clients
echo =============================================
echo.
java -cp "%BASE%out" simulation.SimulatedClientManager -n 5 --fast
endlocal
