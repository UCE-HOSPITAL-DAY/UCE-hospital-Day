package ec.edu.uce.hospitaldia.scheduling.domain;

import java.math.BigDecimal;
import java.util.Currency;

/**
 * Amount and currency to pay for an appointment, copied when it is booked so that later tariff
 * changes do not alter it.
 *
 * @param amount non-negative amount in major units, for example {@code 15.00}
 * @param currency ISO 4217 currency code in upper case, for example {@code USD}
 */
public record PriceSnapshot(BigDecimal amount, String currency) {

    public PriceSnapshot {
        if (amount == null) {
            throw new InvalidAppointmentException("amount is required for a paid appointment");
        }
        if (amount.signum() < 0) {
            throw new InvalidAppointmentException("amount must not be negative");
        }
        if (currency == null) {
            throw new InvalidAppointmentException("currency is required for a paid appointment");
        }
        if (!isIsoCurrencyCode(currency)) {
            throw new InvalidAppointmentException("currency must be an ISO 4217 code such as USD");
        }
    }

    private static boolean isIsoCurrencyCode(String code) {
        if (!code.matches("[A-Z]{3}")) {
            return false;
        }
        try {
            Currency.getInstance(code);
            return true;
        } catch (IllegalArgumentException unknownCode) {
            return false;
        }
    }
}
