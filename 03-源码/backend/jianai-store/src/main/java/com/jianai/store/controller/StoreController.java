package com.jianai.store.controller;

import com.jianai.common.result.PageResult;
import com.jianai.common.result.Result;
import com.jianai.store.application.StoreApplicationService;
import com.jianai.store.dto.CreateStoreRequest;
import com.jianai.store.dto.StorePageQuery;
import com.jianai.store.dto.StoreResponse;
import com.jianai.store.dto.UpdateStoreRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 门店 REST 接口。
 *
 * <p><b>本类只做 HTTP 语义适配（R3）：</b>解析参数、调用应用服务、
 * 包装 {@link Result}。禁止出现：
 * <ul>
 *   <li>任何 {@code *Repository} 字段（必须经应用服务）</li>
 *   <li>{@code @Transactional}（事务在 application 层）</li>
 *   <li>业务判断（如「这个门店能不能删」）</li>
 * </ul>
 *
 * <p><b>权限说明：</b>读操作（详情/列表/营业中门店）对顾客公开，
 * 写操作统一要求 {@code store:manage} 权限码（RBAC 第 ② 层）。
 * URL 级认证规则在 jianai-app 模块的 SecurityConfig 统一配置。
 */
@RestController
@RequestMapping("/api/v1/stores")
@RequiredArgsConstructor
public class StoreController {

    private final StoreApplicationService storeApplicationService;

    /** 创建门店（管理员） */
    @PostMapping
    @PreAuthorize("hasAuthority('store:manage')")
    public Result<StoreResponse> create(@Valid @RequestBody CreateStoreRequest request) {
        return Result.ok(storeApplicationService.create(request));
    }

    /** 查询门店详情（公开） */
    @GetMapping("/{id}")
    public Result<StoreResponse> get(@PathVariable Long id) {
        return Result.ok(storeApplicationService.getById(id));
    }

    /** 分页查询（管理员端门店列表） */
    @GetMapping
    @PreAuthorize("hasAuthority('store:manage')")
    public Result<PageResult<StoreResponse>> page(@Valid StorePageQuery query) {
        return Result.ok(storeApplicationService.page(query));
    }

    /** 查询所有营业中门店（顾客端选择门店，公开） */
    @GetMapping("/open")
    public Result<List<StoreResponse>> listOpen() {
        return Result.ok(storeApplicationService.listOpen());
    }

    /** 修改门店信息（管理员） */
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('store:manage')")
    public Result<StoreResponse> update(@PathVariable Long id,
                                        @Valid @RequestBody UpdateStoreRequest request) {
        return Result.ok(storeApplicationService.update(id, request));
    }

    /** 停业门店（管理员） */
    @PostMapping("/{id}/close")
    @PreAuthorize("hasAuthority('store:manage')")
    public Result<Void> close(@PathVariable Long id) {
        storeApplicationService.close(id);
        return Result.ok();
    }

    /** 恢复营业（管理员） */
    @PostMapping("/{id}/reopen")
    @PreAuthorize("hasAuthority('store:manage')")
    public Result<Void> reopen(@PathVariable Long id) {
        storeApplicationService.reopen(id);
        return Result.ok();
    }
}
