-- =====================================================================
-- 阶段 1 增量脚本：用户注册与个人中心
-- 适用：已执行过旧版 sql/init.sql 的数据库（保留现有用户、旅行与清单数据）
-- 执行：mysql -h127.0.0.1 -P3306 -uroot -p123456 --default-character-set=utf8mb4 < sql/upgrade-v2-stage1.sql
-- 全新的数据库请直接执行 sql/init.sql（已包含以下变更）
-- =====================================================================
USE `xingnang`;
SET NAMES utf8mb4;

ALTER TABLE `user`
  ADD COLUMN `email` VARCHAR(100) NOT NULL DEFAULT '' COMMENT '邮箱' AFTER `real_name`,
  ADD COLUMN `phone` VARCHAR(20)  NOT NULL DEFAULT '' COMMENT '手机号' AFTER `email`;

-- 为演示账号补上初始联系方式（不影响已有密码与角色）
UPDATE `user` SET `email` = 'demo@xingnang.local',  `phone` = '13800000001' WHERE `username` = 'demo'  AND `email` = '';
UPDATE `user` SET `email` = 'admin@xingnang.local', `phone` = '13800000002' WHERE `username` = 'admin' AND `email` = '';

-- 校验输出
SELECT '用户' AS 表名, COUNT(*) AS 条数 FROM `user`
UNION ALL SELECT '补齐邮箱的用户', COUNT(*) FROM `user` WHERE `email` <> '';
