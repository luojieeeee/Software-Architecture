package com.jianai.barber.infrastructure.persistence;

import com.jianai.barber.domain.Barber;
import com.jianai.barber.domain.BarberLevel;
import com.jianai.barber.domain.BarberStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Barber 领域对象 ⇄ BarberPO 转换器。
 *
 * <p>未知码值的处理策略与 store 模块一致：**取保守值**。
 * 职级未知 → 按「技师」处理（限制其接单范围）；
 * 状态未知 → 按「离职」处理（最严格，不允许被预约）。
 * 宁可少接一单，不可让脏数据通过。
 */
@Component
public class BarberPOAssembler {

    public Barber toDomain(BarberPO po) {
        if (po == null) {
            return null;
        }
        BarberLevel level = BarberLevel.fromCode(po.getLevel());
        BarberStatus status = BarberStatus.fromCode(po.getStatus());
        BigDecimal rating = po.getRating() == null ? new BigDecimal("5.0") : po.getRating();
        int count = po.getTotalServiceCount() == null ? 0 : po.getTotalServiceCount();
        return Barber.restore(
                po.getId(),
                po.getStoreId(),
                po.getName(),
                po.getPhone(),
                level == null ? BarberLevel.BARBER : level,
                status == null ? BarberStatus.RESIGNED : status,
                rating,
                count,
                po.getCreatedAt(),
                po.getUpdatedAt());
    }

    /** 领域对象 → 新 PO */
    public BarberPO toNewPO(Barber barber) {
        BarberPO po = new BarberPO();
        po.setStoreId(barber.getStoreId());
        po.setName(barber.getName());
        po.setPhone(barber.getPhone());
        po.setLevel(barber.getLevel().getCode());
        po.setStatus(barber.getStatus().getCode());
        po.setRating(barber.getRating());
        po.setTotalServiceCount(barber.getTotalServiceCount());
        return po;
    }

    /** 同步可变字段到已有 PO（不碰 id/version/审计字段） */
    public void applyToExistingPO(Barber barber, BarberPO po) {
        po.setStoreId(barber.getStoreId());
        po.setName(barber.getName());
        po.setPhone(barber.getPhone());
        po.setLevel(barber.getLevel().getCode());
        po.setStatus(barber.getStatus().getCode());
        po.setRating(barber.getRating());
        po.setTotalServiceCount(barber.getTotalServiceCount());
    }
}
