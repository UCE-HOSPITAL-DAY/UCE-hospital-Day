package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** In-memory fake of {@link CatalogRepository} for the application tests. */
class InMemoryCatalogRepository implements CatalogRepository {

    private final List<CareUnit> careUnits = new ArrayList<>();
    private final List<Professional> professionals = new ArrayList<>();

    CareUnit add(CareUnit careUnit) {
        careUnits.add(careUnit);
        return careUnit;
    }

    Professional add(Professional professional) {
        professionals.add(professional);
        return professional;
    }

    @Override
    public List<CareUnit> findActiveCareUnits() {
        return careUnits.stream().filter(CareUnit::active).sorted(Comparator.comparing(CareUnit::name)).toList();
    }

    @Override
    public Optional<CareUnit> findCareUnitById(UUID careUnitId) {
        return careUnits.stream().filter(unit -> unit.id().equals(careUnitId)).findFirst();
    }

    @Override
    public List<Professional> findActiveProfessionalsByCareUnit(UUID careUnitId) {
        return professionals.stream()
                .filter(professional -> professional.careUnitId().equals(careUnitId) && professional.active())
                .sorted(Comparator.comparing(Professional::displayName))
                .toList();
    }
}
