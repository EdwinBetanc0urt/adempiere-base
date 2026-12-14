/******************************************************************************
 * Product: Adempiere ERP & CRM Smart Business Solution                       *
 * Copyright (C) 1999-2006 ComPiere, Inc. All Rights Reserved.                *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program; if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 * For the text or an alternative of this public license, you may reach us    *
 * ComPiere, Inc., 2620 Augustine Dr. #245, Santa Clara, CA 95054, USA        *
 * or via info@compiere.org or http://www.compiere.org/license.html           *
 *****************************************************************************/
package org.compiere.model;

import org.adempiere.core.domains.models.X_S_ResourceAssignment;
import org.adempiere.exceptions.AdempiereException;
import org.compiere.util.DB;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.TimeUtil;
import org.compiere.util.Util;
import org.spin.queue.notification.RecordNotification;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Properties;
import java.util.logging.Level;


/**
 *	Resource Assignment Model
 *	
 *  @author Jorg Janke
 *  @version $Id: MResourceAssignment.java,v 1.2 2006/07/30 00:51:03 jjanke Exp $
 */
public class MResourceAssignment extends X_S_ResourceAssignment
{
	/**
	 * 
	 */
	private static final long serialVersionUID = 3024759545660161137L;

	/**
	 * 	Stnadard Constructor
	 *	@param ctx
	 *	@param S_ResourceAssignment_ID
	 */
	public MResourceAssignment (Properties ctx, int S_ResourceAssignment_ID, String trxName)
	{
		super (ctx, S_ResourceAssignment_ID, trxName);
		//p_info.setUpdateable(true);		//	default table is not updateable
		p_info.setAllColumnUpdateable(true);	//	default table is not updateable
		//	Default values
		if (S_ResourceAssignment_ID == 0)
		{
			setAssignDateFrom(new Timestamp(System.currentTimeMillis()));
			setQty(new BigDecimal(1.0));
			setName(".");
			setIsConfirmed(false);
		}
	}	//	MResourceAssignment

	/**
	 * 	Load Contsructor
	 *	@param ctx context
	 *	@param rs result set
	 */
	public MResourceAssignment (Properties ctx, ResultSet rs, String trxName)
	{
		super(ctx, rs, trxName);
	}	//	MResourceAssignment

	/**
	 * 	Before Save
	 *	@param newRecord new
	 *	@return true
	 */
	@Override
	protected boolean beforeSave (boolean newRecord)
	{
		if (validatesAvailability()
				&& (newRecord || is_ValueChanged(COLUMNNAME_AssignDateFrom) || is_ValueChanged(COLUMNNAME_AssignDateTo) || is_ValueChanged(COLUMNNAME_S_Resource_ID))) {
			String whereClause = " ? < AssignDateTo " +
					" AND ? > AssignDateFrom " +
					" AND S_Resource_ID = ?" +
					" AND S_ResourceAssignment_ID <> ?";
			MResourceAssignment overlappingAssignment = new Query(getCtx(), Table_Name, whereClause, get_TrxName())
				.setParameters(getAssignDateFrom(), getAssignDateTo(), getS_Resource_ID(), getS_ResourceAssignment_ID())
				.setOnlyActiveRecords(true)
				.first();
			if (overlappingAssignment != null) {
				MResource resource = (MResource) getS_Resource();
				String timeFromFormated = DisplayType.getDateFormat(DisplayType.DateTime).format(getAssignDateFrom());
				String timeToFormated = DisplayType.getDateFormat(DisplayType.DateTime).format(getAssignDateTo());
				String message = Msg.parseTranslation(getCtx(), "@Assignment.Overlap@");
				String errorMessage = MessageFormat.format(message,
						resource.getName(),
						timeFromFormated,
						timeToFormated
				);
				throw new AdempiereException(errorMessage);
			}
		}
		return super.beforeSave(newRecord);
	}	//	beforeSave

	/**
	 * 	Does the resource type of this assignment validate availability?
	 * 	Resource types marked as not validating availability (IsValidateAvailability = N)
	 * 	allow overlapping assignments of the same resource (unlimited resources).
	 *	@return true unless the resource type explicitly disables availability validation
	 */
	private boolean validatesAvailability()
	{
		MResource resource = (MResource) getS_Resource();
		if (resource == null || resource.getS_ResourceType_ID() <= 0)
			return true;
		MResourceType resourceType = MResourceType.get(getCtx(), resource.getS_ResourceType_ID());
		return resourceType == null || resourceType.isValidateAvailability();
	}	//	validatesAvailability
	
	
	/**
	 * 	After Save
	 *	@param newRecord new
	 *	@param success success
	 *	@return true
	 */
	protected boolean afterSave (boolean newRecord, boolean success)
	{
		/*
		v_Description := :new.Name;
	IF (:new.Description IS NOT NULL AND LENGTH(:new.Description) > 0) THEN
		v_Description := v_Description || ' (' || :new.Description || ')';			
	END IF;
	
	-- Update Expense Line
	UPDATE S_TimeExpenseLine
	  SET  Description = v_Description,
		Qty = :new.Qty
	WHERE S_ResourceAssignment_ID = :new.S_ResourceAssignment_ID
	  AND (Description <> v_Description OR Qty <> :new.Qty);
	  
	-- Update Order Line
	UPDATE C_OrderLine
	  SET  Description = v_Description,
		QtyOrdered = :new.Qty
	WHERE S_ResourceAssignment_ID = :new.S_ResourceAssignment_ID
	  AND (Description <> v_Description OR QtyOrdered <> :new.Qty);

	-- Update Invoice Line
	UPDATE C_InvoiceLine
	  SET  Description = v_Description,
		QtyInvoiced = :new.Qty
	WHERE S_ResourceAssignment_ID = :new.S_ResourceAssignment_ID
	  AND (Description <> v_Description OR QtyInvoiced <> :new.Qty);
	  */
		if (success) {
			notifyEmployees(newRecord);
		}
		return success;
	}	//	afterSave

	/**
	 * 	Notify the employees about the change of this visit (assignment from a plan or manual, from today on): the
	 * 	new one when it is assigned, the previous one when it is taken away (reassigned or deactivated), and the
	 * 	employee when the date, time or address changes. Changes of status (check-in / check-out), confirmation,
	 * 	quantity or description are not notified.
	 *	@param newRecord new
	 */
	private void notifyEmployees(boolean newRecord) {
		try {
			if (!isVisit()) {
				return;
			}
			if (newRecord) {
				if (isActive()) {
					notifyAssigned();
				}
				return;
			}
			if (is_ValueChanged(COLUMNNAME_IsActive)) {
				if (isActive()) {
					notifyAssigned();
				} else {
					notifyRemoved(getS_Resource_ID(), getAssignDateFrom(), this);
				}
				return;
			}
			if (!isActive()) {
				return;
			}
			if (is_ValueChanged(COLUMNNAME_S_Resource_ID)) {
				Object previousDateFrom = get_ValueOld(COLUMNNAME_AssignDateFrom);
				notifyRemoved(
					get_ValueOldAsInt(COLUMNNAME_S_Resource_ID),
					previousDateFrom instanceof Timestamp ? (Timestamp) previousDateFrom : getAssignDateFrom(),
					this
				);
				notifyAssigned();
				return;
			}
			if (is_ValueChanged(COLUMNNAME_AssignDateFrom)
					|| is_ValueChanged(COLUMNNAME_AssignDateTo)
					|| is_ValueChanged(COLUMNNAME_C_BPartner_ID)
					|| is_ValueChanged(COLUMNNAME_C_BPartner_Location_ID)) {
				notifyChanged();
			}
		} catch (Exception e) {
			log.log(Level.WARNING, "Assignment notification could not be prepared for " + this, e);
		}
	}	//	notifyEmployees

	/**
	 * 	Is it a visit of the planner (from a service plan, manual, substitution or reassignment)? Time sheet and
	 * 	request time entries have no source type and are not notified.
	 *	@return true for planner visits
	 */
	private boolean isVisit() {
		return !Util.isEmpty(getAssignmentSourceType(), true) && getR_Request_ID() <= 0;
	}	//	isVisit

	/**
	 * 	New visit for the employee of the resource: opens the visit.
	 */
	private void notifyAssigned() {
		if (!isUpcoming(getAssignDateFrom())) {
			return;
		}
		notifyEmployee(
			getS_Resource_ID(),
			RecordNotification.getMessage(this, "PlannerPushAssignedTitle"),
			getVisitName() + " · " + formatDate(getAssignDateFrom()),
			this
		);
	}	//	notifyAssigned

	/**
	 * 	The date, time or address of the visit changed: opens the visit.
	 */
	private void notifyChanged() {
		if (!isUpcoming(getAssignDateFrom())) {
			return;
		}
		notifyEmployee(
			getS_Resource_ID(),
			RecordNotification.getMessage(this, "PlannerPushChangedTitle"),
			RecordNotification.getMessage(this, "PlannerPushChangedBody", getVisitName(), formatDate(getAssignDateFrom())),
			this
		);
	}	//	notifyChanged

	/**
	 * 	The visit is no longer of the employee. It never says who got it.
	 *	@param resourceId resource that had the visit
	 *	@param dateFrom date of the visit for that resource
	 *	@param linkedRecord record to open, null when it was deleted
	 */
	private void notifyRemoved(int resourceId, Timestamp dateFrom, PO linkedRecord) {
		if (!isUpcoming(dateFrom)) {
			return;
		}
		notifyEmployee(
			resourceId,
			RecordNotification.getMessage(this, "PlannerPushRemovedTitle"),
			RecordNotification.getMessage(this, "PlannerPushRemovedBody", getVisitName(), formatDate(dateFrom)),
			linkedRecord
		);
	}	//	notifyRemoved

	/**
	 * 	Queue the notification for the user of the resource, unless that user is the one making the change.
	 */
	private void notifyEmployee(int resourceId, String subject, String text, PO linkedRecord) {
		int userId = getEmployeeUserId(getCtx(), resourceId, get_TrxName());
		if (userId <= 0) {
			log.fine("No user linked to S_Resource_ID=" + resourceId + ", assignment notification skipped");
			return;
		}
		if (userId == Env.getAD_User_ID(getCtx())) {
			return;
		}
		RecordNotification.queue(this, Collections.singletonList(userId), subject, text, linkedRecord);
	}	//	notifyEmployee

	/**
	 * 	User of the employee of a resource: the user of the resource, or the user of its employee
	 *	@param ctx context
	 *	@param resourceId S_Resource_ID
	 *	@param trxName transaction
	 *	@return AD_User_ID or -1
	 */
	public static int getEmployeeUserId(Properties ctx, int resourceId, String trxName) {
		if (resourceId <= 0) {
			return -1;
		}
		MResource resource = new MResource(ctx, resourceId, trxName);
		if (resource.getAD_User_ID() > 0) {
			return resource.getAD_User_ID();
		}
		int userId = -1;
		if (resource.getHR_Employee_ID() > 0) {
			userId = DB.getSQLValue(trxName, "SELECT AD_User_ID FROM HR_Employee WHERE HR_Employee_ID = ?",
				resource.getHR_Employee_ID());
		}
		if (userId <= 0) {
			userId = DB.getSQLValue(trxName, "SELECT AD_User_ID FROM HR_Employee "
				+ "WHERE S_Resource_ID = ? AND IsActive = 'Y' AND AD_User_ID > 0 ORDER BY HR_Employee_ID",
				resourceId);
		}
		return userId;
	}	//	getEmployeeUserId

	/**
	 * 	Only visits from today on are notified
	 */
	private static boolean isUpcoming(Timestamp dateFrom) {
		return dateFrom != null && !dateFrom.before(TimeUtil.getDay(System.currentTimeMillis()));
	}	//	isUpcoming

	private String getVisitName() {
		String name = getName();
		if (Util.isEmpty(name, true) || ".".equals(name.trim())) {
			return RecordNotification.getMessage(this, "PlannerPushVisit");
		}
		return name.trim();
	}	//	getVisitName

	private static String formatDate(Timestamp date) {
		return new SimpleDateFormat("dd/MM HH:mm").format(date);
	}	//	formatDate
	
	/**
	 *  String Representation
	 *  @return string
	 */
	public String toString()
	{
		StringBuffer sb = new StringBuffer ("MResourceAssignment[ID=");
		sb.append(get_ID())
			.append(",S_Resource_ID=").append(getS_Resource_ID())
			.append(",From=").append(getAssignDateFrom())
			.append(",To=").append(getAssignDateTo())
			.append(",Qty=").append(getQty())
			.append("]");
		return sb.toString();
	}   //  toString

	/**
	 * 	Before Delete
	 *	@return true if not confirmed
	 */
	protected boolean beforeDelete ()
	{
		//	 allow to delete, when not confirmed
		if (isConfirmed())
			return false;
		//	The employee who had the visit is told it is gone (the record will not exist: no link)
		try {
			if (isVisit() && isActive()) {
				notifyRemoved(getS_Resource_ID(), getAssignDateFrom(), null);
			}
		} catch (Exception e) {
			log.log(Level.WARNING, "Assignment notification could not be prepared for " + this, e);
		}
		return true;
	}	//	beforeDelete
	
}	//	MResourceAssignment
