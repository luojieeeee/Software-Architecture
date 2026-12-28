-- ==========================================================
-- 剪爱（Jian.Ai）· V6 技师确认权限
--
-- 端到端验证发现：confirm 端点要求 appointment:confirm，
-- 但 V3 中 BARBER 角色仅含 read/list/arrive/complete，
-- 导致技师无法确认（接受）分配给自己的预约，只能由管理员代确认，
-- 与「技师自管理排班」的预期不符。
--
-- 修正：为 BARBER 角色补充 appointment:confirm。
-- 数据级过滤（assertAppointmentScope）已限制技师只能操作
-- barber_id = 自身档案 ID 的预约，权限放大不会越权。
-- ==========================================================

INSERT INTO t_sys_role_perm (role_id, perm_code)
SELECT r.id, 'appointment:confirm'
FROM t_sys_role r
WHERE r.role_code = 'BARBER'
  AND NOT EXISTS (
    SELECT 1 FROM t_sys_role_perm rp
    WHERE rp.role_id = r.id AND rp.perm_code = 'appointment:confirm'
  );
