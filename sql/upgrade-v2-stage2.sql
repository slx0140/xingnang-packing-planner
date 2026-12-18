-- =====================================================================
-- 阶段 2 增量脚本：我的必带物品
-- 适用：已执行过阶段 1（sql/init.sql 或 sql/upgrade-v2-stage1.sql）的数据库
--       只新建 user_item 表，不改动现有用户、旅行与清单数据
-- 执行：mysql -h127.0.0.1 -P3306 -uroot -p123456 --default-character-set=utf8mb4 < sql/upgrade-v2-stage2.sql
-- 全新的数据库请直接执行 sql/init.sql（已包含本表与演示数据）
-- =====================================================================
USE `xingnang`;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `user_item` (
  `id`               BIGINT        NOT NULL AUTO_INCREMENT,
  `user_id`          BIGINT        NOT NULL,
  `name`             VARCHAR(60)   NOT NULL,
  `category`         VARCHAR(50)   NOT NULL COMMENT '分类名称',
  `default_quantity` INT           NOT NULL DEFAULT 1 COMMENT '默认数量',
  `default_weight`   DECIMAL(8,2)  NOT NULL DEFAULT 0.10 COMMENT '单件重量(kg)',
  `always_include`   TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '1 每次生成清单默认带入 / 0 不自动带入',
  `enabled`          TINYINT(1)    NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `note`             VARCHAR(255)  NOT NULL DEFAULT '',
  `sort_order`       INT           NOT NULL DEFAULT 0,
  `created_at`       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_item_user_name_category` (`user_id`, `name`, `category`),
  KEY `idx_user_item_user` (`user_id`),
  KEY `idx_user_item_user_enabled` (`user_id`, `enabled`),
  CONSTRAINT `fk_user_item_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='我的必带物品';

-- 校验输出
SELECT '必带物品表存在' AS 检查项, COUNT(*) AS 结果
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'user_item'
UNION ALL
SELECT '现有必带物品条数', COUNT(*) FROM `user_item`;
