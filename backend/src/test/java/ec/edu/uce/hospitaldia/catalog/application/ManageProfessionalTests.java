package ec.edu.uce.hospitaldia.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.InvalidCatalogDataException;
import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ManageProfessionalTests {

    private final InMemoryCatalogRepository repository = new InMemoryCatalogRepository();
    private final ManageProfessional manageProfessional = new ManageProfessional(repository);

    private final CareUnit generalMedicine = repository.add(unit("Medicina General", true));
    private final CareUnit dentistry = repository.add(unit("Odontología", true));
    private final CareUnit closedUnit = repository.add(unit("Pediatría", false));

    @Test
    void createsAnActiveProfessional() {
        UUID userId = UUID.randomUUID();

        UUID id = manageProfessional.create(new NewProfessional(userId, generalMedicine.id(), "Dra. Ana Torres"));

        assertThat(saved(id)).isEqualTo(new Professional(id, userId, generalMedicine.id(), "Dra. Ana Torres", true));
    }

    @Test
    void createRejectsACareUnitThatIsInactiveOrMissing() {
        assertThatThrownBy(() -> create(closedUnit.id()))
                .isInstanceOf(CareUnitNotAssignableException.class)
                .hasMessage("Care unit " + closedUnit.id() + " does not exist or is inactive");
        assertThatThrownBy(() -> create(UUID.randomUUID())).isInstanceOf(CareUnitNotAssignableException.class);

        assertThat(repository.countProfessionals()).isZero();
    }

    @Test
    void createRejectsAUserAlreadyLinkedToAnotherProfessional() {
        UUID userId = UUID.randomUUID();
        manageProfessional.create(new NewProfessional(userId, generalMedicine.id(), "Dra. Ana Torres"));

        assertThatThrownBy(() ->
                        manageProfessional.create(new NewProfessional(userId, dentistry.id(), "Dr. Luis Vera")))
                .isInstanceOf(ProfessionalUserTakenException.class);

        assertThat(repository.countProfessionals()).isEqualTo(1);
    }

    @Test
    void changeKeepsTheValuesThatAreNotSent() {
        UUID id = create(generalMedicine.id());

        manageProfessional.change(id, new ProfessionalChanges(null, "Dra. Ana Torres Vega", null));

        assertThat(saved(id).displayName()).isEqualTo("Dra. Ana Torres Vega");
        assertThat(saved(id).careUnitId()).isEqualTo(generalMedicine.id());
        assertThat(saved(id).active()).isTrue();
    }

    @Test
    void changeMovesTheProfessionalToAnotherActiveCareUnit() {
        UUID id = create(generalMedicine.id());

        manageProfessional.change(id, new ProfessionalChanges(dentistry.id(), null, null));

        assertThat(saved(id).careUnitId()).isEqualTo(dentistry.id());
    }

    @Test
    void changeRejectsAnInactiveCareUnitAndSavesNothing() {
        UUID id = create(generalMedicine.id());
        Professional before = saved(id);

        assertThatThrownBy(() -> manageProfessional.change(id, new ProfessionalChanges(closedUnit.id(), "Otro", false)))
                .isInstanceOf(CareUnitNotAssignableException.class);

        assertThat(saved(id)).isEqualTo(before);
    }

    @Test
    void aProfessionalOfACareUnitClosedLaterCanStillBeRenamed() {
        UUID id = create(generalMedicine.id());
        repository.deactivateCareUnit(generalMedicine.id());

        manageProfessional.change(id, new ProfessionalChanges(generalMedicine.id(), "Dra. Ana Torres Vega", null));

        assertThat(saved(id).displayName()).isEqualTo("Dra. Ana Torres Vega");
    }

    @Test
    void deactivationKeepsTheDataAndActivationRestoresIt() {
        UUID id = create(generalMedicine.id());
        Professional before = saved(id);

        manageProfessional.change(id, new ProfessionalChanges(null, null, false));
        assertThat(saved(id)).isEqualTo(before.deactivate());

        manageProfessional.change(id, new ProfessionalChanges(null, null, true));
        assertThat(saved(id)).isEqualTo(before);
    }

    @Test
    void anInvalidDisplayNameIsRejectedBeforeAnythingIsSaved() {
        UUID id = create(generalMedicine.id());
        Professional before = saved(id);

        assertThatThrownBy(() -> manageProfessional.change(id, new ProfessionalChanges(dentistry.id(), " ", false)))
                .isInstanceOf(InvalidCatalogDataException.class);

        assertThat(saved(id)).isEqualTo(before);
    }

    @Test
    void changingAMissingProfessionalIsNotFound() {
        UUID missing = UUID.randomUUID();

        assertThatThrownBy(() -> manageProfessional.change(missing, new ProfessionalChanges(null, null, false)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Professional " + missing + " not found");
    }

    private UUID create(UUID careUnitId) {
        return manageProfessional.create(new NewProfessional(UUID.randomUUID(), careUnitId, "Dra. Ana Torres"));
    }

    private Professional saved(UUID professionalId) {
        return repository.findProfessionalById(professionalId).orElseThrow();
    }

    private static CareUnit unit(String name, boolean active) {
        return new CareUnit(UUID.randomUUID(), name, "", "MEDICAL", active);
    }
}
