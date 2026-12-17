package ec.edu.uce.hospitaldia.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProfessionalTests {

    private static Professional professional(String displayName) {
        return new Professional(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), displayName, true);
    }

    @Test
    void deactivateReturnsAnInactiveCopyAndKeepsTheOriginal() {
        Professional original = professional("Dra. Ana Torres");

        Professional deactivated = original.deactivate();

        assertThat(deactivated.active()).isFalse();
        assertThat(deactivated).usingRecursiveComparison().ignoringFields("active").isEqualTo(original);
        assertThat(original.active()).isTrue();
    }

    @Test
    void blankDisplayNameIsRejected() {
        assertThatThrownBy(() -> professional(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("displayName must not be blank");
    }

    @Test
    void referencesAreRequired() {
        assertThatThrownBy(() -> new Professional(UUID.randomUUID(), null, UUID.randomUUID(), "Dr. Luis Vera", true))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("userId must not be null");
        assertThatThrownBy(() -> new Professional(UUID.randomUUID(), UUID.randomUUID(), null, "Dr. Luis Vera", true))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("careUnitId must not be null");
    }
}
