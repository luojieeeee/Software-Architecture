package com.jianai.app.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置。
 *
 * <p>注册两个关键插件：
 * <ul>
 *   <li><b>分页插件</b> —— 没有它，{@code selectPage} 会退化成全表查询。
 *       这正是「所有查询必须分页」这条规范能被执行的技术保障。</li>
 *   <li><b>乐观锁插件</b> —— 让 PO 上的 {@code @Version} 字段真正生效，
 *       支撑并发更新不互相覆盖。</li>
 * </ul>
 */
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        // 分页插件。指定 DbType.MYSQL 才能生成正确的 LIMIT 语法
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        // 单页最大 100 条，与 PageQuery 的 @Max(100) 呼应 —— 双保险
        pagination.setMaxLimit(100L);
        // 溢出总页数后回到第一页，避免 page=999 返回空列表让人以为没数据
        pagination.setOverflow(true);
        interceptor.addInnerInterceptor(pagination);

        // 乐观锁插件。仅对带 @Version 字段的实体生效
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());

        return interceptor;
    }
}
