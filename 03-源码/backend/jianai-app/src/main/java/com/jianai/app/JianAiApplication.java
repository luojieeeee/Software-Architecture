package com.jianai.app;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 剪爱（Jian.Ai）后端启动类。
 *
 * <p><b>为什么单独一个 app 模块做启动（ADR-003）：</b>
 * 7 个业务模块保持「不依赖 Spring Boot 上下文也能编译」的纯净性，
 * 所有装配关注点（自动配置、Bean 扫描、Flyway、Security）集中在此。
 * 好处：业务模块可被独立测试；将来若拆出微服务，改动集中在一处。
 *
 * <p><b>为什么必须显式指定 scanBasePackages = "com.jianai"：</b>
 * {@code @SpringBootApplication} 默认只扫描自身所在包及其子包
 * （这里是 {@code com.jianai.app}）。业务模块的 Controller / Service /
 * Repository 都在 {@code com.jianai.store}、{@code com.jianai.barber} 等
 * 平级包下，不显式扩大扫描范围的话，这些 Bean 根本不会注册——
 * 表现为「启动完全正常，但所有业务接口 404」。这类故障没有编译期
 * 和启动期报错，只能靠端到端调用暴露，因此在此固定下来。
 *
 * <p><b>@MapperScan 说明：</b>MyBatis-Plus 的 Mapper 接口分散在各模块的
 * {@code infrastructure.persistence} 包下，用通配符一次性扫描，
 * 避免每加一个 Mapper 就要改配置。
 */
@SpringBootApplication(scanBasePackages = "com.jianai")
@MapperScan("com.jianai.*.infrastructure.persistence")
@EnableScheduling
public class JianAiApplication {

    public static void main(String[] args) {
        SpringApplication.run(JianAiApplication.class, args);
    }
}
