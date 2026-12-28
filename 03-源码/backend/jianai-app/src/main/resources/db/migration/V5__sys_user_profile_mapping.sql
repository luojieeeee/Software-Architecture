-- ==========================================================
-- 剪爱（Jian.Ai）· V5 系统用户-档案显式映射
--
-- 端到端验证发现：登录账号（t_sys_user.id）与业务档案
-- （t_br_barber.id / 预约 member_id）不能直接等同。例如
-- barber01 的 user.id = 3，但望京店可预约技师的档案 id 是 4/5，
-- 若以「user.id 即 barber.id」做隐式约定，会出现
-- 「恰好同 ID 才安全」的脆弱耦合。
--
-- 因此新增 barber_id / member_id 两列，在登录时显式读出并签入
-- JWT（payload 的 barberId / memberId claim），由应用层据此做
-- 数据级过滤（RBAC 第 ③ 层），彻底消除隐式 ID 约定。
--
-- 系统中暂未实现会员主表（member 模块仅占位），member_id 取
-- 顾客账号自身的 user.id 作为逻辑映射，保证「我的预约」与
-- 「创建预约」使用同一标识，闭环自洽。
-- ==========================================================

-- ---------- 加列 ----------
ALTER TABLE t_sys_user
    ADD COLUMN barber_id BIGINT NULL COMMENT '关联技师档案 ID；仅技师账号有值',
    ADD COLUMN member_id BIGINT NULL COMMENT '关联会员标识；仅顾客账号有值（无会员主表时取自身 user.id）',
    ADD KEY idx_sys_user_barber (barber_id);

-- ---------- 种子：演示账号绑定档案 ----------
-- barber01 归属望京店，绑定该店资深技师「阿雯」(barber_id = 4)
UPDATE t_sys_user SET barber_id = 4 WHERE username = 'barber01';

-- customer01 无会员主表，member_id 取自身 user.id（=4）
UPDATE t_sys_user SET member_id = 4 WHERE username = 'customer01';
