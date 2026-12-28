package com.jianai.app.config;

import com.jianai.app.security.JwtAuthenticationFilter;
import com.jianai.app.security.RestSecurityErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

import static org.springframework.security.config.Customizer.withDefaults;

/**
 * Spring Security 配置（ADR-006 认证方案的基础设施部分）。
 *
 * <p><b>认证与授权的分工：</b>
 * <ul>
 *   <li>本类只回答「你是谁」—— 解析 JWT、拒绝匿名访问需要登录的接口</li>
 *   <li>「你能做什么」由 Controller 上的 {@code @PreAuthorize} 回答
 *       （RBAC 第 ② 层，权限码声明在接口旁，可审计、可被脚本扫描）</li>
 * </ul>
 * 两者分开是有意的：认证规则全局统一，授权规则随业务演进，
 * 混在一个地方会导致每加一个接口都要改安全配置。
 *
 * <p><b>已固定的部分：</b>
 * <ul>
 *   <li>STATELESS 会话策略 —— 不用 Session，Token 自带全部身份信息</li>
 *   <li>CSRF 关闭 —— 纯 REST + JWT 无 Cookie，CSRF 无意义</li>
 *   <li>CORS 白名单 —— 前端独立部署（nginx:80）必须跨域</li>
 *   <li>BCrypt 密码编码器 —— 数据库绝不存明文密码</li>
 * </ul>
 *
 * <p><b>RBAC 三层防线的最终落地位置：</b>
 * <ol>
 *   <li>菜单级 —— 前端按角色渲染（原型已实现）</li>
 *   <li>路由级 —— 本类的 {@code authorizeHttpRequests} 规则（认证边界）</li>
 *   <li>接口级 —— Controller 的 {@code @PreAuthorize("hasAuthority('...')")}（权限边界）</li>
 *   <li>数据级 —— Service 按 {@code CurrentUser.dataScope()} 追加 storeId 过滤</li>
 * </ol>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    /**
     * 放行的公开路径（无需登录）。
     *
     * <p>顾客端浏览门店/服务/技师属于公开行为 —— 没登录也能看，
     * 点了「预约」才要求登录。这是转化率与安全的平衡点。
     *
     * <p><b>读操作才公开，写操作一律要登录：</b>公开路径按 GET 限定，
     * 新建/修改门店这类写操作即使路径相同也要求已登录，
     * 具体权限再由 @PreAuthorize 按权限码收窄。
     */
    private static final RequestRule[] PUBLIC_RULES = {
            new RequestRule(HttpMethod.GET, "/api/v1/walk-in-reviews/{token}"),
            new RequestRule(HttpMethod.POST, "/api/v1/walk-in-reviews/{token}"),
            // 门店浏览
            new RequestRule(HttpMethod.GET, "/api/v1/stores"),
            new RequestRule(HttpMethod.GET, "/api/v1/stores/open"),
            new RequestRule(HttpMethod.GET, "/api/v1/stores/{id}"),
            // 服务项目浏览
            new RequestRule(HttpMethod.GET, "/api/v1/services"),
            new RequestRule(HttpMethod.GET, "/api/v1/services/on-sale"),
            new RequestRule(HttpMethod.GET, "/api/v1/services/{id}"),
            // 技师浏览
            new RequestRule(HttpMethod.GET, "/api/v1/barbers"),
            new RequestRule(HttpMethod.GET, "/api/v1/barbers/bookable"),
            new RequestRule(HttpMethod.GET, "/api/v1/barbers/{id}"),
            // 可约时段查询：下单前的必要信息，同样公开
            new RequestRule(HttpMethod.GET, "/api/v1/appointments/available-slots"),
            // 登录：没有 Token 就无法登录，必须放行
            new RequestRule(HttpMethod.POST, "/api/v1/auth/login"),
            new RequestRule(HttpMethod.POST, "/api/v1/auth/register"),
            new RequestRule(HttpMethod.POST, "/api/v1/auth/register-verified"),
            new RequestRule(HttpMethod.POST, "/api/v1/auth/phone-code"),
            new RequestRule(HttpMethod.POST, "/api/v1/auth/password-reset"),
            // OpenAPI 文档
            new RequestRule(HttpMethod.GET, "/v3/api-docs/**"),
            new RequestRule(HttpMethod.GET, "/swagger-ui/**"),
            new RequestRule(HttpMethod.GET, "/swagger-ui.html"),
            // 健康检查（部署探针用）
            new RequestRule(HttpMethod.GET, "/actuator/health"),
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtAuthenticationFilter jwtAuthenticationFilter,
                                                   RestSecurityErrorHandler restSecurityErrorHandler)
            throws Exception {
        http
                // REST + JWT 无需 CSRF 防护（无 Cookie 会话）
                .csrf(csrf -> csrf.disable())

                // 无状态会话：Token 自带身份，服务端不存任何会话
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // 跨域配置（前端独立域名/端口访问）
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                // JWT 过滤器：在 Spring Security 的用户名密码过滤器之前执行，
                // 把解析出的 CurrentUser 放进 SecurityContext
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)

                // 权限规则：公开路径放行，其余一律要求已登录
                .authorizeHttpRequests(auth -> {
                    for (RequestRule rule : PUBLIC_RULES) {
                        auth.requestMatchers(rule.method(), rule.pattern()).permitAll();
                    }
                    auth.anyRequest().authenticated();
                })

                // 失败响应统一为 Result<T> JSON（401 未登录 / 403 无权限）
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(restSecurityErrorHandler)
                        .accessDeniedHandler(restSecurityErrorHandler))

                // 禁用默认表单登录与 Basic 认证弹窗
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable());

        return http.build();
    }

    /**
     * CORS 配置。
     *
     * <p>允许的来源写成配置项而非硬编码，便于本地开发（localhost:5173）
     * 与生产（正式域名）切换。允许的 header/method 明确列出，
     * 不用 {@code *} —— 那是把门敞开。
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(
                "http://localhost",
                "http://localhost:80",
                "http://localhost:5173",
                "http://127.0.0.1"
        ));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of(
                "Content-Type", "Authorization", "X-Requested-With", "Accept"));
        // 暴露分页总数字段，前端需要读它
        config.setExposedHeaders(List.of("X-Total-Count"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    /**
     * 密码编码器。
     *
     * <p>BCrypt 自带盐值，同一密码每次哈希结果不同，
     * 因此不能用「哈希值相同」反推密码相同。强度 10 是
     * 安全与性能的平衡点（约 100ms/次）。
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    /** 公开路径规则：HTTP 方法 + Ant 风格路径模式 */
    private record RequestRule(HttpMethod method, String pattern) {
    }
}
