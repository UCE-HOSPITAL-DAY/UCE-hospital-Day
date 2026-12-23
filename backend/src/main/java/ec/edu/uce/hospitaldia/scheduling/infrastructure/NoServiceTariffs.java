package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import ec.edu.uce.hospitaldia.scheduling.application.ServiceTariffQuery;
import ec.edu.uce.hospitaldia.scheduling.domain.PriceSnapshot;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Temporary adapter (DP-140): no service has a tariff until Catalog publishes them (N15), which will
 * replace this class. Until then every paid booking is rejected instead of using a made-up amount.
 */
@Component
class NoServiceTariffs implements ServiceTariffQuery {

    @Override
    public Optional<PriceSnapshot> tariffOf(UUID careUnitId) {
        return Optional.empty();
    }
}
