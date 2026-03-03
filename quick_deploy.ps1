# Tecbinai 快速部署脚本
# 运行方式: powershell -ExecutionPolicy Bypass -File quick_deploy.ps1

$SERVER = "119.28.129.215"
$PASSWORD = "sunbingood@123"

Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "  Tecbinai 快速部署" -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "服务器: $SERVER" -ForegroundColor Yellow
Write-Host "密码: $PASSWORD" -ForegroundColor Yellow
Write-Host ""

# Step 1: 配置 SSH 免密登录
Write-Host "[Step 1] 配置 SSH 免密登录..." -ForegroundColor Green
Write-Host "请在下方提示时输入密码: $PASSWORD" -ForegroundColor Magenta
Write-Host ""

$pubKey = Get-Content "$env:USERPROFILE\.ssh\id_rsa.pub"
$sshCommand = "mkdir -p ~/.ssh; echo '$pubKey' >> ~/.ssh/authorized_keys; chmod 600 ~/.ssh/authorized_keys; echo 'SSH key added successfully'"

ssh -o StrictHostKeyChecking=no root@$SERVER $sshCommand

if ($LASTEXITCODE -eq 0) {
    Write-Host "SSH 免密配置成功!" -ForegroundColor Green
} else {
    Write-Host "SSH 配置失败，请检查密码是否正确" -ForegroundColor Red
    exit 1
}
Write-Host ""

# Step 2: 上传后端 JAR
Write-Host "[Step 2] 上传后端 JAR..." -ForegroundColor Green
scp "d:\codeknowledge\tecbinaihome\backend\target\tecbinai-backend-1.0.0.jar" root@${SERVER}:/root/tecbinai/
if ($LASTEXITCODE -eq 0) {
    Write-Host "后端 JAR 上传成功!" -ForegroundColor Green
} else {
    Write-Host "上传失败" -ForegroundColor Red
    exit 1
}
Write-Host ""

# Step 3: 上传前端文件
Write-Host "[Step 3] 上传前端文件..." -ForegroundColor Green
scp -r d:\codeknowledge\tecbinaihome\frontend\dist\* root@${SERVER}:/root/tecbinai/frontend/
if ($LASTEXITCODE -eq 0) {
    Write-Host "前端文件上传成功!" -ForegroundColor Green
} else {
    Write-Host "上传失败" -ForegroundColor Red
    exit 1
}
Write-Host ""

# Step 4: 重启服务
Write-Host "[Step 4] 重启服务器服务..." -ForegroundColor Green
ssh root@$SERVER "cd /root/tecbinai; ./restart.sh"
Write-Host ""

Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "  部署完成!" -ForegroundColor Green
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "网站: https://www.tecbinai.com" -ForegroundColor White
Write-Host "API:  https://www.tecbinai.com/api/api/verify-key" -ForegroundColor White
