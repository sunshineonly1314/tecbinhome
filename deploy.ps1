# Tecbinai 部署脚本
# 服务器: 119.28.129.215
# 用户: root

$SERVER = "119.28.129.215"
$USER = "root"
$BACKEND_JAR = "d:\codeknowledge\tecbinaihome\backend\target\tecbinai-backend-1.0.0.jar"
$FRONTEND_DIST = "d:\codeknowledge\tecbinaihome\frontend\dist"

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  Tecbinai 部署脚本" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# Step 1: 检查文件
Write-Host "[1/4] 检查部署文件..." -ForegroundColor Yellow
if (!(Test-Path $BACKEND_JAR)) {
    Write-Host "错误: 后端 JAR 文件不存在: $BACKEND_JAR" -ForegroundColor Red
    exit 1
}
if (!(Test-Path $FRONTEND_DIST)) {
    Write-Host "错误: 前端 dist 目录不存在: $FRONTEND_DIST" -ForegroundColor Red
    exit 1
}
Write-Host "  后端 JAR: $BACKEND_JAR" -ForegroundColor Green
Write-Host "  前端 dist: $FRONTEND_DIST" -ForegroundColor Green
Write-Host ""

# Step 2: 上传后端 JAR
Write-Host "[2/4] 上传后端 JAR 文件..." -ForegroundColor Yellow
Write-Host "  目标: ${USER}@${SERVER}:/root/tecbinai/" -ForegroundColor Gray
Write-Host "  (请输入密码: sunbingood@123)" -ForegroundColor Magenta
scp -o StrictHostKeyChecking=no $BACKEND_JAR "${USER}@${SERVER}:/root/tecbinai/"
if ($LASTEXITCODE -ne 0) {
    Write-Host "错误: 上传后端 JAR 失败" -ForegroundColor Red
    exit 1
}
Write-Host "  后端 JAR 上传成功!" -ForegroundColor Green
Write-Host ""

# Step 3: 上传前端文件
Write-Host "[3/4] 上传前端文件..." -ForegroundColor Yellow
Write-Host "  目标: ${USER}@${SERVER}:/root/tecbinai/frontend/" -ForegroundColor Gray
Write-Host "  (请输入密码: sunbingood@123)" -ForegroundColor Magenta
scp -r -o StrictHostKeyChecking=no "${FRONTEND_DIST}\*" "${USER}@${SERVER}:/root/tecbinai/frontend/"
if ($LASTEXITCODE -ne 0) {
    Write-Host "错误: 上传前端文件失败" -ForegroundColor Red
    exit 1
}
Write-Host "  前端文件上传成功!" -ForegroundColor Green
Write-Host ""

# Step 4: 重启服务
Write-Host "[4/4] 重启服务器上的服务..." -ForegroundColor Yellow
Write-Host "  (请输入密码: sunbingood@123)" -ForegroundColor Magenta
ssh -o StrictHostKeyChecking=no "${USER}@${SERVER}" "cd /root/tecbinai && ./restart.sh"
Write-Host ""

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  部署完成!" -ForegroundColor Green
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "网站地址: https://www.tecbinai.com" -ForegroundColor White
