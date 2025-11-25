@echo off
REM 启动专业级绘图应用
REM Launch Professional Drawing Application

echo 正在启动绘图应用...
echo Launching Drawing Application...

call mvnw.cmd clean javafx:run@drawing

pause
