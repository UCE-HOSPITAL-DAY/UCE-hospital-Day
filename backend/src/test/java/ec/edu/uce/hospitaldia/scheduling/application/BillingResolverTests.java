package ec.edu.uce.hospitaldia.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import ec.edu.uce.hospitaldia.scheduling.domain.PriceSnapshot;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BillingResolverTests {

    private static final UUID CARE_UNIT = UUID.randomUUID();
    private static final PriceSnapshot TARIFF = new PriceSnapshot(new BigDecimal("5.00"), "USD");
    private static final PatientEmail STUDENT = new PatientEmail("sofia.student@uce-demo.test", true);
    private static final PatientEmail STUDENT_EMPLOYEE =
            new PatientEmail("lucia.student.employee@uce-demo.test", true);
    private static final PatientEmail EMPLOYEE = new PatientEmail("mateo.employee@uce-demo.test", true);
    private static final PatientEmail PUBLIC_PATIENT = new PatientEmail("patient@example.test", true);

    private final StudentExemptionQuery studentExemption = mock(StudentExemptionQuery.class);
    private final ServiceTariffQuery serviceTariffs = mock(ServiceTariffQuery.class);
    private final BillingResolver resolver = new BillingResolver(studentExemption, serviceTariffs);

    @Test
    void verifiedActiveStudentIsFreeAndNeedsNoTariff() {
        when(studentExemption.isVerifiedActiveStudent(STUDENT)).thenReturn(true);

        assertFree(resolver.resolve(CARE_UNIT, STUDENT));
        verifyNoInteractions(serviceTariffs);
    }

    @Test
    void studentWhoIsAlsoAnEmployeeIsFree() {
        when(studentExemption.isVerifiedActiveStudent(STUDENT_EMPLOYEE)).thenReturn(true);

        assertFree(resolver.resolve(CARE_UNIT, STUDENT_EMPLOYEE));
    }

    @Test
    void everyOtherPatientPaysTheSameServiceTariff() {
        when(serviceTariffs.tariffOf(CARE_UNIT)).thenReturn(Optional.of(TARIFF));

        BillingDecision employee = resolver.resolve(CARE_UNIT, EMPLOYEE);

        assertThat(employee.mode()).isEqualTo(BillingMode.SANDBOX_PAYMENT_REQUIRED);
        assertThat(employee.price()).contains(TARIFF);
        assertThat(resolver.resolve(CARE_UNIT, PUBLIC_PATIENT)).isEqualTo(employee);
    }

    @Test
    void payingPatientIsRejectedWhenTheServiceHasNoTariff() {
        when(serviceTariffs.tariffOf(CARE_UNIT)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> resolver.resolve(CARE_UNIT, EMPLOYEE))
                .isInstanceOf(MissingServiceTariffException.class)
                .hasMessageContaining(CARE_UNIT.toString());
    }

    @Test
    void theDecisionUsesOnlyTheServerSidePorts() {
        when(serviceTariffs.tariffOf(CARE_UNIT)).thenReturn(Optional.of(TARIFF));

        resolver.resolve(CARE_UNIT, EMPLOYEE);

        verify(studentExemption).isVerifiedActiveStudent(EMPLOYEE);
        verify(serviceTariffs).tariffOf(CARE_UNIT);
        verifyNoMoreInteractions(studentExemption, serviceTariffs);
    }

    /** Fails if someone adds a way to pass a price, a currency or an exemption to the resolver. */
    @Test
    void callersCanOnlyPassTheCareUnitAndThePatientEmail() {
        assertThat(Arrays.stream(BillingResolver.class.getDeclaredMethods())
                        .filter(method -> Modifier.isPublic(method.getModifiers())))
                .singleElement()
                .extracting(Method::getParameterTypes)
                .isEqualTo(new Class<?>[] {UUID.class, PatientEmail.class});
    }

    @Test
    void decisionRejectsAPriceThatDoesNotMatchTheMode() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new BillingDecision(BillingMode.FREE_STUDENT, Optional.of(TARIFF)));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new BillingDecision(BillingMode.SANDBOX_PAYMENT_REQUIRED, Optional.empty()));
    }

    private static void assertFree(BillingDecision decision) {
        assertThat(decision.mode()).isEqualTo(BillingMode.FREE_STUDENT);
        assertThat(decision.price()).isEmpty();
    }
}
