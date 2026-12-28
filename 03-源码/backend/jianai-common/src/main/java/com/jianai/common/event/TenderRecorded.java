package com.jianai.common.event;

import java.math.BigDecimal;

public record TenderRecorded(Long storeId, String paymentNo, int payType, int action,
                             BigDecimal amount, Long handledBy) {}
