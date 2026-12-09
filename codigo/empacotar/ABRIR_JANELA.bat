@echo off
chcp 65001 >nul
cd /d "%~dp0"
if not exist "_sistema\java\bin\java.exe" (
  echo Extraia o zip INTEIRO antes de abrir.
  pause
  exit /b 1
)
"_sistema\java\bin\java.exe" -XX:+UseSerialGC -Xms16m -Xmx768m -XX:MinHeapFreeRatio=15 -XX:MaxHeapFreeRatio=35 -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 --add-modules javafx.controls,javafx.fxml -cp "_sistema\diarios.jar;_sistema\lib\*" diarios.desktop.Abrir %*
pause
