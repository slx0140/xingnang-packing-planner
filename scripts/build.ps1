# 一键构建：前端打包 -> 复制到后端静态资源 -> 打包后端 jar
# 用法：在项目根目录执行  .\scripts\build.ps1
# 若提示禁止运行脚本，可改用：powershell -ExecutionPolicy Bypass -File .\scripts\build.ps1
$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot

Write-Host '==> [1/3] 构建前端'
Set-Location (Join-Path $root 'frontend')
if (-not (Test-Path 'node_modules')) {
    npm install
}
npm run build

Write-Host '==> [2/3] 同步前端产物到 backend\src\main\resources\static'
$static = Join-Path $root 'backend\src\main\resources\static'
if (Test-Path $static) {
    Remove-Item $static -Recurse -Force
}
New-Item -ItemType Directory -Path $static | Out-Null
Copy-Item (Join-Path $root 'frontend\dist\*') $static -Recurse -Force

Write-Host '==> [3/3] 打包后端'
Set-Location (Join-Path $root 'backend')
mvn -q '-DskipTests' package

Write-Host "构建完成：$root\backend\target\xingnang-backend-1.0.0.jar"
Write-Host "启动：java -jar `"$root\backend\target\xingnang-backend-1.0.0.jar`""
