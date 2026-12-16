/******************************************************************************
 * Product: ADempiere ERP & CRM Smart Business Solution                       *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 *****************************************************************************/
package org.compiere.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.Optional;
import java.util.Properties;

import org.adempiere.core.domains.models.X_C_ProjectProgress;
import org.compiere.util.DB;
import org.compiere.util.Env;
import org.compiere.util.TimeUtil;

/**
 * 	Project Progress history.
 * 	Insert-only snapshot of the project totals and of the progress percentages against planned.
 * 	A new record is added only when the progress percentage of the project header changes.
 */
public class MProjectProgress extends X_C_ProjectProgress {

	private static final long serialVersionUID = 20261209L;

	private static final BigDecimal HUNDRED = Env.ONEHUNDRED;
	private static final int PERCENT_SCALE = 2;

	public MProjectProgress(Properties ctx, int C_ProjectProgress_ID, String trxName) {
		super(ctx, C_ProjectProgress_ID, trxName);
	}

	public MProjectProgress(Properties ctx, ResultSet rs, String trxName) {
		super(ctx, rs, trxName);
	}

	/**
	 * 	Get the last progress record of a project
	 *	@param ctx context
	 *	@param projectId project
	 *	@param trxName transaction
	 *	@return last record or null
	 */
	public static MProjectProgress getLast(Properties ctx, int projectId, String trxName) {
		return new Query(ctx, Table_Name, COLUMNNAME_C_Project_ID + "=?", trxName)
			.setParameters(projectId)
			.setOrderBy(COLUMNNAME_Created + " DESC, " + COLUMNNAME_C_ProjectProgress_ID + " DESC")
			.first();
	}

	/**
	 * 	Get the last progress record of a project up to a date
	 *	@param ctx context
	 *	@param projectId project
	 *	@param date date
	 *	@param trxName transaction
	 *	@return last record or null
	 */
	public static MProjectProgress getLast(Properties ctx, int projectId, Timestamp date, String trxName) {
		//	Records created up to the end of that day
		return new Query(ctx, Table_Name, COLUMNNAME_C_Project_ID + "=? AND " + COLUMNNAME_Created + "<?", trxName)
			.setParameters(projectId, TimeUtil.addDays(TimeUtil.getDay(date), 1))
			.setOrderBy(COLUMNNAME_Created + " DESC, " + COLUMNNAME_C_ProjectProgress_ID + " DESC")
			.first();
	}

	/**
	 * 	Create a progress record when the progress percentage of the project header changes.
	 * 	For a calculated progress type the header percentage is updated first with the calculated value;
	 * 	for the manual type the header percentage is the one entered by the user.
	 *	@param project project (must be read from the database)
	 *	@return the new record, or null when the progress percentage did not change
	 */
	public static MProjectProgress createIfChanged(MProject project) {
		if (project == null || project.get_ID() <= 0)
			return null;
		BigDecimal progressPercent = getProgressPercent(project);
		//	Keep the header in line with the calculated progress (the update is done by SQL: no model events)
		if (progressPercent.compareTo(project.getProgressPercent()) != 0)
			DB.executeUpdateEx("UPDATE C_Project SET ProgressPercent=? WHERE C_Project_ID=?",
				new Object[] {progressPercent, project.getC_Project_ID()}, project.get_TrxName());
		MProjectProgress last = getLast(project.getCtx(), project.getC_Project_ID(), project.get_TrxName());
		BigDecimal lastProgressPercent = last == null ? Env.ZERO : last.getProgressPercent();
		if (progressPercent.compareTo(lastProgressPercent) == 0)
			return null;
		MProjectProgress progress = new MProjectProgress(project.getCtx(), 0, project.get_TrxName());
		progress.setAD_Org_ID(project.getAD_Org_ID());
		progress.setValuesFrom(project);
		progress.setProgressPercent(progressPercent);
		progress.setDiffFrom(last);
		progress.saveEx();
		return progress;
	}

	/**
	 * 	Progress percentage that the project header must have for its progress type:
	 * 	the one entered by the user for the manual type, Shipped Amount / Ordered Amount for Delivered Amount.
	 *	@param project project with its current values
	 *	@return progress percentage 0..100
	 */
	public static BigDecimal getProgressPercent(MProject project) {
		if (MProject.PROGRESSTYPE_Manual.equals(project.getProgressType()))
			return clamp(project.getProgressPercent());
		return getCalculatedProgressPercent(project);
	}

	/**
	 * 	Calculated progress percentage of the project: Shipped Amount / Ordered Amount
	 *	@param project project with its current values
	 *	@return progress percentage 0..100
	 */
	public static BigDecimal getCalculatedProgressPercent(MProject project) {
		return clamp(percent(project.getShippedAmt(), project.getOrderedAmt()));
	}

	/**
	 * 	Copy totals from the project and calculate the percentages
	 *	@param project project
	 */
	private void setValuesFrom(MProject project) {
		setC_Project_ID(project.getC_Project_ID());
		setC_Currency_ID(project.getC_Currency_ID());
		setC_BPartner_ID(project.getC_BPartner_ID());
		setC_ProjectType_ID(project.get_ValueAsInt(MProject.COLUMNNAME_C_ProjectType_ID));
		setSalesRep_ID(project.getSalesRep_ID());
		setProgressType(project.getProgressType());
		//	Totals
		setPlannedQty(project.getPlannedQty());
		setPlannedAmt(project.getPlannedAmt());
		setPlannedMarginAmt(project.getPlannedMarginAmt());
		setCommittedQty(project.getCommittedQty());
		setCommittedAmt(project.getCommittedAmt());
		setQtyOrdered(project.getQtyOrdered());
		setOrderedAmt(project.getOrderedAmt());
		setQtyDelivered(project.getQtyDelivered());
		setDeliveredAmt(project.getDeliveredAmt());
		setShippedQty(project.getShippedQty());
		setShippedAmt(project.getShippedAmt());
		setInvoicedQty(project.getInvoicedQty());
		setInvoicedAmt(project.getInvoicedAmt());
		setCostPlannedAmt(project.getCostPlannedAmt());
		setCostOrderedQty(project.getCostOrderedQty());
		setCostOrderedAmt(project.getCostOrderedAmt());
		setCostReceivedQty(project.getCostReceivedQty());
		setCostReceivedAmt(project.getCostReceivedAmt());
		setCostInvoicedQty(project.getCostInvoicedQty());
		setCostInvoicedAmt(project.getCostInvoicedAmt());
		setCostConsumedQty(project.getCostConsumedQty());
		setCostConsumedAmt(project.getCostConsumedAmt());
		setProfitPlannedAmt(project.getProfitPlannedAmt());
		setProfitRealizedAmt(project.getProfitRealizedAmt());
		setProjectBalanceAmt(project.getProjectBalanceAmt());
		//	Percentages against planned
		setPlannedOrderedQtyPct(percent(getQtyOrdered(), getPlannedQty()));
		setPlannedDeliveredQtyPct(percent(getQtyDelivered(), getPlannedQty()));
		setPlannedShippedQtyPct(percent(getShippedQty(), getPlannedQty()));
		setPlannedInvoicedQtyPct(percent(getInvoicedQty(), getPlannedQty()));
		setPlannedReceivedQtyPct(percent(getCostReceivedQty(), getPlannedQty()));
		setPlannedOrderedAmtPct(percent(getOrderedAmt(), getPlannedAmt()));
		setPlannedDeliveredAmtPct(percent(getDeliveredAmt(), getPlannedAmt()));
		setPlannedShippedAmtPct(percent(getShippedAmt(), getPlannedAmt()));
		setPlannedInvoicedAmtPct(percent(getInvoicedAmt(), getPlannedAmt()));
		setPlannedCostReceivedAmtPct(percent(getCostReceivedAmt(), getCostPlannedAmt()));
		setPlannedCostInvoicedAmtPct(percent(getCostInvoicedAmt(), getCostPlannedAmt()));
		//	Progress
		setProgressPercent(getProgressPercent(project));
	}

	/**
	 * 	Set the difference of each percentage against the previous record.
	 * 	In the first record the difference is the percentage itself.
	 *	@param previous previous record or null
	 */
	private void setDiffFrom(MProjectProgress previous) {
		for (String[] pair : PERCENT_DIFF_COLUMNS) {
			BigDecimal value = Optional.ofNullable((BigDecimal) get_Value(pair[0])).orElse(Env.ZERO);
			BigDecimal previousValue = previous == null ? Env.ZERO
				: Optional.ofNullable((BigDecimal) previous.get_Value(pair[0])).orElse(Env.ZERO);
			set_ValueNoCheck(pair[1], value.subtract(previousValue));
		}
	}

	/**
	 * 	100 x value / base; 0 when base is 0
	 */
	private static BigDecimal percent(BigDecimal value, BigDecimal base) {
		if (value == null || base == null || base.signum() == 0)
			return Env.ZERO;
		return value.multiply(HUNDRED).divide(base, PERCENT_SCALE, RoundingMode.HALF_UP);
	}

	/**
	 * 	Limit a percentage to 0..100
	 */
	private static BigDecimal clamp(BigDecimal percent) {
		if (percent == null || percent.signum() < 0)
			return Env.ZERO;
		if (percent.compareTo(HUNDRED) > 0)
			return HUNDRED;
		return percent.setScale(PERCENT_SCALE, RoundingMode.HALF_UP);
	}

	/**	Percentage column and its difference column	*/
	private static final String[][] PERCENT_DIFF_COLUMNS = new String[][] {
		{COLUMNNAME_ProgressPercent, COLUMNNAME_ProgressPercentDiff},
		{COLUMNNAME_PlannedOrderedQtyPct, COLUMNNAME_PlannedOrderedQtyPctDiff},
		{COLUMNNAME_PlannedDeliveredQtyPct, COLUMNNAME_PlannedDeliveredQtyPctDiff},
		{COLUMNNAME_PlannedShippedQtyPct, COLUMNNAME_PlannedShippedQtyPctDiff},
		{COLUMNNAME_PlannedInvoicedQtyPct, COLUMNNAME_PlannedInvoicedQtyPctDiff},
		{COLUMNNAME_PlannedReceivedQtyPct, COLUMNNAME_PlannedReceivedQtyPctDiff},
		{COLUMNNAME_PlannedOrderedAmtPct, COLUMNNAME_PlannedOrderedAmtPctDiff},
		{COLUMNNAME_PlannedDeliveredAmtPct, COLUMNNAME_PlannedDeliveredAmtPctDiff},
		{COLUMNNAME_PlannedShippedAmtPct, COLUMNNAME_PlannedShippedAmtPctDiff},
		{COLUMNNAME_PlannedInvoicedAmtPct, COLUMNNAME_PlannedInvoicedAmtPctDiff},
		{COLUMNNAME_PlannedCostReceivedAmtPct, COLUMNNAME_PlannedCostReceivedAmtPctDiff},
		{COLUMNNAME_PlannedCostInvoicedAmtPct, COLUMNNAME_PlannedCostInvoicedAmtPctDiff},
	};
}
