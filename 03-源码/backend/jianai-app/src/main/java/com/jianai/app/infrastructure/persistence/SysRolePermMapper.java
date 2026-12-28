package com.jianai.app.infrastructure.persistence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 角色-权限码查询。
 *
 * <p>权限码在登录时一次性读出并放进 JWT，请求时不再查库 ——
 * 这是 ADR-006「无状态」的关键：鉴权不依赖任何数据库往返。
 */
@Mapper
public interface SysRolePermMapper {

    /** 单个角色的全部权限码 */
    @Select("""
            SELECT DISTINCT p.perm_code
            FROM t_sys_role_perm p
            JOIN t_sys_role r ON r.id = p.role_id
            WHERE r.role_code = #{roleCode} AND r.deleted = 0
            """)
    List<String> findPermCodesByRoleCode(@Param("roleCode") String roleCode);

    /**
     * 多个角色的权限码并集（去重）。
     *
     * <p>用 default 方法在内存中合并而非一条 {@code IN} SQL：
     * 角色数通常为 1~2，一次连接往返的代价远大于几次内存查询；
     * 同时避免了动态拼接 {@code IN} 列表。
     */
    default List<String> findPermCodesByRoleCodes(List<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return List.of();
        }
        return roleCodes.stream()
                .flatMap(code -> findPermCodesByRoleCode(code).stream())
                .distinct()
                .toList();
    }
}
