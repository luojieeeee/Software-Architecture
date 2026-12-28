-- ==========================================================
-- 剪爱（Jian.Ai）· V4 修正演示账号密码哈希
--
-- 端到端验证发现 V3 中 barber01 / customer01 的 BCrypt 哈希与约定密码
-- 不匹配。V3 已在开发库执行，不能修改历史迁移（会改变 checksum），
-- 因此用独立迁移修正；全新环境按 V1 -> V4 执行也得到相同结果。
--
-- 演示密码：barber01 / barber123，customer01 / customer123。
-- 哈希使用 BCrypt(强度 10)，写入前已通过 matches() 自校验。
-- ==========================================================

UPDATE t_sys_user
SET password_hash = '$2a$10$.d.sGtUgeMPy2ysUmyeUK.U.Rjnurp410AwIZ3pdTgytQpEYgz2TS'
WHERE username = 'barber01';

UPDATE t_sys_user
SET password_hash = '$2a$10$MufeIimYUt7O84T/8JlcleLxKKYAwEPYfam2NE4UGebIzBMfjCPrC'
WHERE username = 'customer01';
