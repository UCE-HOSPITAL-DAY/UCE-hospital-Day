package ec.edu.uce.hospitaldia.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;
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

    @Test
    void tariffIsOptionalAndKeptWhenDeactivated() {
        Optional<ServiceTariff> tariff = Optional.of(new ServiceTariff(1500, "USD"));
        CareUnit priced =
                new CareUnit(UUID.randomUUID(), "Medicina General", "", "CONSULTATION", true, tariff);

        assertThat(priced.deactivate().tariff()).isEqualTo(tariff);
        assertThat(unit("Medicina General", "CONSULTATION").tariff()).isEmpty();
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
    void textsLongerThanTheirColumnAreRejected() {
        assertThatThrownBy(() -> unit("a".repeat(151), "CONSULTATION"))
                .isInstanceOf(InvalidCatalogDataException.class)
                .hasMessage("name must have at most 150 characters");
        assertThatThrownBy(() -> unit("Medicina General", "a".repeat(51)))
                .isInstanceOf(InvalidCatalogDataException.class)
                .hasMessage("type must have at most 50 characters");
        assertThatThrownBy(() ->
                        new CareUnit(UUID.randomUUID(), "Odontología", "a".repeat(501), "CONSULTATION", true))
                .isInstanceOf(InvalidCatalogDataException.class)
                .hasMessage("description must have at most 500 characters");
        assertThat(unit("a".repeat(150), "a".repeat(50)).active()).isTrue();
    }

    @Test
    void missingValuesAreRejected() {
        assertThatThrownBy(() -> new CareUnit(null, "Odontología", "", "CONSULTATION", true))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("id must not be null");
        assertThatThrownBy(() -> new CareUnit(UUID.randomUUID(), "Odontología", null, "CONSULTATION", true))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("description must not be null");
        assertThatThrownBy(() -> new CareUnit(UUID.randomUUID(), "Odontología", "", "CONSULTATION", true, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("tariff must not be null");
    }
}
