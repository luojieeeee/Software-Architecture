package com.jianai.common.security;

/**
 * 角色编码（RBAC 接口级与数据级鉴权的共同依据）。
 *
 * <p>与 {@code t_sys_role.role_code} 一一对应，也是 JWT payload 中
 * {@code role} 字段的取值（ADR-006）。
 *
 * <p><b>为什么放在 common 而不是某个业务模块：</b>
 * 数据级过滤（Service 层按 {@link DataScope} 追加条件）发生在各个业务模块内，
 * 若角色定义只放在 app 模块，业务模块就要反向依赖 app —— 而 app 依赖所有业务模块，
 * 会形成循环。角色是横切关注点，属于共享内核。
 */
public enum RoleCode {

    /** 系统管理员：全域数据 */
    ADMIN(DataScope.ALL),

    /** 店长：本店数据 */
    MANAGER(DataScope.STORE),

    /** 技师：本人相关数据 */
    BARBER(DataScope.SELF),

    /** 顾客：本人预约数据 */
    CUSTOMER(DataScope.SELF);

    private final DataScope dataScope;

    RoleCode(DataScope dataScope) {
        this.dataScope = dataScope;
    }

    public DataScope getDataScope() {
        return dataScope;
    }

    /** 按编码解析，无法识别时返回 null（由调用方决定是否拒绝登录） */
    public static RoleCode fromCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        try {
            return valueOf(code.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
