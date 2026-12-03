package ec.edu.uce.hospitaldia.backend;

import static org.junit.jupiter.api.Assertions.fail;

import org.junit.jupiter.api.Test;

class SyntheticFailureTest {

    @Test
    void failsOnPurpose() {
        fail("Synthetic failure to verify that the CI job fails (DP-35)");
    }
}