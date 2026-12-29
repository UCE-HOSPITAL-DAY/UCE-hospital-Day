package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.PriceSnapshot;
import java.util.Optional;
import java.util.UUID;

/** Output port: the uniform tariff of a service (BR-34), configured in Catalog. */
public interface ServiceTariffQuery {

    /**
     * Returns the configured amount and currency, or empty when the care unit has no tariff.
     *
     * @throws ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException when the care unit does not
     *     exist or is inactive
     */
    Optional<PriceSnapshot> tariffOf(UUID careUnitId);
}
