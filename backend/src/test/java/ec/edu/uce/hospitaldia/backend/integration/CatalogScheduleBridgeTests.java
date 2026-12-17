package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.catalog.application.CatalogQueries;
import ec.edu.uce.hospitaldia.catalog.application.WeeklyScheduleEntry;
import ec.edu.uce.hospitaldia.scheduling.domain.WorkingHours;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CatalogScheduleBridgeTests {

    @Test
    void translatesCatalogScheduleEntriesIntoSchedulingWorkingHours() {
        UUID professionalId = UUID.randomUUID();
        CatalogQueries catalogQueries = mock(CatalogQueries.class);
        when(catalogQueries.weeklyScheduleOf(professionalId)).thenReturn(
                List.of(new WeeklyScheduleEntry(DayOfWeek.TUESDAY, LocalTime.of(12, 0), LocalTime.of(16, 0))));

        assertThat(new CatalogScheduleBridge(catalogQueries).weeklyScheduleOf(professionalId))
                .containsExactly(new WorkingHours(DayOfWeek.TUESDAY, LocalTime.of(12, 0), LocalTime.of(16, 0)));
    }
}