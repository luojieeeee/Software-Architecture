package com.jianai.report.application;

import com.jianai.common.event.ReportFactsChangedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** 结算事务提交后重算业务日期，刷新看板缓存。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReportFactsChangedListener {
    private final ReportApplicationService reports;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onFactsChanged(ReportFactsChangedEvent event) {
        try {
            reports.refreshDaily(event.businessDate());
        } catch (RuntimeException exception) {
            log.error("结算后日报刷新失败 businessDate={}", event.businessDate(), exception);
        }
    }
}
