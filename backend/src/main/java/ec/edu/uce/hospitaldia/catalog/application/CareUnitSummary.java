package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import java.util.UUID;

/** Public view of a healthcare unit, shared by REST, GraphQL and other consumers. */
public record CareUnitSummary(UUID id, String name, String description, String type) {

    static CareUnitSummary from(CareUnit unit) {
        return new CareUnitSummary(unit.id(), unit.name(), unit.description(), unit.type());
    }
}
