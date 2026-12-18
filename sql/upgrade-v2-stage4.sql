-- =====================================================================
-- 行囊清单 · 扩展阶段 4 增量迁移脚本
-- 作用：trip.start_date / trip.end_date 允许 NULL，用于「复制旅行」后日期置空、
--       由用户在编辑页重新确认；不新增表、不新增列，已有数据与清单保持不变。
-- 用法：mysql -h127.0.0.1 -P3306 -uroot -p123456 --default-character-set=utf8mb4 < sql/upgrade-v2-stage4.sql
-- 说明：仅修改列的可空性，可重复执行；如需全新演示库请直接执行 sql/init.sql。
-- =====================================================================
USE `xingnang`;

ALTER TABLE `trip`
  MODIFY COLUMN `start_date` DATE NULL COMMENT '出发日期；复制旅行时为 NULL，需用户重填',
  MODIFY COLUMN `end_date`   DATE NULL COMMENT '返程日期；复制旅行时为 NULL，需用户重填';

-- 校验输出：两列均应显示 YES
SELECT COLUMN_NAME AS `列`, IS_NULLABLE AS `允许为空`
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'xingnang' AND TABLE_NAME = 'trip' AND COLUMN_NAME IN ('start_date', 'end_date')
ORDER BY ORDINAL_POSITION;
