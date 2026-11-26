package com.kit.incident.sla;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SlaScheduler {

    private static final Logger log = LoggerFactory.getLogger(SlaScheduler.class);

    private final SlaService slaService;

    public SlaScheduler(SlaService slaService) {
        this.slaService = slaService;
    }

    @Scheduled(fixedDelayString = "${app.sla.check-interval-ms:60000}")
    public void checkSlas() {
        var result = slaService.evaluateOpenSlas();
        if (result.markedAtRisk() > 0 || result.markedBreached() > 0 || result.escalatedCount() > 0) {
            log.info("SLA check evaluated={} atRisk={} breached={} escalated={}",
                    result.evaluatedCount(), result.markedAtRisk(), result.markedBreached(), result.escalatedCount());
        }
    }
}
