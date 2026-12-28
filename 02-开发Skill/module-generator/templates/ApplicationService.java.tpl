package com.jianai.__MODULE__.application;

import com.jianai.common.exception.BizException;
import com.jianai.__MODULE__.domain.__ENTITY__;
import com.jianai.__MODULE__.domain.__ENTITY__Repository;
import com.jianai.__MODULE__.dto.__ENTITY__Request;
import com.jianai.__MODULE__.dto.__ENTITY__Response;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * __ENTITY__ 应用层：用例编排与事务边界。
 *
 * <p>职责约束：
 * <ul>
 *   <li>事务边界仅在本层 public 方法（{@code @Transactional}）；</li>
 *   <li>业务规则下沉到领域层，本层只做编排与跨聚合协调；</li>
 *   <li>本层不出现 HTTP / Servlet 细节。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class __ENTITY__ApplicationService {

    private final __ENTITY__Repository __ENTITY_LOWER__Repository;

    /**
     * 创建 __ENTITY__。
     *
     * @param request 创建请求
     * @return 新建实体主键
     * @throws BizException 当业务不变式被违反时抛出
     */
    @Transactional
    public Long create(__ENTITY__Request request) {
        // 1. 组装领域实体（业务不变式在实体/工厂内校验）
        __ENTITY__ entity = __ENTITY__.create(request);
        // 2. 持久化（接口定义在 domain，实现在 infrastructure）
        __ENTITY__ saved = __ENTITY_LOWER__Repository.save(entity);
        log.info("create __ENTITY__ success, id={}", saved.getId());
        return saved.getId();
    }

    /**
     * 分页查询 __ENTITY__。
     *
     * @param page 页码（从 1 开始）
     * @param size 每页条数
     * @return 视图列表
     */
    @Transactional(readOnly = true)
    public List<__ENTITY__Response> page(int page, int size) {
        return __ENTITY_LOWER__Repository.page(page, size)
                .stream().map(__ENTITY__Response::of).collect(Collectors.toList());
    }

    /**
     * 按主键查询 __ENTITY__。
     *
     * @param id 主键
     * @return 视图
     * @throws BizException 实体不存在时抛出
     */
    @Transactional(readOnly = true)
    public __ENTITY__Response getById(Long id) {
        __ENTITY__ entity = __ENTITY_LOWER__Repository.findById(id)
                .orElseThrow(() -> new BizException(40401, "__ENTITY__ 不存在: " + id));
        return __ENTITY__Response.of(entity);
    }

    // TODO: 补充状态流转等用例；异步消息通过 RabbitTemplate 在本层发送
}
