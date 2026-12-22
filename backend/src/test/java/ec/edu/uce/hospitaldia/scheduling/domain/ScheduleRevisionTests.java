package ec.edu.uce.hospitaldia.scheduling.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ScheduleRevisionTests {

    @Test
    void startsAtZero() {
        assertThat(ScheduleRevision.initial().value()).isZero();
    }

    @Test
    void acceptsAPositiveRevision() {
        assertThat(new ScheduleRevision(3).value()).isEqualTo(3);
    }

    @Test
    void rejectsANegativeRevision() {
        assertThatThrownBy(() -> new ScheduleRevision(-1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A schedule revision must not be negative");
    }
}
