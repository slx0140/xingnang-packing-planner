-- =====================================================================
-- 行囊清单 —— 阶段 6 增量迁移脚本（在阶段 4 结构基础上执行一次）
-- 内容：trip 增加可选目的地类型；trip_item 增加套装依赖父项字段并扩展 source 取值；
--       新建 item_dependency / omission_rule 两张表；补充 3 件套装配件与预置依赖、遗漏规则
-- 已有数据全部保留：新列均带默认值（destination_type=''、parent_name=''、parent_item_id=NULL）
-- 执行：mysql -h127.0.0.1 -P3306 -uroot -p123456 --default-character-set=utf8mb4 < sql/upgrade-v2-stage6.sql
-- =====================================================================

USE `xingnang`;
SET NAMES utf8mb4;

-- 1. trip：可选的目的地类型（用于遗漏规则匹配，不使用关键词硬编码）
ALTER TABLE `trip`
  ADD COLUMN `destination_type` VARCHAR(20) NOT NULL DEFAULT ''
    COMMENT '目的地类型（可选）：海滨/城市/山地/雪原，空为未标注' AFTER `activities`;

-- 2. trip_item：套装依赖父项 + 扩展 source 取值（列长度 20 足够容纳 DEPENDENCY / OMISSION）
ALTER TABLE `trip_item`
  MODIFY COLUMN `source` VARCHAR(20) NOT NULL DEFAULT 'MANUAL'
    COMMENT 'RULE / MANUAL / TEMPLATE / USER_DEFAULT / DEPENDENCY / OMISSION',
  ADD COLUMN `parent_item_id` BIGINT NULL COMMENT '套装依赖：父物品 item.id' AFTER `source`,
  ADD COLUMN `parent_name` VARCHAR(60) NOT NULL DEFAULT '' COMMENT '套装依赖：父物品名称快照' AFTER `parent_item_id`,
  ADD KEY `idx_trip_item_parent` (`parent_item_id`),
  ADD CONSTRAINT `fk_trip_item_parent` FOREIGN KEY (`parent_item_id`) REFERENCES `item` (`id`) ON DELETE SET NULL;

-- 3. 物品套装依赖表
CREATE TABLE IF NOT EXISTS `item_dependency` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT,
  `item_id`        BIGINT       NOT NULL COMMENT '父物品（主物品）',
  `depend_item_id` BIGINT       NOT NULL COMMENT '被带入的配件物品',
  `quantity`       INT          NOT NULL DEFAULT 1 COMMENT '配件默认数量',
  `condition_tag`  VARCHAR(50)  NOT NULL DEFAULT '' COMMENT '为空始终生效；否则匹配活动标签或交通方式',
  `enabled`        TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `created_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_dependency` (`item_id`, `depend_item_id`, `condition_tag`),
  KEY `idx_item_dependency_item` (`item_id`),
  CONSTRAINT `fk_item_dependency_parent` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_item_dependency_depend` FOREIGN KEY (`depend_item_id`) REFERENCES `item` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='物品套装依赖';

-- 4. 高风险遗漏规则表
CREATE TABLE IF NOT EXISTS `omission_rule` (
  `id`                 BIGINT       NOT NULL AUTO_INCREMENT,
  `name`               VARCHAR(60)  NOT NULL COMMENT '规则名称',
  `transport`          VARCHAR(20)  NOT NULL DEFAULT '' COMMENT '限定交通方式；空为不限',
  `min_days`           INT          NULL COMMENT '限定最少天数；NULL 为不限',
  `max_days`           INT          NULL COMMENT '限定最多天数；NULL 为不限',
  `activity_tag`       VARCHAR(50)  NOT NULL DEFAULT '' COMMENT '限定活动标签；空为不限',
  `destination_type`   VARCHAR(20)  NOT NULL DEFAULT '' COMMENT '限定目的地类型；空为不限',
  `required_item_name` VARCHAR(60)  NOT NULL COMMENT '建议携带的物品名称',
  `required_category`  VARCHAR(50)  NOT NULL COMMENT '建议携带的物品分类',
  `severity`           VARCHAR(10)  NOT NULL DEFAULT 'MEDIUM' COMMENT 'HIGH / MEDIUM',
  `message`            VARCHAR(255) NOT NULL COMMENT '风险说明',
  `enabled`            TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `created_at`         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_omission_rule_enabled` (`enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='高风险遗漏规则';

-- 5. 预置套装配件物品（已存在同名物品时忽略）
INSERT IGNORE INTO `item` (`name`, `category_id`, `default_weight`, `essential`, `season_tags`, `activity_tags`, `is_public`, `created_by`)
SELECT '相机电池', c.id, 0.08, 0, '通用', '摄影', 1, (SELECT id FROM `user` WHERE username = 'admin')
FROM `category` c WHERE c.name = '电子设备';
INSERT IGNORE INTO `item` (`name`, `category_id`, `default_weight`, `essential`, `season_tags`, `activity_tags`, `is_public`, `created_by`)
SELECT '相机充电器', c.id, 0.10, 0, '通用', '摄影', 1, (SELECT id FROM `user` WHERE username = 'admin')
FROM `category` c WHERE c.name = '电子设备';
INSERT IGNORE INTO `item` (`name`, `category_id`, `default_weight`, `essential`, `season_tags`, `activity_tags`, `is_public`, `created_by`)
SELECT '存储卡', c.id, 0.01, 0, '通用', '摄影', 1, (SELECT id FROM `user` WHERE username = 'admin')
FROM `category` c WHERE c.name = '电子设备';

-- 6. 预置套装依赖（依赖唯一键 (item_id, depend_item_id, condition_tag) 幂等）
INSERT IGNORE INTO `item_dependency` (`item_id`, `depend_item_id`, `quantity`, `condition_tag`, `enabled`)
SELECT a.id, b.id, x.qty, x.condition_tag, 1
FROM (
  SELECT '相机' AS parent_name, '相机电池' AS dep_name, 1 AS qty, '' AS condition_tag
  UNION ALL SELECT '相机', '相机充电器', 1, ''
  UNION ALL SELECT '相机', '存储卡', 1, ''
  UNION ALL SELECT '相机', '防水袋', 1, '海边'
  UNION ALL SELECT '相机充电器', '数据线', 1, ''
  UNION ALL SELECT '笔记本电脑', '电脑充电器', 1, ''
) x
JOIN `item` a ON a.name = x.parent_name
JOIN `item` b ON b.name = x.dep_name;

-- 7. 预置遗漏规则（按名称幂等）
INSERT INTO `omission_rule` (`name`, `transport`, `min_days`, `max_days`, `activity_tag`, `destination_type`,
                             `required_item_name`, `required_category`, `severity`, `message`, `enabled`)
SELECT x.name, x.transport, x.min_days, x.max_days, x.activity_tag, x.destination_type,
       x.required_item_name, x.required_category, x.severity, x.message, 1
FROM (
  SELECT '飞机出行充电宝' AS name, '飞机' AS transport, NULL AS min_days, NULL AS max_days, '' AS activity_tag, '' AS destination_type,
         '充电宝' AS required_item_name, '电子设备' AS required_category, 'HIGH' AS severity,
         '飞机出行建议携带充电宝，注意随身携带，额定能量不超过 100Wh（约 27000mAh）' AS message
  UNION ALL SELECT '游泳活动泳衣', '', NULL, NULL, '游泳', '',
         '泳衣', '海滩游泳', 'HIGH', '行程包含游泳活动，建议携带泳衣，方便下水后更换'
  UNION ALL SELECT '登山活动登山鞋', '', NULL, NULL, '登山', '',
         '登山鞋', '户外登山', 'MEDIUM', '安排了登山活动，建议携带防滑登山鞋，保护脚踝'
  UNION ALL SELECT '探亲行程礼物', '', NULL, NULL, '探亲', '',
         '给亲友的礼物', '随身杂物', 'MEDIUM', '探亲行程建议提前准备给亲友的礼物，避免临时购买'
  UNION ALL SELECT '长途基础急救', '', 4, NULL, '', '',
         '创可贴', '药品健康', 'MEDIUM', '行程 4 天及以上，建议携带创可贴等基础急救用品，小伤口可及时处理'
  UNION ALL SELECT '海滨目的地防水袋', '', NULL, NULL, '', '海滨',
         '防水袋', '海滩游泳', 'MEDIUM', '海滨目的地建议携带防水袋，保护手机与证件不进水'
) x
LEFT JOIN `omission_rule` o ON o.name = x.name
WHERE o.id IS NULL;

-- 8. 执行后自检
SELECT COLUMN_NAME AS `列`, IS_NULLABLE AS `允许为空`, COLUMN_DEFAULT AS `默认值`
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'xingnang' AND TABLE_NAME IN ('trip', 'trip_item')
  AND COLUMN_NAME IN ('destination_type', 'parent_item_id', 'parent_name')
ORDER BY TABLE_NAME, ORDINAL_POSITION;
SELECT '套装配件物品' AS 项, COUNT(*) AS 条数 FROM `item` WHERE `name` IN ('相机电池', '相机充电器', '存储卡')
UNION ALL SELECT '套装依赖', COUNT(*) FROM `item_dependency`
UNION ALL SELECT '遗漏规则', COUNT(*) FROM `omission_rule`;
