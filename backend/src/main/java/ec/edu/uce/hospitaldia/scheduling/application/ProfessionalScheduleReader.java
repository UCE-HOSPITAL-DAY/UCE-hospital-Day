package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.WorkingHours;
import java.util.List;
import java.util.UUID;

/** Output port: the weekly working hours of a professional, read from the healthcare catalog. */
public interface ProfessionalScheduleReader {

    /**
     * Returns the weekly working hours, or an empty list when the professional or the care unit is
     * inactive (BR-09).
     *
     * @throws ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException when the professional
     *     does not exist
     */
    List<WorkingHours> weeklyScheduleOf(UUID professionalId);
}