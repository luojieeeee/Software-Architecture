ALTER TABLE t_ap_appointment ADD COLUMN remark VARCHAR(100) NULL COMMENT '顾客预约备注';

ALTER TABLE t_que_ticket ADD COLUMN queue_at DATETIME(6) NULL COMMENT '进入当前队尾的时间';
UPDATE t_que_ticket SET queue_at = checkin_at;
ALTER TABLE t_que_ticket MODIFY COLUMN queue_at DATETIME(6) NOT NULL COMMENT '进入当前队尾的时间';
