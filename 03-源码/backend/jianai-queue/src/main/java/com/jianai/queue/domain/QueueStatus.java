package com.jianai.queue.domain;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 排队号状态机（C2 复杂度场景的第二个落点，与预约 6 态互补）。
 *
 * <p><b>状态集合（5 态）：</b>
 * <pre>
 *   等待中(WAITING) ──call()──▶ 叫号中(CALLING) ──beginService()──▶ 服务中(SERVING) ──complete()──▶ 已完成(DONE)
 *        ▲                          │
 *        │ skip()（未达 2 次）       └── skip()（达到 2 次）──▶ 已跳过(SKIPPED)
 *        └──────────────────────────────────────────────────────┘
 * </pre>
 *
 * <p><b>为什么 SKIPPED 是终态且等价于「爽约」：</b>
 * 顾客被叫号却不在（超时），一次可理解、跳回队尾再等；连续 2 次不在，
 * 视为放弃排队，标记 SKIPPED 释放技师档期。DONE / SKIPPED 均不可再迁移。
 *
 * <p><b>状态迁移的唯一入口</b>在 {@link QueueTicket} 的领域方法内，
 * 本枚举只负责「某状态允许转移到哪些状态」的纯规则，二者配合实现
 * 「不变量集中、无法绕过」的状态机（与预约模块同构）。
 */
public enum QueueStatus {

    /** 等待中（已签到入队，尚未被叫号） */
    WAITING(1, "等待中"),

    /** 叫号中（技师已叫号，等待顾客落座） */
    CALLING(2, "已叫号"),

    /** 服务中（顾客已落座，开始服务） */
    SERVING(3, "服务中"),

    /** 已完成（终态） */
    DONE(4, "已完成"),

    /** 已跳过/爽约（终态：被叫号 2 次未响应） */
    SKIPPED(5, "已跳过");

    private final int code;

    private final String label;

    QueueStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按数据库存储值解析，无法识别时按最保守的 SKIPPED 处理（fail-safe） */
    public static QueueStatus fromCode(Integer code) {
        if (code == null) {
            return SKIPPED;
        }
        for (QueueStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        return SKIPPED;
    }

    /** 是否终态（不可再迁移） */
    public boolean isTerminal() {
        return this == DONE || this == SKIPPED;
    }

    // ==================== 迁移规则（集中定义，唯一真相） ====================

    private static final Map<QueueStatus, Set<QueueStatus>> TRANSITIONS = buildTransitions();

    private static Map<QueueStatus, Set<QueueStatus>> buildTransitions() {
        Map<QueueStatus, Set<QueueStatus>> m = new EnumMap<>(QueueStatus.class);
        // 签到后进入等待；等待中只能被叫号
        m.put(WAITING, EnumSet.of(CALLING));
        // 叫号中：开始服务 / 跳回等待（未达 2 次）/ 标记跳过（达 2 次）
        m.put(CALLING, EnumSet.of(SERVING, WAITING, SKIPPED));
        // 服务中：完成
        m.put(SERVING, EnumSet.of(DONE));
        // 终态无出边
        m.put(DONE, EnumSet.noneOf(QueueStatus.class));
        m.put(SKIPPED, EnumSet.noneOf(QueueStatus.class));
        return m;
    }

    /** 当前状态是否允许迁移到 target */
    public boolean canTransitionTo(QueueStatus target) {
        Set<QueueStatus> allowed = TRANSITIONS.get(this);
        return allowed != null && allowed.contains(target);
    }
}
