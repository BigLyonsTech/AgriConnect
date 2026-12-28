package com.agriconnect.payment.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Runs the time-based escrow work. Tests switch it off and call the services themselves. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.escrow.jobs-enabled", havingValue = "true", matchIfMissing = true)
public class EscrowJobs {

    private final EscrowService escrowService;
    private final RefundService refundService;

    public EscrowJobs(EscrowService escrowService, RefundService refundService) {
        this.escrowService = escrowService;
        this.refundService = refundService;
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT15M")
    public void releaseOverdue() {
        escrowService.releaseOverdue();
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT5M")
    public void processRefunds() {
        refundService.processRefunds();
    }
}
