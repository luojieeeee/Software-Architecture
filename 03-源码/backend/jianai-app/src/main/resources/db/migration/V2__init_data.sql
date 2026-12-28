-- ==========================================================
-- 剪爱（Jian.Ai）· V2 种子数据
--
-- 用途：让系统首次启动即可演示，无需手工录数据。
-- 与 04-演示/01-原型设计/ 中的演示数据保持一致，
-- 保证「原型上看到的」与「真实接口返回的」是同一批数据。
-- ==========================================================

-- ---------- 门店 ----------
-- 营业时间 10:00-22:00（同日营业）
INSERT INTO t_st_store (code, name, address, phone, open_time, close_time, status)
VALUES ('GM001', '剪爱·国贸店', '朝阳区建国门外大街 1 号国贸商城 B1', '13800000001', '10:00:00', '22:00:00', 1);

-- 跨午夜营业 10:00-02:00，用于演示 TimeSlot.split 的跨午夜分支
INSERT INTO t_st_store (code, name, address, phone, open_time, close_time, status)
VALUES ('WL002', '剪爱·望京店', '朝阳区望京 SOHO T2 一层 108', '13800000002', '10:00:00', '02:00:00', 1);

INSERT INTO t_st_store (code, name, address, phone, open_time, close_time, status)
VALUES ('ZGC03', '剪爱·中关村店', '海淀区中关村大街 27 号院 3 号楼', '13800000003', '09:30:00', '21:30:00', 1);

-- ---------- 服务项目 ----------
INSERT INTO t_sv_service_item (code, name, category_id, price, duration_minutes, status, description)
VALUES ('WASH', '洗剪吹', 1, 68.00, 45, 1, '洗发 + 剪发 + 吹干造型');

INSERT INTO t_sv_service_item (code, name, category_id, price, duration_minutes, status, description)
VALUES ('PERM', '烫发', 3, 398.00, 120, 1, '资深及以上职级可承接');

INSERT INTO t_sv_service_item (code, name, category_id, price, duration_minutes, status, description)
VALUES ('DYE', '染发', 3, 328.00, 90, 1, '资深及以上职级可承接');

INSERT INTO t_sv_service_item (code, name, category_id, price, duration_minutes, status, description)
VALUES ('CARE', '头皮护理', 1, 168.00, 60, 1, '深层清洁 + 头皮按摩');

-- 已下架，用于演示顾客端看不到下架项目
INSERT INTO t_sv_service_item (code, name, category_id, price, duration_minutes, status, description)
VALUES ('OLD01', '老式吹剪（已停售）', 1, 30.00, 30, 0, '季节性下架');

-- ---------- 技师 ----------
-- 国贸店（store_id = 1）
INSERT INTO t_br_barber (store_id, name, phone, level, status, rating, total_service_count)
VALUES (1, '阿杰', '13900000001', 4, 1, 4.9, 1286);

INSERT INTO t_br_barber (store_id, name, phone, level, status, rating, total_service_count)
VALUES (1, '小林', '13900000002', 3, 1, 4.7, 542);

INSERT INTO t_br_barber (store_id, name, phone, level, status, rating, total_service_count)
VALUES (1, '小陈', '13900000003', 2, 0, 4.5, 213);

-- 望京店（store_id = 2，跨午夜营业）
INSERT INTO t_br_barber (store_id, name, phone, level, status, rating, total_service_count)
VALUES (2, '阿雯', '13900000004', 4, 1, 5.0, 2031);

INSERT INTO t_br_barber (store_id, name, phone, level, status, rating, total_service_count)
VALUES (2, '大刘', '13900000005', 2, 1, 4.3, 98);

-- 中关村店（store_id = 3）
INSERT INTO t_br_barber (store_id, name, phone, level, status, rating, total_service_count)
VALUES (3, '凯文', '13900000006', 3, 1, 4.8, 764);
