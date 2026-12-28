#!/usr/bin/env bash
# ==========================================================
# 剪爱 MySQL 备份脚本
# 文档对应：01-架构设计文档/07-物理架构视图.md §7.6
#
# 用法：  bash deploy/backup.sh
# 输出：  deploy/backups/jianai_YYYYMMDD_HHMMSS.sql.gz
# 保留：  最近 7 天
# ==========================================================
set -euo pipefail

cd "$(dirname "$0")"

# 载入 .env（若存在）
if [ -f .env ]; then
  set -a; source .env; set +a
fi

ROOT_PW="${MYSQL_ROOT_PASSWORD:-Jianai@2026}"
TS="$(date +%Y%m%d_%H%M%S)"
OUT_DIR="./backups"
OUT="${OUT_DIR}/jianai_${TS}.sql"

mkdir -p "$OUT_DIR"

echo "[backup] 开始导出 jianai 库 -> ${OUT}"
docker compose exec -T mysql \
  mysqldump -uroot -p"${ROOT_PW}" \
  --single-transaction \
  --routines \
  --triggers \
  --default-character-set=utf8mb4 \
  jianai > "$OUT"

gzip -f "$OUT"
echo "[backup] 完成 -> ${OUT}.gz  ($(du -h "${OUT}.gz" | cut -f1))"

# 保留最近 7 天
find "$OUT_DIR" -name "*.sql.gz" -mtime +7 -delete
echo "[backup] 已清理 7 天前的备份"
