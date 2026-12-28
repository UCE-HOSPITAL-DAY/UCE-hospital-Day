package ec.edu.uce.hospitaldia.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ServiceTariffTests {

    @ParameterizedTest
    @ValueSource(longs = {1, 1500})
    void positiveAmountInUsdIsAccepted(long amountMinor) {
        ServiceTariff tariff = new ServiceTariff(amountMinor, "USD");

        assertThat(tariff.amountMinor()).isEqualTo(amountMinor);
        assertThat(tariff.currency()).isEqualTo("USD");
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void zeroOrNegativeAmountIsRejected(long amountMinor) {
        assertThatThrownBy(() -> new ServiceTariff(amountMinor, "USD"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("amountMinor must be greater than zero");
    }

    @ParameterizedTest
    @ValueSource(strings = {"EUR", "usd", "US", "USDX", ""})
    void currencyOtherThanUsdIsRejected(String currency) {
        assertThatThrownBy(() -> new ServiceTariff(1500, currency))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("currency must be USD");
    }

    @Test
    void missingCurrencyIsRejected() {
        assertThatThrownBy(() -> new ServiceTariff(1500, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("currency must not be null");
    }
}
