package ec.edu.uce.hospitaldia.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class VerifiedEmailTests {

    @Test
    void verifiedEmailIsTrimmedAndLowerCased() {
        assertThat(VerifiedEmail.from("  Sofia.Student@UCE-Demo.test ", true))
                .get()
                .extracting(VerifiedEmail::value)
                .isEqualTo("sofia.student@uce-demo.test");
    }

    @Test
    void unverifiedEmailIsRefused() {
        assertThat(VerifiedEmail.from("sofia.student@uce-demo.test", false)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void missingOrBlankEmailIsRefusedEvenWhenMarkedVerified(String email) {
        assertThat(VerifiedEmail.from(email, true)).isEmpty();
    }

    @Test
    void emailsThatDifferOnlyInCaseAreEqual() {
        assertThat(VerifiedEmail.from("Ana@Uce-Demo.test", true))
                .isEqualTo(VerifiedEmail.from("ana@uce-demo.test", true));
    }
}
