package com.jianai.app.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 审计字段自动填充。
 *
 * <p>让 {@code created_at} / {@code updated_at} 无需在每个 Mapper 调用处
 * 手工设置。PO 上已标注 {@code @TableField(fill = ...)} 指定填充时机。
 *
 * <p><b>为什么用 strictInsertFill 而非直接 setFieldValByName：</b>
 * strict 版本会检查字段当前值是否已存在，已存在的**不覆盖**。
 * 这样从数据库读出来再更新的对象，其原始创建时间不会被改成当前时间。
 */
@Component
public class AuditFieldHandler implements MetaObjectHandler {

    @Override
    public void insertFill(MetaObject metaObject) {
        strictInsertFill(metaObject, "createdAt", LocalDateTime.class, LocalDateTime.now());
        strictInsertFill(metaObject, "updatedAt", LocalDateTime.class, LocalDateTime.now());
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        strictUpdateFill(metaObject, "updatedAt", LocalDateTime.class, LocalDateTime.now());
    }
}
