package com.jianai.appointment.domain.review;

import java.time.LocalDateTime;

/**
 * 技师评价（review 域聚合根，FR-06 评价与评分）。
 *
 * <p><b>归属说明：</b>评价须校验「预约已完成且为本人」，强依赖
 * {@code Appointment} 状态；而 appointment 模块已单向依赖 barber 模块，
 * 故本聚合与 payment 域一同置于 appointment 模块，避免 barber→appointment
 * 反向依赖造成的循环（表名仍沿用 {@code t_br_barber_review} 语义命名）。
 *
 * <p><b>不变量：</b>
 * <ul>
 *   <li>评分必须为 1–5（{@link #validateScore} 在工厂方法内强校验）</li>
 *   <li>同一预约仅允许评价一次（{@code uk_appointment_review} 唯一约束兜底）</li>
 *   <li>评价创建后触发技师综合评分聚合更新（见 ReviewApplicationService）</li>
 * </ul>
 */
public class BarberReview {

    private Long id;
    private Long appointmentId;
    private Long barberId;
    private Long memberId;
    private int score;
    private String content;
    private int version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private BarberReview() {
    }

    /** 工厂：新建评价（校验评分范围） */
    public static BarberReview create(Long appointmentId, Long barberId, Long memberId,
                                      int score, String content) {
        validateScore(score);
        BarberReview r = new BarberReview();
        r.appointmentId = appointmentId;
        r.barberId = barberId;
        r.memberId = memberId;
        r.score = score;
        r.content = content;
        return r;
    }

    /** 工厂：从持久层重建 */
    public static BarberReview restore(Long id, Long appointmentId, Long barberId, Long memberId,
                                       int score, String content, int version,
                                       LocalDateTime createdAt, LocalDateTime updatedAt) {
        BarberReview r = new BarberReview();
        r.id = id;
        r.appointmentId = appointmentId;
        r.barberId = barberId;
        r.memberId = memberId;
        r.score = score;
        r.content = content;
        r.version = version;
        r.createdAt = createdAt;
        r.updatedAt = updatedAt;
        return r;
    }

    private static void validateScore(int score) {
        if (score < 1 || score > 5) {
            throw new IllegalArgumentException("评分必须为 1-5，当前=" + score);
        }
    }

    public Long getId() {
        return id;
    }

    public void assignId(Long id) {
        this.id = id;
    }

    public Long getAppointmentId() {
        return appointmentId;
    }

    public Long getBarberId() {
        return barberId;
    }

    public Long getMemberId() {
        return memberId;
    }

    public int getScore() {
        return score;
    }

    public String getContent() {
        return content;
    }

    public int getVersion() {
        return version;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
