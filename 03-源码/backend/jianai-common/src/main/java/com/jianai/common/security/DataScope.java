package com.jianai.common.security;

/**
 * 数据范围（RBAC 第三层「数据级」过滤的依据）。
 *
 * <p>与 04-数据架构视图.md §4.2 中 {@code t_sys_role.data_scope} 对应：
 * <table>
 *   <tr><th>取值</th><th>含义</th><th>典型角色</th></tr>
 *   <tr><td>ALL</td><td>全域数据可见</td><td>ADMIN</td></tr>
 *   <tr><td>STORE</td><td>仅本店数据可见</td><td>MANAGER</td></tr>
 *   <tr><td>SELF</td><td>仅本人相关数据可见</td><td>BARBER / CUSTOMER</td></tr>
 * </table>
 *
 * <p>NFR-07「店长越权访问其他门店数据拦截率 100%」即由 STORE 范围 +
 * Service 层强制追加 {@code storeId} 过滤条件共同保证。
 */
public enum DataScope {

    /** 全域可见（admin） */
    ALL,

    /** 仅本店可见（店长） */
    STORE,

    /** 仅本人相关可见（技师 / 顾客） */
    SELF;

    /** 按数据库存储值解析，无法识别时按最保守的 SELF 处理 */
    public static DataScope fromCode(String code) {
        if (code == null) {
            return SELF;
        }
        for (DataScope scope : values()) {
            if (scope.name().equalsIgnoreCase(code.trim())) {
                return scope;
            }
        }
        return SELF;
    }
}
