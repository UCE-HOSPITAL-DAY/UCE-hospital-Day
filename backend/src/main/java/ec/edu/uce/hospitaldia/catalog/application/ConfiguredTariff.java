package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.ServiceTariff;

/**
 * Public view of the tariff configured for a care unit (BR-34), so that other contexts do not depend
 * on the Catalog domain. {@link ManageCareUnit} validates the values when it receives them.
 *
 * @param amountMinor amount in minor units (cents), for example {@code 1500} for 15.00 USD
 * @param currency ISO 4217 currency code, for example {@code USD}
 */
public record ConfiguredTariff(long amountMinor, String currency) {

    static ConfiguredTariff from(ServiceTariff tariff) {
        return new ConfiguredTariff(tariff.amountMinor(), tariff.currency());
    }

    ServiceTariff toDomain() {
        return new ServiceTariff(amountMinor, currency);
    }
}
