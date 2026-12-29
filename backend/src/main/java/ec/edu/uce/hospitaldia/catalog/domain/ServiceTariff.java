package ec.edu.uce.hospitaldia.catalog.domain;

import java.util.Objects;

/**
 * Uniform synthetic tariff of a {@link CareUnit} (BR-34): every patient who pays is charged the same
 * amount, regardless of age or employment.
 *
 * @param amountMinor amount in minor units (cents), greater than zero, for example {@code 1500} for
 *     15.00 USD
 * @param currency ISO 4217 currency code; only {@code USD} is accepted for now
 */
public record ServiceTariff(long amountMinor, String currency) {

    private static final String SUPPORTED_CURRENCY = "USD";

    public ServiceTariff {
        if (amountMinor <= 0) {
            throw new InvalidCatalogDataException("amountMinor must be greater than zero");
        }
        Objects.requireNonNull(currency, "currency must not be null");
        if (!SUPPORTED_CURRENCY.equals(currency)) {
            throw new InvalidCatalogDataException("currency must be " + SUPPORTED_CURRENCY);
        }
    }
}
