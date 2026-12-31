package ec.edu.uce.hospitaldia.catalog.infrastructure;

import ec.edu.uce.hospitaldia.catalog.application.CatalogRepository;
import ec.edu.uce.hospitaldia.catalog.application.ClosedDayAlreadyExistsException;
import ec.edu.uce.hospitaldia.catalog.application.DuplicateCareUnitNameException;
import ec.edu.uce.hospitaldia.catalog.application.ProfessionalUserTakenException;
import ec.edu.uce.hospitaldia.catalog.application.WeeklyScheduleEntry;
import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.ClosedDay;
import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import ec.edu.uce.hospitaldia.catalog.domain.ServiceTariff;
import ec.edu.uce.hospitaldia.catalog.domain.WorkingSchedule;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL adapter for {@link CatalogRepository}, backed by the {@code catalog} schema. */
@Repository
class JdbcCatalogRepository implements CatalogRepository {

    private static final String CARE_UNIT_COLUMNS =
            "id, name, description, type, active, demo_tariff_minor, demo_tariff_currency";
    private static final String PROFESSIONAL_COLUMNS = "id, user_id, care_unit_id, display_name, active";

    private static final String FIND_ACTIVE_CARE_UNITS =
            "SELECT " + CARE_UNIT_COLUMNS + " FROM catalog.care_units WHERE active ORDER BY name";

    private static final String FIND_CARE_UNIT_BY_ID =
            "SELECT " + CARE_UNIT_COLUMNS + " FROM catalog.care_units WHERE id = :id";

    private static final String FIND_CARE_UNIT_FOR_UPDATE = FIND_CARE_UNIT_BY_ID + " FOR UPDATE";

    private static final String FIND_CARE_UNITS_PAGE = "SELECT " + CARE_UNIT_COLUMNS
            + " FROM catalog.care_units ORDER BY name LIMIT :limit OFFSET :offset";

    private static final String COUNT_CARE_UNITS = "SELECT count(*) FROM catalog.care_units";

    private static final String INSERT_CARE_UNIT = "INSERT INTO catalog.care_units (" + CARE_UNIT_COLUMNS + ")"
            + " VALUES (:id, :name, :description, :type, :active, :tariffMinor, :tariffCurrency)";

    private static final String UPDATE_CARE_UNIT_DETAILS = "UPDATE catalog.care_units"
            + " SET name = :name, description = :description, type = :type,"
            + " demo_tariff_minor = :tariffMinor, demo_tariff_currency = :tariffCurrency WHERE id = :id";

    private static final String DEACTIVATE_CARE_UNIT =
            "UPDATE catalog.care_units SET active = FALSE WHERE id = :id";

    private static final String ACTIVATE_CARE_UNIT =
            "UPDATE catalog.care_units SET active = TRUE WHERE id = :id";

    private static final String CARE_UNIT_NAME_CONSTRAINT = "uk_care_units_name";

    private static final String FIND_ACTIVE_PROFESSIONALS_BY_CARE_UNIT = "SELECT " + PROFESSIONAL_COLUMNS
            + " FROM catalog.professionals WHERE care_unit_id = :careUnitId AND active ORDER BY display_name";

    private static final String FIND_PROFESSIONAL_BY_ID =
            "SELECT " + PROFESSIONAL_COLUMNS + " FROM catalog.professionals WHERE id = :id";

    private static final String FIND_PROFESSIONAL_BY_USER_ID =
            "SELECT " + PROFESSIONAL_COLUMNS + " FROM catalog.professionals WHERE user_id = :userId";

    private static final String FIND_PROFESSIONAL_FOR_UPDATE = FIND_PROFESSIONAL_BY_ID + " FOR UPDATE";

    // The id breaks ties between equal names, so a professional never appears in two pages.
    private static final String FIND_PROFESSIONALS_PAGE = "SELECT " + PROFESSIONAL_COLUMNS
            + " FROM catalog.professionals ORDER BY display_name, id LIMIT :limit OFFSET :offset";

    private static final String COUNT_PROFESSIONALS = "SELECT count(*) FROM catalog.professionals";

    private static final String INSERT_PROFESSIONAL = "INSERT INTO catalog.professionals ("
            + PROFESSIONAL_COLUMNS + ") VALUES (:id, :userId, :careUnitId, :displayName, :active)";

    private static final String UPDATE_PROFESSIONAL_DETAILS = "UPDATE catalog.professionals"
            + " SET care_unit_id = :careUnitId, display_name = :displayName WHERE id = :id";

    private static final String DEACTIVATE_PROFESSIONAL =
            "UPDATE catalog.professionals SET active = FALSE WHERE id = :id";

    private static final String ACTIVATE_PROFESSIONAL =
            "UPDATE catalog.professionals SET active = TRUE WHERE id = :id";

    private static final String PROFESSIONAL_USER_CONSTRAINT = "uk_professionals_user_id";

    private static final String FIND_WEEKLY_SCHEDULE = "SELECT day_of_week, start_time, end_time"
            + " FROM catalog.working_schedules WHERE professional_id = :professionalId AND active"
            + " ORDER BY day_of_week, start_time";

    private static final String SCHEDULE_COLUMNS = "id, professional_id, day_of_week, start_time, end_time, active";

    private static final String FIND_SCHEDULES_OF_PROFESSIONAL = "SELECT " + SCHEDULE_COLUMNS
            + " FROM catalog.working_schedules WHERE professional_id = :professionalId"
            + " ORDER BY day_of_week, start_time, id";

    private static final String FIND_SCHEDULE_FOR_UPDATE =
            "SELECT " + SCHEDULE_COLUMNS + " FROM catalog.working_schedules WHERE id = :id FOR UPDATE";

    private static final String INSERT_SCHEDULE = "INSERT INTO catalog.working_schedules (" + SCHEDULE_COLUMNS + ")"
            + " VALUES (:id, :professionalId, :day, :start, :end, :active)";

    private static final String UPDATE_SCHEDULE = "UPDATE catalog.working_schedules"
            + " SET day_of_week = :day, start_time = :start, end_time = :end, active = :active WHERE id = :id";

    private static final String FIND_CLOSED_DATES =
            "SELECT closed_date FROM catalog.closed_days WHERE closed_date BETWEEN :from AND :to";

    private static final String FIND_ALL_CLOSED_DAYS =
            "SELECT id, closed_date, description FROM catalog.closed_days ORDER BY closed_date";
    private static final String FIND_CLOSED_DAYS_BETWEEN =
            "SELECT id, closed_date, description FROM catalog.closed_days"
                    + " WHERE closed_date BETWEEN :from AND :to ORDER BY closed_date";

    private static final String FIND_CLOSED_DAY =
            "SELECT id, closed_date, description FROM catalog.closed_days WHERE id = :id";

    private static final String INSERT_CLOSED_DAY =
            "INSERT INTO catalog.closed_days (id, closed_date, description) VALUES (:id, :date, :description)";

    private static final String DELETE_CLOSED_DAY = "DELETE FROM catalog.closed_days WHERE id = :id";

    private final JdbcClient jdbcClient;

    JdbcCatalogRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public List<CareUnit> findActiveCareUnits() {
        return jdbcClient.sql(FIND_ACTIVE_CARE_UNITS).query(JdbcCatalogRepository::mapCareUnit).list();
    }

    @Override
    public Optional<CareUnit> findCareUnitById(UUID careUnitId) {
        return jdbcClient.sql(FIND_CARE_UNIT_BY_ID)
                .param("id", careUnitId)
                .query(JdbcCatalogRepository::mapCareUnit)
                .optional();
    }

    @Override
    public Optional<CareUnit> findCareUnitForUpdate(UUID careUnitId) {
        return jdbcClient.sql(FIND_CARE_UNIT_FOR_UPDATE)
                .param("id", careUnitId)
                .query(JdbcCatalogRepository::mapCareUnit)
                .optional();
    }

    @Override
    public List<CareUnit> findCareUnits(int limit, long offset) {
        return jdbcClient.sql(FIND_CARE_UNITS_PAGE)
                .param("limit", limit)
                .param("offset", offset)
                .query(JdbcCatalogRepository::mapCareUnit)
                .list();
    }

    @Override
    public long countCareUnits() {
        return jdbcClient.sql(COUNT_CARE_UNITS).query(Long.class).single();
    }

    @Override
    public void insertCareUnit(CareUnit careUnit) {
        writeCareUnit(jdbcClient.sql(INSERT_CARE_UNIT).param("active", careUnit.active()), careUnit);
    }

    @Override
    public void updateCareUnitDetails(CareUnit careUnit) {
        writeCareUnit(jdbcClient.sql(UPDATE_CARE_UNIT_DETAILS), careUnit);
    }

    @Override
    public boolean deactivateCareUnit(UUID careUnitId) {
        return jdbcClient.sql(DEACTIVATE_CARE_UNIT).param("id", careUnitId).update() > 0;
    }

    @Override
    public boolean activateCareUnit(UUID careUnitId) {
        return jdbcClient.sql(ACTIVATE_CARE_UNIT).param("id", careUnitId).update() > 0;
    }

    private static void writeCareUnit(JdbcClient.StatementSpec statement, CareUnit careUnit) {
        try {
            statement
                    .param("id", careUnit.id())
                    .param("name", careUnit.name())
                    .param("description", careUnit.description())
                    .param("type", careUnit.type())
                    .param("tariffMinor", careUnit.tariff().map(ServiceTariff::amountMinor).orElse(null), Types.BIGINT)
                    .param("tariffCurrency", careUnit.tariff().map(ServiceTariff::currency).orElse(null), Types.CHAR)
                    .update();
        } catch (DuplicateKeyException duplicate) {
            if (String.valueOf(duplicate.getMostSpecificCause().getMessage()).contains(CARE_UNIT_NAME_CONSTRAINT)) {
                throw new DuplicateCareUnitNameException(careUnit.name(), duplicate);
            }
            throw duplicate;
        }
    }

    @Override
    public List<Professional> findActiveProfessionalsByCareUnit(UUID careUnitId) {
        return jdbcClient.sql(FIND_ACTIVE_PROFESSIONALS_BY_CARE_UNIT)
                .param("careUnitId", careUnitId)
                .query(JdbcCatalogRepository::mapProfessional)
                .list();
                
    }

    @Override
    public Optional<Professional> findProfessionalById(UUID professionalId) {
        return jdbcClient.sql(FIND_PROFESSIONAL_BY_ID)
                .param("id", professionalId)
                .query(JdbcCatalogRepository::mapProfessional)
                .optional();
    }

    @Override
    public Optional<Professional> findProfessionalByUserId(UUID userId) {
        return jdbcClient.sql(FIND_PROFESSIONAL_BY_USER_ID)
                .param("userId", userId)
                .query(JdbcCatalogRepository::mapProfessional)
                .optional();
    }

    @Override
    public Optional<Professional> findProfessionalForUpdate(UUID professionalId) {
        return jdbcClient.sql(FIND_PROFESSIONAL_FOR_UPDATE)
                .param("id", professionalId)
                .query(JdbcCatalogRepository::mapProfessional)
                .optional();
    }

    @Override
    public List<Professional> findProfessionals(int limit, long offset) {
        return jdbcClient.sql(FIND_PROFESSIONALS_PAGE)
                .param("limit", limit)
                .param("offset", offset)
                .query(JdbcCatalogRepository::mapProfessional)
                .list();
    }

    @Override
    public long countProfessionals() {
        return jdbcClient.sql(COUNT_PROFESSIONALS).query(Long.class).single();
    }

    @Override
    public void insertProfessional(Professional professional) {
        try {
            jdbcClient.sql(INSERT_PROFESSIONAL)
                    .param("id", professional.id())
                    .param("userId", professional.userId())
                    .param("careUnitId", professional.careUnitId())
                    .param("displayName", professional.displayName())
                    .param("active", professional.active())
                    .update();
        } catch (DuplicateKeyException duplicate) {
            if (String.valueOf(duplicate.getMostSpecificCause().getMessage()).contains(PROFESSIONAL_USER_CONSTRAINT)) {
                throw new ProfessionalUserTakenException(professional.userId(), duplicate);
            }
            throw duplicate;
        }
    }

    @Override
    public void updateProfessionalDetails(Professional professional) {
        jdbcClient.sql(UPDATE_PROFESSIONAL_DETAILS)
                .param("id", professional.id())
                .param("careUnitId", professional.careUnitId())
                .param("displayName", professional.displayName())
                .update();
    }

    @Override
    public boolean deactivateProfessional(UUID professionalId) {
        return jdbcClient.sql(DEACTIVATE_PROFESSIONAL).param("id", professionalId).update() > 0;
    }

    @Override
    public boolean activateProfessional(UUID professionalId) {
        return jdbcClient.sql(ACTIVATE_PROFESSIONAL).param("id", professionalId).update() > 0;
    }

    @Override
    public List<WeeklyScheduleEntry> findWeeklySchedule(UUID professionalId) {
        return jdbcClient.sql(FIND_WEEKLY_SCHEDULE)
                .param("professionalId", professionalId)
                .query((rs, rowNum) -> new WeeklyScheduleEntry(
                        DayOfWeek.of(rs.getInt("day_of_week")),
                        rs.getObject("start_time", LocalTime.class),
                        rs.getObject("end_time", LocalTime.class)))
                .list();
    }

    @Override
    public List<WorkingSchedule> findSchedulesOfProfessional(UUID professionalId) {
        return jdbcClient.sql(FIND_SCHEDULES_OF_PROFESSIONAL)
                .param("professionalId", professionalId)
                .query(JdbcCatalogRepository::mapSchedule)
                .list();
    }

    @Override
    public Optional<WorkingSchedule> findScheduleForUpdate(UUID scheduleId) {
        return jdbcClient.sql(FIND_SCHEDULE_FOR_UPDATE)
                .param("id", scheduleId)
                .query(JdbcCatalogRepository::mapSchedule)
                .optional();
    }

    @Override
    public void insertSchedule(WorkingSchedule schedule) {
        writeSchedule(jdbcClient.sql(INSERT_SCHEDULE).param("professionalId", schedule.professionalId()), schedule);
    }

    @Override
    public void updateSchedule(WorkingSchedule schedule) {
        writeSchedule(jdbcClient.sql(UPDATE_SCHEDULE), schedule);
    }

    private static void writeSchedule(JdbcClient.StatementSpec statement, WorkingSchedule schedule) {
        statement
                .param("id", schedule.id())
                .param("day", schedule.day().getValue())
                .param("start", schedule.start())
                .param("end", schedule.end())
                .param("active", schedule.active())
                .update();
    }

    private static WorkingSchedule mapSchedule(ResultSet rs, int rowNum) throws SQLException {
        return new WorkingSchedule(
                rs.getObject("id", UUID.class),
                rs.getObject("professional_id", UUID.class),
                DayOfWeek.of(rs.getInt("day_of_week")),
                rs.getObject("start_time", LocalTime.class),
                rs.getObject("end_time", LocalTime.class),
                rs.getBoolean("active"));
    }

    @Override
    public Set<LocalDate> findClosedDates(LocalDate from, LocalDate to) {
        return jdbcClient.sql(FIND_CLOSED_DATES)
                .param("from", from)
                .param("to", to)
                .query((rs, rowNum) -> rs.getObject("closed_date", LocalDate.class))
                .set();
    }

    @Override
    public List<ClosedDay> findAllClosedDays() {
        return jdbcClient.sql(FIND_ALL_CLOSED_DAYS).query(JdbcCatalogRepository::mapClosedDay).list();
    }

    @Override
    public List<ClosedDay> findClosedDaysBetween(LocalDate from, LocalDate to) {
        return jdbcClient.sql(FIND_CLOSED_DAYS_BETWEEN)
                .param("from", from)
                .param("to", to)
                .query(JdbcCatalogRepository::mapClosedDay)
                .list();
    }

    @Override
    public Optional<ClosedDay> findClosedDay(UUID closedDayId) {
        return jdbcClient.sql(FIND_CLOSED_DAY)
                .param("id", closedDayId)
                .query(JdbcCatalogRepository::mapClosedDay)
                .optional();
    }

    @Override
    public void insertClosedDay(ClosedDay closedDay) {
        try {
            jdbcClient.sql(INSERT_CLOSED_DAY)
                    .param("id", closedDay.id())
                    .param("date", closedDay.date())
                    .param("description", closedDay.description())
                    .update();
        } catch (DuplicateKeyException duplicate) {
            // closed_date is the only unique column besides the generated id.
            throw new ClosedDayAlreadyExistsException(closedDay.date(), duplicate);
        }
    }

    @Override
    public void deleteClosedDay(UUID closedDayId) {
        jdbcClient.sql(DELETE_CLOSED_DAY).param("id", closedDayId).update();
    }

    private static ClosedDay mapClosedDay(ResultSet rs, int rowNum) throws SQLException {
        return new ClosedDay(
                rs.getObject("id", UUID.class),
                rs.getObject("closed_date", LocalDate.class),
                rs.getString("description"));
    }

    private static CareUnit mapCareUnit(ResultSet rs, int rowNum) throws SQLException {
        return new CareUnit(
                rs.getObject("id", UUID.class),
                rs.getString("name"),
                rs.getString("description"),
                rs.getString("type"),
                rs.getBoolean("active"),
                mapTariff(rs));
    }

    /** The database keeps both tariff columns filled or both empty; empty means no tariff configured. */
    private static Optional<ServiceTariff> mapTariff(ResultSet rs) throws SQLException {
        Long amountMinor = rs.getObject("demo_tariff_minor", Long.class);
        if (amountMinor == null) {
            return Optional.empty();
        }
        return Optional.of(new ServiceTariff(amountMinor, rs.getString("demo_tariff_currency")));
    }

    private static Professional mapProfessional(ResultSet rs, int rowNum) throws SQLException {
        return new Professional(
                rs.getObject("id", UUID.class),
                rs.getObject("user_id", UUID.class),
                rs.getObject("care_unit_id", UUID.class),
                rs.getString("display_name"),
                rs.getBoolean("active"));
    }
}
