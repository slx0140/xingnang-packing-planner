#!/usr/bin/env bash
# 一键构建：前端打包 -> 复制到后端静态资源 -> 打包后端 jar
# 用法：bash scripts/build.sh   （Git Bash / WSL / macOS / Linux）
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

echo "==> [1/3] 构建前端"
cd "$ROOT/frontend"
if [ ! -d node_modules ]; then
  npm install
fi
npm run build

echo "==> [2/3] 同步前端产物到 backend/src/main/resources/static"
STATIC="$ROOT/backend/src/main/resources/static"
rm -rf "$STATIC"
mkdir -p "$STATIC"
cp -r "$ROOT/frontend/dist/." "$STATIC/"

echo "==> [3/3] 打包后端"
cd "$ROOT/backend"
mvn -q -DskipTests package

echo "构建完成：$ROOT/backend/target/xingnang-backend-1.0.0.jar"
echo "启动：java -jar \"$ROOT/backend/target/xingnang-backend-1.0.0.jar\""
