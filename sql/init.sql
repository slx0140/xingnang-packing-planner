-- =====================================================================
-- 行囊清单 —— 旅行行李规划与打包系统
-- MySQL 8.0 初始化脚本（建库、建表、索引、演示数据）
-- 执行方式：mysql -h127.0.0.1 -uroot -p < sql/init.sql
-- 演示账号：demo / 123456（普通用户），admin / 123456（管理员）
-- =====================================================================

CREATE DATABASE IF NOT EXISTS `xingnang`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
USE `xingnang`;
SET NAMES utf8mb4;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS `template_item`;
DROP TABLE IF EXISTS `template`;
DROP TABLE IF EXISTS `trip_item`;
DROP TABLE IF EXISTS `trip`;
DROP TABLE IF EXISTS `item`;
DROP TABLE IF EXISTS `category`;
DROP TABLE IF EXISTS `user_item`;
DROP TABLE IF EXISTS `user`;
SET FOREIGN_KEY_CHECKS = 1;

-- ---------------------------------------------------------------------
-- 1. 用户表
-- ---------------------------------------------------------------------
CREATE TABLE `user` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username`      VARCHAR(50)  NOT NULL COMMENT '登录名',
  `password_hash` VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码哈希',
  `real_name`     VARCHAR(50)  NOT NULL DEFAULT '' COMMENT '姓名',
  `email`         VARCHAR(100) NOT NULL DEFAULT '' COMMENT '邮箱',
  `phone`         VARCHAR(20)  NOT NULL DEFAULT '' COMMENT '手机号',
  `role`          VARCHAR(20)  NOT NULL DEFAULT 'USER' COMMENT 'USER 普通用户 / ADMIN 管理员',
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户';

-- ---------------------------------------------------------------------
-- 2. 物品分类表
-- ---------------------------------------------------------------------
CREATE TABLE `category` (
  `id`         BIGINT      NOT NULL AUTO_INCREMENT,
  `name`       VARCHAR(50) NOT NULL,
  `sort_order` INT         NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_category_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='物品分类';

-- ---------------------------------------------------------------------
-- 3. 公共物品库表
--    season_tags / activity_tags 采用逗号分隔；"通用" 表示适用于全部
-- ---------------------------------------------------------------------
CREATE TABLE `item` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT,
  `name`           VARCHAR(50)  NOT NULL,
  `category_id`    BIGINT       NOT NULL,
  `default_weight` DECIMAL(8,2) NOT NULL DEFAULT 0.10 COMMENT '单件重量(kg)',
  `essential`      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '1 必需品 / 0 普通物品',
  `season_tags`    VARCHAR(100) NOT NULL DEFAULT '通用' COMMENT '春,夏,秋,冬,通用',
  `activity_tags`  VARCHAR(200) NOT NULL DEFAULT '通用' COMMENT '城市观光,海边,游泳,登山,商务,探亲,其他,通用',
  `is_public`      TINYINT(1)   NOT NULL DEFAULT 1,
  `created_by`     BIGINT       NULL,
  `created_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_name` (`name`),
  KEY `idx_item_category` (`category_id`),
  KEY `idx_item_public` (`is_public`),
  CONSTRAINT `fk_item_category` FOREIGN KEY (`category_id`) REFERENCES `category` (`id`),
  CONSTRAINT `fk_item_creator` FOREIGN KEY (`created_by`) REFERENCES `user` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='公共物品库';

-- ---------------------------------------------------------------------
-- 4. 旅行表
-- ---------------------------------------------------------------------
CREATE TABLE `trip` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`       BIGINT       NOT NULL,
  `title`         VARCHAR(60)  NOT NULL,
  `destination`   VARCHAR(60)  NOT NULL,
  `start_date`    DATE         NULL COMMENT '出发日期；复制旅行时为 NULL，需用户重填',
  `end_date`      DATE         NULL COMMENT '返程日期；复制旅行时为 NULL，需用户重填',
  `transport`     VARCHAR(20)  NOT NULL COMMENT '飞机 / 高铁 / 自驾 / 其他',
  `activities`    VARCHAR(255) NOT NULL DEFAULT '' COMMENT '活动标签，逗号分隔',
  `budget_weight` DECIMAL(8,2) NOT NULL DEFAULT 8.00 COMMENT '行李重量预算(kg)',
  `status`        VARCHAR(20)  NOT NULL DEFAULT 'PLANNING' COMMENT 'PLANNING / PACKING / COMPLETED',
  `weather_text`  VARCHAR(100) NULL COMMENT '最近一次成功获取的天气摘要',
  `weather_temp`  VARCHAR(50)  NULL COMMENT '最近一次成功获取的温度区间',
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_trip_user_status` (`user_id`, `status`),
  CONSTRAINT `fk_trip_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='旅行';

-- ---------------------------------------------------------------------
-- 5. 旅行清单项表
--    weight 表示单件重量(kg)，清单总重 = SUM(weight * quantity)
--    source: RULE 规则生成 / MANUAL 手动添加 / TEMPLATE 模板复制 / USER_DEFAULT 我的必带物品
-- ---------------------------------------------------------------------
CREATE TABLE `trip_item` (
  `id`         BIGINT        NOT NULL AUTO_INCREMENT,
  `trip_id`    BIGINT        NOT NULL,
  `item_id`    BIGINT        NULL COMMENT '关联公共物品库；自定义物品为空',
  `name`       VARCHAR(60)   NOT NULL,
  `category`   VARCHAR(50)   NOT NULL COMMENT '分类名称快照',
  `quantity`   INT           NOT NULL DEFAULT 1,
  `weight`     DECIMAL(8,2)  NOT NULL DEFAULT 0.10 COMMENT '单件重量(kg)',
  `packed`     TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '1 已打包 / 0 未打包',
  `source`     VARCHAR(20)   NOT NULL DEFAULT 'MANUAL' COMMENT 'RULE / MANUAL / TEMPLATE',
  `used_flag`  TINYINT(1)    NOT NULL DEFAULT 1 COMMENT '复盘：1 已使用 / 0 未使用',
  `note`       VARCHAR(255)  NOT NULL DEFAULT '',
  `created_at` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_trip_item_trip` (`trip_id`),
  KEY `idx_trip_item_item` (`item_id`),
  CONSTRAINT `fk_trip_item_trip` FOREIGN KEY (`trip_id`) REFERENCES `trip` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_trip_item_item` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='旅行清单项';

-- ---------------------------------------------------------------------
-- 6. 清单模板表
-- ---------------------------------------------------------------------
CREATE TABLE `template` (
  `id`         BIGINT      NOT NULL AUTO_INCREMENT,
  `user_id`    BIGINT      NOT NULL,
  `name`       VARCHAR(60) NOT NULL,
  `is_public`  TINYINT(1)  NOT NULL DEFAULT 0,
  `created_at` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_template_user_name` (`user_id`, `name`),
  KEY `idx_template_public` (`is_public`),
  CONSTRAINT `fk_template_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='清单模板';

-- ---------------------------------------------------------------------
-- 7. 模板明细表
-- ---------------------------------------------------------------------
CREATE TABLE `template_item` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `template_id` BIGINT       NOT NULL,
  `item_id`     BIGINT       NULL,
  `name`        VARCHAR(60)  NOT NULL,
  `category`    VARCHAR(50)  NOT NULL,
  `quantity`    INT          NOT NULL DEFAULT 1,
  `weight`      DECIMAL(8,2) NOT NULL DEFAULT 0.10 COMMENT '单件重量(kg)',
  PRIMARY KEY (`id`),
  KEY `idx_template_item_template` (`template_id`),
  CONSTRAINT `fk_template_item_template` FOREIGN KEY (`template_id`) REFERENCES `template` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_template_item_item` FOREIGN KEY (`item_id`) REFERENCES `item` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='模板明细';

-- ---------------------------------------------------------------------
-- 8. 我的必带物品表
--    仅属于单个用户；默认重量按单件计，默认总重 = default_weight * default_quantity
--    enabled=1 启用 / 0 停用；always_include=1 表示生成新旅行清单时默认带入
--    生成预览时只读取 enabled=1 且 always_include=1 的记录；停用/删除不影响历史 trip_item 快照
-- ---------------------------------------------------------------------
CREATE TABLE `user_item` (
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

-- =====================================================================
-- 演示数据
-- =====================================================================

-- 密码明文均为 123456，下面为 BCrypt 哈希
INSERT INTO `user` (`id`, `username`, `password_hash`, `real_name`, `email`, `phone`, `role`, `created_at`) VALUES
(1, 'demo',  '$2a$10$x.EYv2Jo7u2LqlAc2ENae.1ydWbrMRMQrlAs5eVXPOhhUm6CVJ.he', '林晓', 'demo@xingnang.local',  '13800000001', 'USER',  DATE_SUB(NOW(), INTERVAL 60 DAY)),
(2, 'admin', '$2a$10$x.EYv2Jo7u2LqlAc2ENae.1ydWbrMRMQrlAs5eVXPOhhUm6CVJ.he', '周屿', 'admin@xingnang.local', '13800000002', 'ADMIN', DATE_SUB(NOW(), INTERVAL 60 DAY));

INSERT INTO `category` (`id`, `name`, `sort_order`) VALUES
(1, '证件票据', 1),
(2, '衣物', 2),
(3, '鞋帽配饰', 3),
(4, '洗漱个护', 4),
(5, '电子设备', 5),
(6, '药品健康', 6),
(7, '随身杂物', 7),
(8, '海滩游泳', 8),
(9, '户外登山', 9),
(10, '商务出行', 10);

INSERT INTO `item` (`name`, `category_id`, `default_weight`, `essential`, `season_tags`, `activity_tags`, `is_public`, `created_by`) VALUES
-- 证件票据
('身份证',              1, 0.01, 1, '通用',             '通用', 1, 2),
('钱包（现金与银行卡）', 1, 0.08, 1, '通用',             '通用', 1, 2),
('家门钥匙',            1, 0.05, 1, '通用',             '通用', 1, 2),
-- 衣物
('上衣',                2, 0.25, 0, '通用',             '通用', 1, 2),
('下装',                2, 0.35, 0, '通用',             '通用', 1, 2),
('内衣',                2, 0.08, 0, '通用',             '通用', 1, 2),
('袜子',                2, 0.05, 0, '通用',             '通用', 1, 2),
('睡衣',                2, 0.25, 0, '通用',             '通用', 1, 2),
('薄外套',              2, 0.35, 0, '通用',             '通用', 1, 2),
('保暖外套',            2, 0.90, 0, '冬',               '通用', 1, 2),
('保暖内衣',            2, 0.30, 0, '冬',               '通用', 1, 2),
-- 鞋帽配饰
('舒适步行鞋',          3, 0.70, 0, '通用',             '城市观光,探亲,其他', 1, 2),
('遮阳帽',              3, 0.10, 0, '春,夏,秋',         '海边,游泳,登山,城市观光', 1, 2),
('太阳镜',              3, 0.06, 0, '通用',             '海边,游泳,登山,城市观光', 1, 2),
('拖鞋',                3, 0.25, 0, '通用',             '海边,游泳', 1, 2),
-- 洗漱个护
('旅行洗漱套装',        4, 0.35, 0, '通用',             '通用', 1, 2),
('护肤品分装',          4, 0.15, 0, '通用',             '通用', 1, 2),
('毛巾',                4, 0.20, 0, '通用',             '通用', 1, 2),
('防晒霜',              4, 0.10, 0, '通用',             '海边,游泳,登山,城市观光', 1, 2),
-- 电子设备
('手机充电器',          5, 0.12, 1, '通用',             '通用', 1, 2),
('充电宝',              5, 0.25, 1, '通用',             '通用', 1, 2),
('数据线',              5, 0.05, 0, '通用',             '通用', 1, 2),
('耳机',                5, 0.08, 0, '通用',             '通用', 1, 2),
('相机',                5, 0.55, 0, '通用',             '城市观光,海边,登山', 1, 2),
('笔记本电脑',          5, 1.40, 0, '通用',             '商务', 1, 2),
('电脑充电器',          5, 0.35, 0, '通用',             '商务', 1, 2),
-- 药品健康
('常用药（个人）',      6, 0.15, 1, '通用',             '通用', 1, 2),
('创可贴',              6, 0.03, 0, '通用',             '通用', 1, 2),
-- 随身杂物
('纸巾湿巾',            7, 0.10, 0, '通用',             '通用', 1, 2),
('水杯',                7, 0.25, 0, '通用',             '城市观光,海边,游泳,登山,探亲,其他', 1, 2),
('晴雨伞',              7, 0.30, 0, '通用',             '城市观光,探亲,其他', 1, 2),
('眼罩与耳塞',          7, 0.05, 0, '通用',             '通用', 1, 2),
('给亲友的礼物',        7, 0.80, 0, '通用',             '探亲', 1, 2),
-- 海滩游泳
('泳衣',                8, 0.15, 0, '通用',             '海边,游泳', 1, 2),
('泳镜',                8, 0.08, 0, '通用',             '海边,游泳', 1, 2),
('速干沙滩巾',          8, 0.20, 0, '通用',             '海边,游泳', 1, 2),
('防水袋',              8, 0.08, 0, '通用',             '海边,游泳', 1, 2),
-- 户外登山
('登山鞋',              9, 0.90, 0, '通用',             '登山', 1, 2),
('冲锋衣',              9, 0.70, 0, '春,秋,冬',         '登山', 1, 2),
('登山杖',              9, 0.50, 0, '通用',             '登山', 1, 2),
('雨衣',                9, 0.20, 0, '通用',             '登山', 1, 2),
('头灯',                9, 0.10, 0, '通用',             '登山', 1, 2),
('能量零食',            9, 0.30, 0, '通用',             '登山', 1, 2),
('保温水壶',            9, 0.40, 0, '通用',             '登山', 1, 2),
('护膝',                9, 0.20, 0, '通用',             '登山', 1, 2),
('速干衣',              9, 0.20, 0, '夏',               '登山', 1, 2),
-- 商务出行
('正装 1 套',           10, 1.20, 0, '通用',            '商务', 1, 2),
('皮鞋',                10, 0.80, 0, '通用',            '商务', 1, 2),
('名片与文件',          10, 0.20, 0, '通用',            '商务', 1, 2);

SET @demo  := (SELECT id FROM `user` WHERE username = 'demo');
SET @admin := (SELECT id FROM `user` WHERE username = 'admin');

-- ---------------------------------------------------------------------
-- 演示旅行 1：三亚看海 5 日（打包中，用于展示核心清单工作台）
-- ---------------------------------------------------------------------
INSERT INTO `trip` (`user_id`, `title`, `destination`, `start_date`, `end_date`, `transport`, `activities`, `budget_weight`, `status`, `weather_text`, `weather_temp`, `created_at`) VALUES
(@demo, '三亚看海 5 日', '三亚', DATE_ADD(CURDATE(), INTERVAL 5 DAY), DATE_ADD(CURDATE(), INTERVAL 9 DAY),
 '飞机', '海边,游泳', 8.00, 'PACKING', NULL, NULL, DATE_SUB(NOW(), INTERVAL 2 DAY));
SET @trip_sanya := LAST_INSERT_ID();

INSERT INTO `trip_item` (`trip_id`, `item_id`, `name`, `category`, `quantity`, `weight`, `packed`, `source`, `used_flag`, `note`, `created_at`)
SELECT @trip_sanya, i.id, i.name, c.name, x.qty, i.default_weight, x.packed, 'RULE', 1, x.note, DATE_SUB(NOW(), INTERVAL 2 DAY)
FROM `item` i
JOIN `category` c ON c.id = i.category_id
JOIN (
  SELECT '身份证' AS name, 1 AS qty, 1 AS packed, '随身携带，不托运' AS note
  UNION ALL SELECT '钱包（现金与银行卡）', 1, 0, '留少量现金'
  UNION ALL SELECT '家门钥匙', 1, 1, ''
  UNION ALL SELECT '手机充电器', 1, 1, ''
  UNION ALL SELECT '充电宝', 1, 0, '随身携带，不托运'
  UNION ALL SELECT '常用药（个人）', 1, 0, '按医嘱自带'
  UNION ALL SELECT '上衣', 5, 1, ''
  UNION ALL SELECT '下装', 3, 1, ''
  UNION ALL SELECT '内衣', 5, 1, ''
  UNION ALL SELECT '袜子', 5, 0, ''
  UNION ALL SELECT '睡衣', 1, 0, ''
  UNION ALL SELECT '薄外套', 1, 0, '飞机与空调车备用'
  UNION ALL SELECT '旅行洗漱套装', 1, 1, '液体单瓶不超过 100ml'
  UNION ALL SELECT '护肤品分装', 1, 1, '分装瓶不超过 100ml'
  UNION ALL SELECT '毛巾', 1, 0, ''
  UNION ALL SELECT '数据线', 1, 1, ''
  UNION ALL SELECT '耳机', 1, 0, ''
  UNION ALL SELECT '纸巾湿巾', 1, 1, ''
  UNION ALL SELECT '泳衣', 1, 0, ''
  UNION ALL SELECT '泳镜', 1, 0, ''
  UNION ALL SELECT '防晒霜', 1, 0, '海边补涂'
  UNION ALL SELECT '拖鞋', 1, 0, ''
  UNION ALL SELECT '太阳镜', 1, 1, ''
  UNION ALL SELECT '水杯', 1, 0, ''
) x ON x.name = i.name;

-- ---------------------------------------------------------------------
-- 演示旅行 2：西安 4 日（规划中、空清单，用于演示“生成清单 → 预览确认”）
-- ---------------------------------------------------------------------
INSERT INTO `trip` (`user_id`, `title`, `destination`, `start_date`, `end_date`, `transport`, `activities`, `budget_weight`, `status`, `weather_text`, `weather_temp`, `created_at`) VALUES
(@demo, '西安 4 日城市漫游', '西安', DATE_ADD(CURDATE(), INTERVAL 12 DAY), DATE_ADD(CURDATE(), INTERVAL 15 DAY),
 '高铁', '城市观光', 7.00, 'PLANNING', NULL, NULL, DATE_SUB(NOW(), INTERVAL 1 DAY));
SET @trip_xian := LAST_INSERT_ID();

-- ---------------------------------------------------------------------
-- 演示旅行 3：成都 4 日（已完成，用于展示复盘降权：晴雨伞、相机未使用）
-- ---------------------------------------------------------------------
INSERT INTO `trip` (`user_id`, `title`, `destination`, `start_date`, `end_date`, `transport`, `activities`, `budget_weight`, `status`, `weather_text`, `weather_temp`, `created_at`) VALUES
(@demo, '成都 4 日慢慢逛', '成都', DATE_SUB(CURDATE(), INTERVAL 32 DAY), DATE_SUB(CURDATE(), INTERVAL 29 DAY),
 '高铁', '城市观光', 6.50, 'COMPLETED', NULL, NULL, DATE_SUB(NOW(), INTERVAL 45 DAY));
SET @trip_chengdu := LAST_INSERT_ID();

INSERT INTO `trip_item` (`trip_id`, `item_id`, `name`, `category`, `quantity`, `weight`, `packed`, `source`, `used_flag`, `note`, `created_at`)
SELECT @trip_chengdu, i.id, i.name, c.name, x.qty, i.default_weight, 1, 'RULE', x.usedf, x.note, DATE_SUB(NOW(), INTERVAL 45 DAY)
FROM `item` i
JOIN `category` c ON c.id = i.category_id
JOIN (
  SELECT '身份证' AS name, 1 AS qty, 1 AS usedf, '' AS note
  UNION ALL SELECT '钱包（现金与银行卡）', 1, 1, ''
  UNION ALL SELECT '家门钥匙', 1, 1, ''
  UNION ALL SELECT '手机充电器', 1, 1, ''
  UNION ALL SELECT '充电宝', 1, 1, ''
  UNION ALL SELECT '常用药（个人）', 1, 1, '按医嘱自带'
  UNION ALL SELECT '上衣', 4, 1, ''
  UNION ALL SELECT '下装', 2, 1, ''
  UNION ALL SELECT '内衣', 4, 1, ''
  UNION ALL SELECT '袜子', 4, 1, ''
  UNION ALL SELECT '睡衣', 1, 1, ''
  UNION ALL SELECT '薄外套', 1, 1, ''
  UNION ALL SELECT '旅行洗漱套装', 1, 1, ''
  UNION ALL SELECT '护肤品分装', 1, 1, ''
  UNION ALL SELECT '毛巾', 1, 1, ''
  UNION ALL SELECT '数据线', 1, 1, ''
  UNION ALL SELECT '耳机', 1, 1, ''
  UNION ALL SELECT '纸巾湿巾', 1, 1, ''
  UNION ALL SELECT '晴雨伞', 1, 0, '天气一直晴，没打开过'
  UNION ALL SELECT '舒适步行鞋', 1, 1, ''
  UNION ALL SELECT '水杯', 1, 1, ''
  UNION ALL SELECT '相机', 1, 0, '全程用手机拍，没拿出来'
) x ON x.name = i.name;

-- ---------------------------------------------------------------------
-- 演示模板 1：demo 的私人模板（由三亚清单复制）
-- ---------------------------------------------------------------------
INSERT INTO `template` (`user_id`, `name`, `is_public`, `created_at`) VALUES
(@demo, '海边 5 日清单', 0, DATE_SUB(NOW(), INTERVAL 1 DAY));
SET @tpl_sanya := LAST_INSERT_ID();

INSERT INTO `template_item` (`template_id`, `item_id`, `name`, `category`, `quantity`, `weight`)
SELECT @tpl_sanya, ti.item_id, ti.name, ti.category, ti.quantity, ti.weight
FROM `trip_item` ti WHERE ti.trip_id = @trip_sanya;

-- ---------------------------------------------------------------------
-- 演示模板 2：admin 的公共模板（由成都清单复制）
-- ---------------------------------------------------------------------
INSERT INTO `template` (`user_id`, `name`, `is_public`, `created_at`) VALUES
(@admin, '城市观光 4 日清单', 1, DATE_SUB(NOW(), INTERVAL 5 DAY));
SET @tpl_city := LAST_INSERT_ID();

INSERT INTO `template_item` (`template_id`, `item_id`, `name`, `category`, `quantity`, `weight`)
SELECT @tpl_city, ti.item_id, ti.name, ti.category, ti.quantity, ti.weight
FROM `trip_item` ti WHERE ti.trip_id = @trip_chengdu;

-- ---------------------------------------------------------------------
-- 演示数据：demo 的“我的必带物品”
--   身份证、充电宝：启用 + 默认带入（每次生成清单自动进入预览，并覆盖同名同分类的公共规则）
--   蒸汽眼罩：启用但关闭默认带入（只保存，不自动带入）
--   常用药（个人）：已停用（保留记录，不自动带入）
-- ---------------------------------------------------------------------
INSERT INTO `user_item` (`user_id`, `name`, `category`, `default_quantity`, `default_weight`, `always_include`, `enabled`, `note`, `sort_order`, `created_at`, `updated_at`) VALUES
(@demo, '身份证',       '证件票据', 1, 0.01, 1, 1, '出发前先放进随身包',            1, DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY)),
(@demo, '充电宝',       '电子设备', 1, 0.25, 1, 1, '20000mAh，随身携带不托运',      2, DATE_SUB(NOW(), INTERVAL 9 DAY),  DATE_SUB(NOW(), INTERVAL 9 DAY)),
(@demo, '蒸汽眼罩',     '随身杂物', 2, 0.02, 0, 1, '长途车上用',                    3, DATE_SUB(NOW(), INTERVAL 8 DAY),  DATE_SUB(NOW(), INTERVAL 8 DAY)),
(@demo, '常用药（个人）', '药品健康', 1, 0.15, 0, 0, '近期不带，先停用',             4, DATE_SUB(NOW(), INTERVAL 7 DAY),  DATE_SUB(NOW(), INTERVAL 7 DAY));

-- 校验输出
SELECT '用户' AS 表名, COUNT(*) AS 条数 FROM `user`
UNION ALL SELECT '分类', COUNT(*) FROM `category`
UNION ALL SELECT '物品', COUNT(*) FROM `item`
UNION ALL SELECT '旅行', COUNT(*) FROM `trip`
UNION ALL SELECT '清单项', COUNT(*) FROM `trip_item`
UNION ALL SELECT '模板', COUNT(*) FROM `template`
UNION ALL SELECT '模板明细', COUNT(*) FROM `template_item`
UNION ALL SELECT '必带物品', COUNT(*) FROM `user_item`;
