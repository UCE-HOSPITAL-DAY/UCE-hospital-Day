package ec.edu.uce.hospitaldia.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CareUnitTests {

    private static CareUnit unit(String name, String type) {
        return new CareUnit(UUID.randomUUID(), name, "Consulta general", type, true);
    }

    @Test
    void deactivateReturnsAnInactiveCopyAndKeepsTheOriginal() {
        CareUnit original = unit("Medicina General", "CONSULTATION");

        CareUnit deactivated = original.deactivate();

        assertThat(deactivated.active()).isFalse();
        assertThat(deactivated).usingRecursiveComparison().ignoringFields("active").isEqualTo(original);
        assertThat(original.active()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void blankNameIsRejected(String blank) {
        assertThatThrownBy(() -> unit(blank, "CONSULTATION"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("name must not be blank");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void blankTypeIsRejected(String blank) {
        assertThatThrownBy(() -> unit("Medicina General", blank))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("type must not be blank");
    }

    @Test
    void missingValuesAreRejected() {
        assertThatThrownBy(() -> new CareUnit(null, "Odontología", "", "CONSULTATION", true))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("id must not be null");
        assertThatThrownBy(() -> new CareUnit(UUID.randomUUID(), "Odontología", null, "CONSULTATION", true))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("description must not be null");
    }
}
