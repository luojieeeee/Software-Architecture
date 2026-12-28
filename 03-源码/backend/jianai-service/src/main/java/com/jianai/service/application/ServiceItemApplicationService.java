package com.jianai.service.application;

import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.service.domain.ServiceItem;
import com.jianai.service.domain.ServiceItemRepository;
import com.jianai.service.domain.ServiceStatus;
import com.jianai.service.dto.ServiceItemResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 服务项目应用服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceItemApplicationService {

    private final ServiceItemRepository serviceItemRepository;

    /** 创建服务项目 */
    @Transactional
    public ServiceItemResponse create(String code, String name, Long categoryId,
                                      java.math.BigDecimal price, int durationMinutes,
                                      String description) {
        if (serviceItemRepository.existsByCode(code)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "服务编码已存在");
        }
        ServiceItem item = ServiceItem.create(code, name, categoryId,
                new com.jianai.common.domain.Money(price), durationMinutes, description);
        ServiceItem saved = serviceItemRepository.save(item);
        log.info("创建服务项目成功 id={} code={}", saved.getId(), saved.getCode());
        return ServiceItemResponse.from(saved);
    }

    /** 查询详情 */
    @Transactional(readOnly = true)
    public ServiceItemResponse getById(Long id) {
        return ServiceItemResponse.from(findOrThrow(id));
    }

    /** 查询所有上架中的服务项目（顾客端） */
    @Transactional(readOnly = true)
    public List<ServiceItemResponse> listOnSale() {
        return serviceItemRepository.findAllOnSale(100).stream()
                .map(ServiceItemResponse::from)
                .toList();
    }

    /** 下架 */
    @Transactional
    public void takeOffSale(Long id) {
        ServiceItem item = findOrThrow(id);
        item.setStatus(ServiceStatus.OFF_SALE);
        serviceItemRepository.save(item);
        log.info("服务项目下架 id={}", id);
    }

    /** 上架 */
    @Transactional
    public void putOnSale(Long id) {
        ServiceItem item = findOrThrow(id);
        item.setStatus(ServiceStatus.ON_SALE);
        serviceItemRepository.save(item);
        log.info("服务项目上架 id={}", id);
    }

    private ServiceItem findOrThrow(Long id) {
        return serviceItemRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.SERVICE_NOT_FOUND));
    }
}
