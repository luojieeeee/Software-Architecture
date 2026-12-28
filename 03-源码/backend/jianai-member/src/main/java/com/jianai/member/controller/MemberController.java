package com.jianai.member.controller;

import com.jianai.common.result.PageResult;
import com.jianai.common.result.Result;
import com.jianai.member.application.MemberApplicationService;
import com.jianai.member.dto.BalanceLogResponse;
import com.jianai.member.dto.ConsumeRequest;
import com.jianai.member.dto.CreateMemberRequest;
import com.jianai.member.dto.MemberPageQuery;
import com.jianai.member.dto.MemberResponse;
import com.jianai.member.dto.PointLogResponse;
import com.jianai.member.dto.PointsDeductRequest;
import com.jianai.member.dto.RechargeRequest;
import com.jianai.member.dto.RefundRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 会员 REST 接口（FR-10/11/12）。
 *
 * <p><b>权限码（RBAC 第 ② 层）：</b>与 V11 种子数据中 {@code t_sys_role_perm}
 * 的分配对应；数据级过滤（顾客仅限本人）在 Service 层叠加（第 ③ 层）。
 *
 * <p><b>base path 用复数 {@code /api/v1/members}：</b>与预约模块
 * （{@code /api/v1/appointments}）保持同一约定——REST 资源集合用复数，
 * 单个资源操作用 {@code /{id}/动作}。
 *
 * <p><b>充值/扣减/退费用 POST 而非 PUT：</b>它们是<b>资金动作</b>
 * （命令），不是资源字段更新；且均须留痕（流水），语义上是「发起一笔交易」。
 */
@RestController
@RequestMapping("/api/v1/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberApplicationService memberApplicationService;

    /** 会员建档（管理员/店长） */
    @PostMapping
    @PreAuthorize("hasAuthority('member:create')")
    public Result<MemberResponse> create(@Valid @RequestBody CreateMemberRequest request) {
        return Result.ok(memberApplicationService.create(request));
    }

    /** 当前登录顾客的会员卡（H5「我的」入口） */
    @GetMapping("/me")
    @PreAuthorize("hasAuthority('member:read')")
    public Result<MemberResponse> getMe() {
        return Result.ok(memberApplicationService.getMe());
    }

    /** 会员分页（管理端会员列表） */
    @GetMapping
    @PreAuthorize("hasAuthority('member:read')")
    public Result<PageResult<MemberResponse>> page(@Valid MemberPageQuery query) {
        return Result.ok(memberApplicationService.page(query));
    }

    /** 会员详情 */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('member:read')")
    public Result<MemberResponse> getById(@PathVariable Long id) {
        return Result.ok(memberApplicationService.getById(id));
    }

    /** 储值充值（档位赠送服务端计算） */
    @PostMapping("/{id}/recharge")
    @PreAuthorize("hasAuthority('member:recharge')")
    public Result<MemberResponse> recharge(@PathVariable Long id,
                                           @Valid @RequestBody RechargeRequest request) {
        return Result.ok(memberApplicationService.recharge(id, request));
    }

    /** 储值消费扣减（支付场景前置能力） */
    @PostMapping("/{id}/consume")
    @PreAuthorize("hasAuthority('member:consume')")
    public Result<MemberResponse> consume(@PathVariable Long id,
                                          @Valid @RequestBody ConsumeRequest request) {
        return Result.ok(memberApplicationService.consume(id, request));
    }

    /** 退费（取消/申诉退回储值） */
    @PostMapping("/{id}/refund")
    @PreAuthorize("hasAuthority('member:refund')")
    public Result<MemberResponse> refund(@PathVariable Long id,
                                         @Valid @RequestBody RefundRequest request) {
        return Result.ok(memberApplicationService.refund(id, request));
    }

    /** 积分扣减（兑换/冲正） */
    @PostMapping("/{id}/points/deduct")
    @PreAuthorize("hasAuthority('member:points')")
    public Result<MemberResponse> deductPoints(@PathVariable Long id,
                                               @Valid @RequestBody PointsDeductRequest request) {
        return Result.ok(memberApplicationService.deductPoints(id, request));
    }

    /** 冻结会员（风控） */
    @PostMapping("/{id}/freeze")
    @PreAuthorize("hasAuthority('member:manage')")
    public Result<MemberResponse> freeze(@PathVariable Long id) {
        return Result.ok(memberApplicationService.freeze(id));
    }

    /** 解冻会员 */
    @PostMapping("/{id}/unfreeze")
    @PreAuthorize("hasAuthority('member:manage')")
    public Result<MemberResponse> unfreeze(@PathVariable Long id) {
        return Result.ok(memberApplicationService.unfreeze(id));
    }

    /** 储值流水（对账） */
    @GetMapping("/{id}/balance-logs")
    @PreAuthorize("hasAuthority('member:read')")
    public Result<List<BalanceLogResponse>> balanceLogs(@PathVariable Long id) {
        return Result.ok(memberApplicationService.getBalanceLogs(id));
    }

    @GetMapping("/{id}/consumptions")
    @PreAuthorize("hasAuthority('member:read')")
    public Result<List<com.jianai.member.domain.MemberConsumption>> consumptions(@PathVariable Long id) {
        return Result.ok(memberApplicationService.getConsumptions(id));
    }

    /** 积分流水 */
    @GetMapping("/{id}/point-logs")
    @PreAuthorize("hasAuthority('member:read')")
    public Result<List<PointLogResponse>> pointLogs(@PathVariable Long id) {
        return Result.ok(memberApplicationService.getPointLogs(id));
    }
}
