package com.jianai.common.event;

import java.time.LocalDate;

/** 预约结算事实发生变动，需要重新计算对应营业日。 */
public record ReportFactsChangedEvent(LocalDate businessDate) {
}
