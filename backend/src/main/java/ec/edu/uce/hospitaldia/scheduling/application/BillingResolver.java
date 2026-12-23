package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Decides at booking time whether an appointment is free or must be paid (DP-140).
 *
 * <p>A verified active student never pays, even when also an employee (BR-33). Everyone else pays
 * the tariff configured for the service, regardless of age or employment (BR-34). There is no
 * parameter for a price, a currency or an exemption: a client cannot influence the decision.
 *
 * <p>It only reads, so booking must call it before holding a slot.
 */
@Service
public class BillingResolver {

    private final StudentExemptionQuery studentExemption;
    private final ServiceTariffQuery serviceTariffs;

    public BillingResolver(StudentExemptionQuery studentExemption, ServiceTariffQuery serviceTariffs) {
        this.studentExemption = studentExemption;
        this.serviceTariffs = serviceTariffs;
    }

    /**
     * Resolves the billing of an appointment in the care unit.
     *
     * @param careUnitId the care unit that provides the service
     * @param patientEmail the email of the authenticated patient, taken from the access token
     * @throws MissingServiceTariffException when the patient must pay and the service has no tariff
     */
    public BillingDecision resolve(UUID careUnitId, PatientEmail patientEmail) {
        Objects.requireNonNull(careUnitId, "careUnitId must not be null");
        Objects.requireNonNull(patientEmail, "patientEmail must not be null");
        if (studentExemption.isVerifiedActiveStudent(patientEmail)) {
            return BillingDecision.freeStudent();
        }
        return serviceTariffs
                .tariffOf(careUnitId)
                .map(BillingDecision::paymentRequired)
                .orElseThrow(() -> new MissingServiceTariffException(careUnitId));
    }
}
