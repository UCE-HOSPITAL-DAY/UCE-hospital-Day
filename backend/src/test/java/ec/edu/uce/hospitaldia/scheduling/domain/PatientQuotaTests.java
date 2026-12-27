package ec.edu.uce.hospitaldia.scheduling.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PatientQuotaTests {

    @Test
    void allowsOneMoreWhenBothLimitsHaveRoom() {
        assertThatCode(() -> new PatientQuota(1, 0).requireRoomForOneMore()).doesNotThrowAnyException();
    }

    @Test
    void rejectsAThirdActiveAppointment() {
        assertThatThrownBy(() -> new PatientQuota(2, 0).requireRoomForOneMore())
                .isInstanceOf(PatientQuotaExceededException.class);
    }

    @Test
    void rejectsASecondActiveAppointmentInTheSameUnitAndDay() {
        assertThatThrownBy(() -> new PatientQuota(1, 1).requireRoomForOneMore())
                .isInstanceOf(PatientQuotaExceededException.class);
    }
}
