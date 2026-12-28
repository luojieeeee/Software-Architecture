package com.jianai.__MODULE__.controller;

import com.jianai.common.result.Result;
import com.jianai.__MODULE__.application.__ENTITY__ApplicationService;
import com.jianai.__MODULE__.dto.__ENTITY__Request;
import com.jianai.__MODULE__.dto.__ENTITY__Response;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * __ENTITY__ 接入层。
 *
 * <p>职责约束（违反即破坏架构）：
 * <ul>
 *   <li>仅做参数校验与路由，禁止写业务逻辑；</li>
 *   <li>禁止直接调用 Repository / Redis / MQ；</li>
 *   <li>禁止标注 @Transactional；</li>
 *   <li>统一返回 {@link Result}。</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/__MODULE__")
@RequiredArgsConstructor
public class __ENTITY__Controller {

    private final __ENTITY__ApplicationService __ENTITY_LOWER__ApplicationService;

    /**
     * 创建 __ENTITY__。
     *
     * @param request 创建请求（字段校验见 DTO 注解）
     * @return 新建实体的主键
     */
    @PostMapping
    public Result<Long> create(@Valid @RequestBody __ENTITY__Request request) {
        return Result.ok(__ENTITY_LOWER__ApplicationService.create(request));
    }

    /**
     * 分页查询 __ENTITY__。
     *
     * @param page 页码，从 1 开始
     * @param size 每页条数
     * @return 分页结果
     */
    @GetMapping
    public Result<List<__ENTITY__Response>> page(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(__ENTITY_LOWER__ApplicationService.page(page, size));
    }

    /**
     * 按主键查询 __ENTITY__。
     *
     * @param id 主键
     * @return 实体视图
     */
    @GetMapping("/{id}")
    public Result<__ENTITY__Response> getById(@PathVariable Long id) {
        return Result.ok(__ENTITY_LOWER__ApplicationService.getById(id));
    }

    // TODO: 按 docs/api/openapi.yaml 契约补充其余接口
}
