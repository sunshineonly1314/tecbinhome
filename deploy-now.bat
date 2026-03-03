@echo off
echo ========================================
echo   Tecbinai 部署脚本
echo ========================================
echo.
echo 服务器: 119.28.129.215
echo 用户: root
echo 密码: sunbingood@123
echo.
echo ----------------------------------------
echo Step 1: 上传后端 JAR (35MB)
echo ----------------------------------------
echo.
scp -o StrictHostKeyChecking=no "d:\codeknowledge\tecbinaihome\backend\target\tecbinai-backend-1.0.0.jar" root@119.28.129.215:/root/tecbinai/
echo.
echo ----------------------------------------
echo Step 2: 上传前端文件
echo ----------------------------------------
echo.
scp -r -o StrictHostKeyChecking=no "d:\codeknowledge\tecbinaihome\frontend\dist\*" root@119.28.129.215:/root/tecbinai/frontend/
echo.
echo ----------------------------------------
echo Step 3: 重启服务
echo ----------------------------------------
echo.
echo 正在 SSH 登录服务器重启服务...
ssh -o StrictHostKeyChecking=no root@119.28.129.215 "cd /root/tecbinai && ./restart.sh"
echo.
echo ========================================
echo   部署完成！
echo ========================================
echo.
echo 访问: https://www.tecbinai.com
echo.
pause
