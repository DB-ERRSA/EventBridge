@echo off
setlocal
cd /d "%~dp0"
call gradlew.bat clean :api:jar :velocity:jar :paper:jar :hungergames-paper:jar :spleef-paper:jar
if errorlevel 1 (
  echo.
  echo Build failed. Check Java 21, network access, and Gradle output.
  exit /b 1
)
if not exist dist mkdir dist
copy /Y api\build\libs\eventbridge-api-*.jar dist\ >nul
copy /Y velocity\build\libs\eventbridge-velocity-*.jar dist\ >nul
copy /Y paper\build\libs\eventbridge-paper-*.jar dist\ >nul
copy /Y hungergames-paper\build\libs\hungergames-paper-*.jar dist\ >nul
copy /Y spleef-paper\build\libs\spleef-paper-*.jar dist\ >nul

echo.
echo Done. See dist\ for your JAR files.
echo Put EventBridge Velocity on the proxy and EventBridge Paper on each Paper backend.
echo The other two minigame Paper plugins only go on the corresponding event backend.
