package org.compiere.model;

import org.adempiere.core.domains.models.X_S_ServicePlan;
import org.adempiere.core.domains.models.X_S_ServiceSchedule;
import org.adempiere.exceptions.AdempiereException;
import org.compiere.util.DisplayType;
import org.compiere.util.Msg;
import org.compiere.util.TimeUtil;
import org.eevolution.hr.model.MHREmployee;
import org.eevolution.hr.model.MHREmployeeType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.text.MessageFormat;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;

/**
 *    @author Gabriel Escalona
 */
public class MServiceSchedule extends X_S_ServiceSchedule {

public static int DAY_OF_WEEK_REFERENCE = 167;
    public MServiceSchedule(Properties ctx, int X_S_ServiceSchedule, String trxName) {
        super(ctx, X_S_ServiceSchedule, trxName);
    }
    public MServiceSchedule(Properties ctx, ResultSet rs, String trxName) {
        super(ctx, rs, trxName);
    }

    private static final long MINUTES_PER_DAY = Duration.ofDays(1).toMinutes();
    private static final long MINUTES_PER_WEEK = MINUTES_PER_DAY * 7;

    private long calculatePlannedMinutes() {
        if (getTimeFrom() == null || getTimeTo() == null) {
            return 0;
        }
        LocalTime from = getTimeFrom().toLocalDateTime().toLocalTime();
        LocalTime to = getTimeTo().toLocalDateTime().toLocalTime();
        long minutes = Duration.between(from, to).toMinutes();
        if (minutes < 0) {
            minutes += MINUTES_PER_DAY;
        }
        return minutes;
    }

    private BigDecimal calculatePlannedHours() {
        return BigDecimal.valueOf(calculatePlannedMinutes()).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }

    private long[] getWeeklyInterval() {
        if (getTimeFrom() == null || getTimeTo() == null || getDayOfWeek() == null) {
            return null;
        }
        int dayIndex;
        try {
            dayIndex = Integer.parseInt(getDayOfWeek().trim()) - 1;
        } catch (NumberFormatException e) {
            return null;
        }
        if (dayIndex < 0 || dayIndex > 6) {
            return null;
        }
        LocalTime from = getTimeFrom().toLocalDateTime().toLocalTime();
        long start = dayIndex * MINUTES_PER_DAY + from.getHour() * 60L + from.getMinute();
        return new long[] {start, start + calculatePlannedMinutes()};
    }

    private boolean overlapsWith(MServiceSchedule other) {
        long[] own = getWeeklyInterval();
        long[] candidate = other.getWeeklyInterval();
        if (own == null || candidate == null) {
            return false;
        }
        for (long shift : new long[] {-MINUTES_PER_WEEK, 0, MINUTES_PER_WEEK}) {
            if (candidate[0] + shift < own[1] && own[0] < candidate[1] + shift) {
                return true;
            }
        }
        return false;
    }

    /**
     * 	Before Save
     *	@param newRecord new
     *	@return true
     */
    @Override
    protected boolean beforeSave (boolean newRecord)
    {
        if (getS_ServicePlan_ID() <= 0) {
            throw new AdempiereException("@S_ServicePlan_ID@ @NotFound@");
        }
        BigDecimal plannedHours = calculatePlannedHours();
        setPlannedHours(plannedHours);
        if (getS_Resource_ID() > 0
                && (newRecord || is_ValueChanged(COLUMNNAME_TimeFrom) || is_ValueChanged(COLUMNNAME_TimeTo) || is_ValueChanged(COLUMNNAME_S_Resource_ID) || is_ValueChanged(COLUMNNAME_DayOfWeek))) {
            String whereClause = "S_Resource_ID = ? AND S_ServiceSchedule_ID <> ?";
            boolean hasOverlap = new Query(getCtx(), Table_Name, whereClause, get_TrxName())
                .setParameters(getS_Resource_ID(), getS_ServiceSchedule_ID())
                .setOnlyActiveRecords(true)
                .<MServiceSchedule>list()
                .stream()
                .anyMatch(this::overlapsWith);
            MResource resource = (MResource) getS_Resource();
            if (hasOverlap) {
                X_S_ServicePlan servicePlan = (X_S_ServicePlan) getS_ServicePlan();
                String servicePlanDescription = servicePlan == null ? "" : servicePlan.getDescription();
                String dayOfWeek = MRefList.getListName(getCtx(), DAY_OF_WEEK_REFERENCE, getDayOfWeek());
                String timeFromFormated = DisplayType.getDateFormat(DisplayType.Time).format(getTimeFrom());
                String timeToFormated = DisplayType.getDateFormat(DisplayType.Time).format(getTimeTo());
                String partnerName= "";
                if (getC_BPartner_ID() > 0) {
                    MBPartner partner = (MBPartner) getC_BPartner();
                    partnerName = partner.getName();
                }
                String message = Msg.parseTranslation(getCtx(), "@WeeklyPlan.Overlap@");
                String errorMessage = MessageFormat.format(message,
                        resource.getName(),
                        dayOfWeek,
                        timeFromFormated,
                        timeToFormated,
                        servicePlanDescription,
                        partnerName
                );
                throw new AdempiereException(errorMessage);
            }
            BigDecimal totalHours = new Query(getCtx(), Table_Name, whereClause, get_TrxName())
                .setParameters(getS_Resource_ID(), getS_ServiceSchedule_ID())
                .setOnlyActiveRecords(true)
                .sum("PlannedHours");
            totalHours = totalHours.add(plannedHours);
            MHREmployee employee = (MHREmployee) resource.getHR_Employee();
            MHREmployeeType employeeType = (MHREmployeeType) employee.getHR_EmployeeType();
            BigDecimal maxWeeklyHours = employeeType.getTotalDailyHours().multiply(BigDecimal.valueOf(5));
            if (totalHours.compareTo(maxWeeklyHours) > 0) {
                String maxHoursFormatted = DisplayType.getNumberFormat(DisplayType.Amount).format(maxWeeklyHours);
                String totalHoursFormatted = DisplayType.getNumberFormat(DisplayType.Amount).format(totalHours);
                String message = Msg.parseTranslation(getCtx(), "@WeeklyPlan.PlannedHoursExceeded@");
                String errorMessage = MessageFormat.format(message,
                        resource.getName(),
                        maxHoursFormatted,
                        totalHoursFormatted
                );
                throw new AdempiereException(errorMessage);
            }

        }
        return super.beforeSave(newRecord);
    }	//	beforeSave

    @Override
    protected boolean afterSave(boolean newRecord, boolean success) {
        if (success && !newRecord) {
            updatePendingAssignments();
        }
        return success;
    }	//	afterSave

    /**
     * The visits of this schedule that are still pending are deleted with it (each employee is told by the
     * assignment). Visits already started, confirmed or changed by hand are kept.
     */
    @Override
    protected boolean beforeDelete() {
        for (MResourceAssignment assignment : getPendingAssignments()) {
            if (!assignment.delete(true)) {
                log.warning("Pending visit not deleted with the schedule: " + assignment);
            }
        }
        return super.beforeDelete();
    }	//	beforeDelete

    /**
     * When the day, time, resource or address of the schedule changes, the pending visits generated from it (from
     * today on) are moved to the new values, so the employee sees the new plan. A visit is only moved while it still
     * follows the previous schedule (same resource, weekday and start time); a visit changed by hand is kept.
     * Each visit is saved as a model, so the assignment notifies the employees. A visit that can not be moved (for
     * example, it would overlap another one) is kept as it was and logged.
     */
    private void updatePendingAssignments() {
        boolean dayChanged = is_ValueChanged(COLUMNNAME_DayOfWeek);
        boolean timeChanged = is_ValueChanged(COLUMNNAME_TimeFrom) || is_ValueChanged(COLUMNNAME_TimeTo);
        boolean resourceChanged = is_ValueChanged(COLUMNNAME_S_Resource_ID);
        boolean addressChanged = is_ValueChanged(COLUMNNAME_C_BPartner_ID)
                || is_ValueChanged(COLUMNNAME_C_BPartner_Location_ID);
        if (!dayChanged && !timeChanged && !resourceChanged && !addressChanged) {
            return;
        }
        int previousDay = parseDayOfWeek(dayChanged ? (String) get_ValueOld(COLUMNNAME_DayOfWeek) : getDayOfWeek());
        int newDay = parseDayOfWeek(getDayOfWeek());
        LocalTime previousTimeFrom = toTime(timeChanged ? (Timestamp) get_ValueOld(COLUMNNAME_TimeFrom) : getTimeFrom());
        int previousResourceId = getEffectiveResourceId(
                resourceChanged ? get_ValueOldAsInt(COLUMNNAME_S_Resource_ID) : getS_Resource_ID());
        int newResourceId = getEffectiveResourceId(getS_Resource_ID());
        LocalTime newTimeFrom = toTime(getTimeFrom());
        LocalTime newTimeTo = toTime(getTimeTo());
        LocalDate today = LocalDate.now();
        for (MResourceAssignment assignment : getPendingAssignments()) {
            LocalDateTime assignFrom = assignment.getAssignDateFrom().toLocalDateTime();
            //	Changed by hand: it no longer follows the previous schedule
            if (assignment.getS_Resource_ID() != previousResourceId
                    || (previousDay > 0 && assignFrom.getDayOfWeek().getValue() != previousDay)
                    || (previousTimeFrom != null
                        && !assignFrom.toLocalTime().truncatedTo(ChronoUnit.MINUTES).equals(previousTimeFrom))) {
                continue;
            }
            if (dayChanged || timeChanged) {
                LocalDate day = assignFrom.toLocalDate();
                if (dayChanged && previousDay > 0 && newDay > 0) {
                    day = day.plusDays(newDay - previousDay);
                }
                if (day.isBefore(today)) {
                    continue;
                }
                LocalDateTime from = day.atTime(newTimeFrom != null ? newTimeFrom : assignFrom.toLocalTime());
                LocalDateTime to;
                if (newTimeTo != null) {
                    to = day.atTime(newTimeTo);
                } else if (assignment.getAssignDateTo() != null) {
                    to = from.plus(Duration.between(assignFrom, assignment.getAssignDateTo().toLocalDateTime()));
                } else {
                    to = from;
                }
                if (!to.isAfter(from)) {
                    to = to.plusDays(1);
                }
                assignment.setAssignDateFrom(Timestamp.valueOf(from));
                assignment.setAssignDateTo(Timestamp.valueOf(to));
                assignment.setQty(getPlannedHours());
            }
            if (resourceChanged && newResourceId > 0) {
                assignment.setS_Resource_ID(newResourceId);
                assignment.setS_Resource_Plan_ID(newResourceId);
            }
            if (addressChanged) {
                if (getC_BPartner_ID() > 0) {
                    assignment.setC_BPartner_ID(getC_BPartner_ID());
                }
                if (getC_BPartner_Location_ID() > 0) {
                    assignment.setC_BPartner_Location_ID(getC_BPartner_Location_ID());
                }
            }
            try {
                assignment.saveEx();
            } catch (Exception e) {
                log.log(Level.WARNING, "Pending visit not updated with the schedule: " + assignment, e);
            }
        }
    }	//	updatePendingAssignments

    /**
     * Visits generated from this schedule that are still pending: from today on, from the plan, planned, not
     * confirmed and not changed by hand.
     * @return assignments
     */
    private List<MResourceAssignment> getPendingAssignments() {
        return new Query(getCtx(), MResourceAssignment.Table_Name,
                MResourceAssignment.COLUMNNAME_S_ServiceSchedule_ID + " = ?"
                + " AND " + MResourceAssignment.COLUMNNAME_AssignmentSourceType + " = ?"
                + " AND " + MResourceAssignment.COLUMNNAME_AssignmentStatus + " = ?"
                + " AND " + MResourceAssignment.COLUMNNAME_IsConfirmed + " = 'N'"
                + " AND COALESCE(" + MResourceAssignment.COLUMNNAME_IsManuallyModified + ", 'N') = 'N'"
                + " AND " + MResourceAssignment.COLUMNNAME_AssignDateFrom + " >= ?",
                get_TrxName())
                .setParameters(
                        getS_ServiceSchedule_ID(),
                        MResourceAssignment.ASSIGNMENTSOURCETYPE_Plan,
                        MResourceAssignment.ASSIGNMENTSTATUS_Planned,
                        TimeUtil.getDay(System.currentTimeMillis()))
                .setOnlyActiveRecords(true)
                .setOrderBy(MResourceAssignment.COLUMNNAME_AssignDateFrom)
                .list();
    }	//	getPendingAssignments

    /**
     * Resource of the visits: the one of the schedule, or the one of its plan (as the visits are generated)
     */
    private int getEffectiveResourceId(int scheduleResourceId) {
        if (scheduleResourceId > 0) {
            return scheduleResourceId;
        }
        X_S_ServicePlan servicePlan = (X_S_ServicePlan) getS_ServicePlan();
        return servicePlan != null ? servicePlan.getS_Resource_ID() : -1;
    }	//	getEffectiveResourceId

    /**
     * ISO day of week (1 = Monday ... 7 = Sunday), as the visits are generated
     */
    private static int parseDayOfWeek(String dayOfWeek) {
        if (dayOfWeek == null || dayOfWeek.trim().isEmpty()) {
            return -1;
        }
        try {
            int day = Integer.parseInt(dayOfWeek.trim());
            return day >= 1 && day <= 7 ? day : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }	//	parseDayOfWeek

    private static LocalTime toTime(Timestamp time) {
        return time == null ? null : time.toLocalDateTime().toLocalTime().truncatedTo(ChronoUnit.MINUTES);
    }	//	toTime

}
