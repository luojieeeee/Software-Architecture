package com.jianai.service.infrastructure.persistence;

import com.jianai.common.domain.Money;
import com.jianai.service.domain.ServiceItem;
import com.jianai.service.domain.ServiceStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * ServiceItem 领域对象 ⇄ ServiceItemPO 转换器。
 */
@Component
public class ServiceItemPOAssembler {

    public ServiceItem toDomain(ServiceItemPO po) {
        if (po == null) {
            return null;
        }
        ServiceStatus status = ServiceStatus.fromCode(po.getStatus());
        Money price = po.getPrice() == null ? Money.zero() : new Money(po.getPrice());
        int duration = po.getDurationMinutes() == null ? 0 : po.getDurationMinutes();
        return ServiceItem.restore(
                po.getId(),
                po.getCode(),
                po.getName(),
                po.getCategoryId(),
                price,
                duration,
                status == null ? ServiceStatus.OFF_SALE : status,
                po.getDescription(),
                po.getCreatedAt(),
                po.getUpdatedAt());
    }

    public ServiceItemPO toNewPO(ServiceItem item) {
        ServiceItemPO po = new ServiceItemPO();
        po.setCode(item.getCode());
        po.setName(item.getName());
        po.setCategoryId(item.getCategoryId());
        po.setPrice(item.getPrice().amount());
        po.setDurationMinutes(item.getDurationMinutes());
        po.setStatus(item.getStatus().getCode());
        po.setDescription(item.getDescription());
        return po;
    }

    public void applyToExistingPO(ServiceItem item, ServiceItemPO po) {
        po.setName(item.getName());
        po.setCategoryId(item.getCategoryId());
        po.setPrice(item.getPrice().amount());
        po.setDurationMinutes(item.getDurationMinutes());
        po.setStatus(item.getStatus().getCode());
        po.setDescription(item.getDescription());
    }
}
