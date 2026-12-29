package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.ConfiguredTariff;
import ec.edu.uce.hospitaldia.catalog.domain.InvalidCatalogDataException;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * Tariff sent by the administrator. The amount is read as a decimal so that a fraction of a cent is
 * rejected instead of being silently truncated.
 */
public record TariffRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, implementation = Long.class, minimum = "1",
                example = "1500", description = "Amount in minor units (cents), for example 1500 for 15.00 USD")
                @JsonDeserialize(using = JsonNumberDeserializer.class)
                BigDecimal amountMinor,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = "USD") String currency) {

    ConfiguredTariff toTariff() {
        if (amountMinor == null || currency == null) {
            throw new InvalidCatalogDataException("tariff requires both amountMinor and currency");
        }
        try {
            return new ConfiguredTariff(amountMinor.longValueExact(), currency);
        } catch (ArithmeticException notALong) {
            throw new InvalidCatalogDataException("amountMinor must be a whole number of cents");
        }
    }
}
