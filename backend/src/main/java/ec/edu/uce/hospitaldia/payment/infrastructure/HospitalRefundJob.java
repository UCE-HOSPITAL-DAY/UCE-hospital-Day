package ec.edu.uce.hospitaldia.payment.infrastructure;

import ec.edu.uce.hospitaldia.payment.application.RefundHospitalCancellations;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Sends to Stripe the refunds of appointments cancelled by the hospital (DP-356), every minute by default. */
@Component
class HospitalRefundJob {

    /** Refunds sent per run; any rest is sent in the next run. */
    static final int BATCH_SIZE = 50;

    private final RefundHospitalCancellations refunds;

    HospitalRefundJob(RefundHospitalCancellations refunds) {
        this.refunds = refunds;
    }

    @Scheduled(cron = "${payment.refund-cron}")
    void run() {
        refunds.refundPending(BATCH_SIZE);
    }
}
