package com.jianai.app.infrastructure.persistence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用户-角色关联查询。
 *
 * <p>顾客注册仅绑定既有 CUSTOMER 角色，角色元数据由迁移脚本维护。
 */
@Mapper
public interface SysUserRoleMapper {

    @Insert("""
            INSERT INTO t_sys_user_role(user_id, role_id)
            SELECT #{userId}, id FROM t_sys_role
            WHERE role_code = 'CUSTOMER' AND deleted = 0
            """)
    int assignCustomerRole(@Param("userId") Long userId);

    /**
     * 查询用户拥有的角色编码。
     *
     * <p>走 {@code t_sys_role} 关联而非只在 {@code t_sys_user_role} 里存编码，
     * 是为了让「角色元数据（名称、数据范围）」有单独的去处。
     */
    @Select("""
            SELECT r.role_code
            FROM t_sys_user_role ur
            JOIN t_sys_role r ON r.id = ur.role_id
            WHERE ur.user_id = #{userId} AND r.deleted = 0 ORDER BY r.id
            """)
    List<String> findRoleCodesByUserId(@Param("userId") Long userId);
}
