package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.PriceSnapshot;
import java.util.Optional;
import java.util.UUID;

/** Output port: the uniform tariff of a service (BR-34). Catalog tariffs arrive with N15. */
public interface ServiceTariffQuery {

    /** Returns the configured amount and currency, or empty when the care unit has no tariff. */
    Optional<PriceSnapshot> tariffOf(UUID careUnitId);
}
