package com.example.demo.overtime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends the settlement SMS. @TransactionalEventListener(AFTER_COMMIT) means it fires only
 * after the settlement commits — a rollback sends nothing, and a failure here can't undo the
 * committed rows (LF-204). A plain @EventListener would fire mid-transaction, which was the bug.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OvertimeSettledListener {

    private final SmsService smsService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOvertimeSettled(OvertimeSettledEvent event) {
        log.info("Settlement committed for worker {} ({}). Sending SMS notification.",
                event.getWorkerName(), event.getWorkerId());
        try {
            String message = String.format(
                    "Dear %s, your overtime of ₹%.2f for %s has been settled. Entries: %d.",
                    event.getWorkerName(),
                    event.getTotalOvertimePay(),
                    event.getYearMonth(),
                    event.getEntriesSettled()
            );
            smsService.sendSms(event.getWorkerPhone(), message);
        } catch (Exception e) {
            // SMS failure must NOT propagate — settlement is already committed
            log.error("SMS notification failed for worker {} ({}): {}",
                    event.getWorkerName(), event.getWorkerId(), e.getMessage());
            // TODO: queue for retry via dead-letter or scheduler
        }
    }
}
