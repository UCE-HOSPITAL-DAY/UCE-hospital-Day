package ec.edu.uce.hospitaldia.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.ServiceTariff;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ManageCareUnitTests {

    private final InMemoryCatalogRepository repository = new InMemoryCatalogRepository();
    private final ManageCareUnit manageCareUnit = new ManageCareUnit(repository);

    @Test
    void createsAnActiveCareUnitWithTariff() {
        UUID id = manageCareUnit.create(command("Medicina General", 1500));

        assertThat(saved(id)).isEqualTo(new CareUnit(
                id, "Medicina General", "Consulta", "MEDICAL", true, Optional.of(new ServiceTariff(1500, "USD"))));
    }

    @Test
    void createsAnActiveCareUnitWithoutTariff() {
        UUID id = manageCareUnit.create(command("Medicina General"));

        assertThat(saved(id)).isEqualTo(new CareUnit(id, "Medicina General", "Consulta", "MEDICAL", true));
    }

    @Test
    void updatesEveryDetail() {
        UUID id = manageCareUnit.create(command("Medicina General"));

        manageCareUnit.update(id, new CareUnitCommand("Odontología", "Consulta dental", "DENTAL", Optional.empty()));

        assertThat(saved(id)).isEqualTo(new CareUnit(id, "Odontología", "Consulta dental", "DENTAL", true));
    }

    @Test
    void updateSetsChangesAndRemovesTheTariff() {
        UUID id = manageCareUnit.create(command("Medicina General"));

        manageCareUnit.update(id, command("Medicina General", 1500));
        assertThat(saved(id).tariff()).contains(new ServiceTariff(1500, "USD"));

        manageCareUnit.update(id, command("Medicina General", 2500));
        assertThat(saved(id).tariff()).contains(new ServiceTariff(2500, "USD"));

        manageCareUnit.update(id, command("Medicina General"));
        assertThat(saved(id).tariff()).isEmpty();
    }

    @Test
    void deactivationKeepsTheDataAndCanBeRepeated() {
        UUID id = manageCareUnit.create(command("Medicina General", 1500));
        CareUnit before = saved(id);

        manageCareUnit.deactivate(id);
        manageCareUnit.deactivate(id);

        assertThat(saved(id)).isEqualTo(before.deactivate());
    }

    @Test
    void updatingAnInactiveCareUnitDoesNotReactivateIt() {
        UUID id = manageCareUnit.create(command("Medicina General"));
        manageCareUnit.deactivate(id);

        manageCareUnit.update(id, command("Medicina General", 1500));

        assertThat(saved(id).active()).isFalse();
    }

    @Test
    void activationRestoresTheUnitAndCanBeRepeated() {
        UUID id = manageCareUnit.create(command("Medicina General", 1500));
        CareUnit before = saved(id);
        manageCareUnit.deactivate(id);

        manageCareUnit.activate(id);
        manageCareUnit.activate(id);

        assertThat(saved(id)).isEqualTo(before);
    }

    @Test
    void changeKeepsEveryValueThatIsNotGiven() {
        UUID id = manageCareUnit.create(command("Medicina General", 1500));
        CareUnit before = saved(id);

        manageCareUnit.change(id, new CareUnitChanges(null, null, null, null, null));
        assertThat(saved(id)).isEqualTo(before);

        manageCareUnit.change(id, new CareUnitChanges(
                "Odontología", null, null, false, new CareUnitChanges.TariffChange(Optional.empty())));
        assertThat(saved(id)).isEqualTo(new CareUnit(id, "Odontología", "Consulta", "MEDICAL", false));

        manageCareUnit.change(id, new CareUnitChanges(null, null, null, true, null));
        assertThat(saved(id).active()).isTrue();
    }

    @Test
    void unknownCareUnitIsNotFound() {
        assertThatThrownBy(() -> manageCareUnit.activate(UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> manageCareUnit.change(
                        UUID.randomUUID(), new CareUnitChanges(null, null, null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> manageCareUnit.update(UUID.randomUUID(), command("Medicina General")))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> manageCareUnit.deactivate(UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void repeatedNameIsRejected() {
        manageCareUnit.create(command("Medicina General"));
        UUID dental = manageCareUnit.create(command("Odontología"));

        assertThatThrownBy(() -> manageCareUnit.create(command("Medicina General")))
                .isInstanceOf(DuplicateCareUnitNameException.class)
                .hasMessage("A care unit named 'Medicina General' already exists");
        assertThatThrownBy(() -> manageCareUnit.update(dental, command("Medicina General")))
                .isInstanceOf(DuplicateCareUnitNameException.class);
        assertThat(saved(dental).name()).isEqualTo("Odontología");
    }

    static Stream<CareUnitCommand> invalidCommands() {
        return Stream.of(
                new CareUnitCommand(" ", "Consulta", "MEDICAL", Optional.empty()),
                new CareUnitCommand("Psicología", "Consulta", "", Optional.empty()),
                command("Psicología", 0),
                command("Psicología", -1),
                new CareUnitCommand("Psicología", "Consulta", "MEDICAL", Optional.of(new ConfiguredTariff(1500, "EUR"))));
    }

    @ParameterizedTest
    @MethodSource("invalidCommands")
    void invalidDataIsRejectedAndNothingIsSaved(CareUnitCommand invalid) {
        UUID id = manageCareUnit.create(command("Medicina General", 1500));
        CareUnit before = saved(id);

        assertThatThrownBy(() -> manageCareUnit.create(invalid)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> manageCareUnit.update(id, invalid)).isInstanceOf(IllegalArgumentException.class);

        assertThat(repository.findActiveCareUnits()).containsExactly(before);
    }

    private CareUnit saved(UUID id) {
        return repository.findCareUnitById(id).orElseThrow();
    }

    private static CareUnitCommand command(String name) {
        return new CareUnitCommand(name, "Consulta", "MEDICAL", Optional.empty());
    }

    private static CareUnitCommand command(String name, long amountMinor) {
        return new CareUnitCommand(
                name, "Consulta", "MEDICAL", Optional.of(new ConfiguredTariff(amountMinor, "USD")));
    }
}
