package com.jianai.app.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 系统用户 Mapper。
 *
 * <p>自定义 SQL 里必须显式写 {@code deleted = 0}：全局逻辑删除配置
 * 只对 MyBatis-Plus 内置方法生效，{@code @Select} 写的 SQL 原样执行。
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUserPO> {
    @org.apache.ibatis.annotations.Select("""
            SELECT id, username, store_id, barber_id, member_id, status, version, deleted
            FROM t_sys_user WHERE id=#{id} AND deleted=0
            """)
    SysUserPO findSessionUser(Long id);


    /**
     * 按登录名查询（仅未删除的）。
     *
     * @return 不存在时返回 null（登录场景由调用方转换为「账号或密码错误」，
     *         不区分「账号不存在」与「密码错误」，避免暴露账号是否存在）
     */
    @Select("""
            SELECT id, username, password_hash, nickname, store_id, barber_id, member_id,
                   status, version, deleted, created_at, updated_at
            FROM t_sys_user
            WHERE username = #{username} AND deleted = 0
            LIMIT 1
            """)
    SysUserPO findByUsername(@Param("username") String username);
}
