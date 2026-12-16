/******************************************************************************
 * Product: ADempiere ERP & CRM Smart Business Solution                       *
 * Copyright (C) 2006-2017 ADempiere Foundation, All Rights Reserved.         *
 * This program is free software, you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * or (at your option) any later version.                                     *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY, without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program, if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 * For the text or an alternative of this public license, you may reach us    *
 * or via info@adempiere.net                                                  *
 * or https://github.com/adempiere/adempiere/blob/develop/license.html        *
 *****************************************************************************/
/** Generated Model - DO NOT CHANGE */
package org.adempiere.core.domains.models;

import java.math.BigDecimal;
import java.sql.Timestamp;
import org.compiere.model.MTable;
import org.compiere.util.KeyNamePair;

/** Generated Interface for C_ProjectProgress
 *  @author Adempiere (generated) 
 */
public interface I_C_ProjectProgress 
{

    /** TableName=C_ProjectProgress */
    public static final String Table_Name = "C_ProjectProgress";

    /** AD_Table_ID=2000196 */
    public static final int Table_ID = MTable.getTable_ID(Table_Name);

    KeyNamePair Model = new KeyNamePair(Table_ID, Table_Name);

    /** AccessLevel = 3 - Client - Org 
     */
    BigDecimal accessLevel = BigDecimal.valueOf(3);

    /** Load Meta Data */

    /** Column name AD_Client_ID */
    public static final String COLUMNNAME_AD_Client_ID = "AD_Client_ID";

	/** Get Client.
	  * Client/Tenant for this installation.
	  */
	public int getAD_Client_ID();

    /** Column name AD_Org_ID */
    public static final String COLUMNNAME_AD_Org_ID = "AD_Org_ID";

	/** Set Organization.
	  * Organizational entity within client
	  */
	public void setAD_Org_ID (int AD_Org_ID);

	/** Get Organization.
	  * Organizational entity within client
	  */
	public int getAD_Org_ID();

    /** Column name Created */
    public static final String COLUMNNAME_Created = "Created";

	/** Get Created.
	  * Date this record was created
	  */
	public Timestamp getCreated();

    /** Column name CreatedBy */
    public static final String COLUMNNAME_CreatedBy = "CreatedBy";

	/** Get Created By.
	  * User who created this records
	  */
	public int getCreatedBy();

    /** Column name IsActive */
    public static final String COLUMNNAME_IsActive = "IsActive";

	/** Set Active.
	  * The record is active in the system
	  */
	public void setIsActive (boolean IsActive);

	/** Get Active.
	  * The record is active in the system
	  */
	public boolean isActive();

    /** Column name Updated */
    public static final String COLUMNNAME_Updated = "Updated";

	/** Get Updated.
	  * Date this record was updated
	  */
	public Timestamp getUpdated();

    /** Column name UpdatedBy */
    public static final String COLUMNNAME_UpdatedBy = "UpdatedBy";

	/** Get Updated By.
	  * User who updated this records
	  */
	public int getUpdatedBy();

    /** Column name C_ProjectProgress_ID */
    public static final String COLUMNNAME_C_ProjectProgress_ID = "C_ProjectProgress_ID";

	/** Get Project Progress.
	  */
	public int getC_ProjectProgress_ID();

    /** Column name C_BPartner_ID */
    public static final String COLUMNNAME_C_BPartner_ID = "C_BPartner_ID";

	/** Set Business Partner.
	  * Identifies a Business Partner
	  */
	public void setC_BPartner_ID (int C_BPartner_ID);

	/** Get Business Partner.
	  * Identifies a Business Partner
	  */
	public int getC_BPartner_ID();

    /** Column name C_Currency_ID */
    public static final String COLUMNNAME_C_Currency_ID = "C_Currency_ID";

	/** Set Currency.
	  * The Currency for this record
	  */
	public void setC_Currency_ID (int C_Currency_ID);

	/** Get Currency.
	  * The Currency for this record
	  */
	public int getC_Currency_ID();

    /** Column name C_Project_ID */
    public static final String COLUMNNAME_C_Project_ID = "C_Project_ID";

	/** Set Project.
	  * Financial Project
	  */
	public void setC_Project_ID (int C_Project_ID);

	/** Get Project.
	  * Financial Project
	  */
	public int getC_Project_ID();

    /** Column name C_ProjectType_ID */
    public static final String COLUMNNAME_C_ProjectType_ID = "C_ProjectType_ID";

	/** Set Project Type.
	  * Type of the project
	  */
	public void setC_ProjectType_ID (int C_ProjectType_ID);

	/** Get Project Type.
	  * Type of the project
	  */
	public int getC_ProjectType_ID();

    /** Column name CommittedAmt */
    public static final String COLUMNNAME_CommittedAmt = "CommittedAmt";

	/** Set CommittedAmt.
	  * CommittedAmt
	  */
	public void setCommittedAmt (BigDecimal CommittedAmt);

	/** Get CommittedAmt.
	  * CommittedAmt
	  */
	public BigDecimal getCommittedAmt();

    /** Column name CommittedQty */
    public static final String COLUMNNAME_CommittedQty = "CommittedQty";

	/** Set CommittedQty.
	  * CommittedQty
	  */
	public void setCommittedQty (BigDecimal CommittedQty);

	/** Get CommittedQty.
	  * CommittedQty
	  */
	public BigDecimal getCommittedQty();

    /** Column name CostConsumedAmt */
    public static final String COLUMNNAME_CostConsumedAmt = "CostConsumedAmt";

	/** Set CostConsumedAmt.
	  * CostConsumedAmt
	  */
	public void setCostConsumedAmt (BigDecimal CostConsumedAmt);

	/** Get CostConsumedAmt.
	  * CostConsumedAmt
	  */
	public BigDecimal getCostConsumedAmt();

    /** Column name CostConsumedQty */
    public static final String COLUMNNAME_CostConsumedQty = "CostConsumedQty";

	/** Set CostConsumedQty.
	  * CostConsumedQty
	  */
	public void setCostConsumedQty (BigDecimal CostConsumedQty);

	/** Get CostConsumedQty.
	  * CostConsumedQty
	  */
	public BigDecimal getCostConsumedQty();

    /** Column name CostInvoicedAmt */
    public static final String COLUMNNAME_CostInvoicedAmt = "CostInvoicedAmt";

	/** Set CostInvoicedAmt.
	  * CostInvoicedAmt
	  */
	public void setCostInvoicedAmt (BigDecimal CostInvoicedAmt);

	/** Get CostInvoicedAmt.
	  * CostInvoicedAmt
	  */
	public BigDecimal getCostInvoicedAmt();

    /** Column name CostInvoicedQty */
    public static final String COLUMNNAME_CostInvoicedQty = "CostInvoicedQty";

	/** Set CostInvoicedQty.
	  * CostInvoicedQty
	  */
	public void setCostInvoicedQty (BigDecimal CostInvoicedQty);

	/** Get CostInvoicedQty.
	  * CostInvoicedQty
	  */
	public BigDecimal getCostInvoicedQty();

    /** Column name CostOrderedAmt */
    public static final String COLUMNNAME_CostOrderedAmt = "CostOrderedAmt";

	/** Set CostOrderedAmt.
	  * CostOrderedAmt
	  */
	public void setCostOrderedAmt (BigDecimal CostOrderedAmt);

	/** Get CostOrderedAmt.
	  * CostOrderedAmt
	  */
	public BigDecimal getCostOrderedAmt();

    /** Column name CostOrderedQty */
    public static final String COLUMNNAME_CostOrderedQty = "CostOrderedQty";

	/** Set CostOrderedQty.
	  * CostOrderedQty
	  */
	public void setCostOrderedQty (BigDecimal CostOrderedQty);

	/** Get CostOrderedQty.
	  * CostOrderedQty
	  */
	public BigDecimal getCostOrderedQty();

    /** Column name CostPlannedAmt */
    public static final String COLUMNNAME_CostPlannedAmt = "CostPlannedAmt";

	/** Set CostPlannedAmt.
	  * CostPlannedAmt
	  */
	public void setCostPlannedAmt (BigDecimal CostPlannedAmt);

	/** Get CostPlannedAmt.
	  * CostPlannedAmt
	  */
	public BigDecimal getCostPlannedAmt();

    /** Column name CostReceivedAmt */
    public static final String COLUMNNAME_CostReceivedAmt = "CostReceivedAmt";

	/** Set CostReceivedAmt.
	  * CostReceivedAmt
	  */
	public void setCostReceivedAmt (BigDecimal CostReceivedAmt);

	/** Get CostReceivedAmt.
	  * CostReceivedAmt
	  */
	public BigDecimal getCostReceivedAmt();

    /** Column name CostReceivedQty */
    public static final String COLUMNNAME_CostReceivedQty = "CostReceivedQty";

	/** Set CostReceivedQty.
	  * CostReceivedQty
	  */
	public void setCostReceivedQty (BigDecimal CostReceivedQty);

	/** Get CostReceivedQty.
	  * CostReceivedQty
	  */
	public BigDecimal getCostReceivedQty();

    /** Column name DeliveredAmt */
    public static final String COLUMNNAME_DeliveredAmt = "DeliveredAmt";

	/** Set DeliveredAmt.
	  * DeliveredAmt
	  */
	public void setDeliveredAmt (BigDecimal DeliveredAmt);

	/** Get DeliveredAmt.
	  * DeliveredAmt
	  */
	public BigDecimal getDeliveredAmt();

    /** Column name InvoicedAmt */
    public static final String COLUMNNAME_InvoicedAmt = "InvoicedAmt";

	/** Set InvoicedAmt.
	  * InvoicedAmt
	  */
	public void setInvoicedAmt (BigDecimal InvoicedAmt);

	/** Get InvoicedAmt.
	  * InvoicedAmt
	  */
	public BigDecimal getInvoicedAmt();

    /** Column name InvoicedQty */
    public static final String COLUMNNAME_InvoicedQty = "InvoicedQty";

	/** Set InvoicedQty.
	  * InvoicedQty
	  */
	public void setInvoicedQty (BigDecimal InvoicedQty);

	/** Get InvoicedQty.
	  * InvoicedQty
	  */
	public BigDecimal getInvoicedQty();

    /** Column name OrderedAmt */
    public static final String COLUMNNAME_OrderedAmt = "OrderedAmt";

	/** Set OrderedAmt.
	  * OrderedAmt
	  */
	public void setOrderedAmt (BigDecimal OrderedAmt);

	/** Get OrderedAmt.
	  * OrderedAmt
	  */
	public BigDecimal getOrderedAmt();

    /** Column name PlannedAmt */
    public static final String COLUMNNAME_PlannedAmt = "PlannedAmt";

	/** Set PlannedAmt.
	  * PlannedAmt
	  */
	public void setPlannedAmt (BigDecimal PlannedAmt);

	/** Get PlannedAmt.
	  * PlannedAmt
	  */
	public BigDecimal getPlannedAmt();

    /** Column name PlannedCostInvoicedAmtPct */
    public static final String COLUMNNAME_PlannedCostInvoicedAmtPct = "PlannedCostInvoicedAmtPct";

	/** Set PlannedCostInvoicedAmtPct.
	  * PlannedCostInvoicedAmtPct
	  */
	public void setPlannedCostInvoicedAmtPct (BigDecimal PlannedCostInvoicedAmtPct);

	/** Get PlannedCostInvoicedAmtPct.
	  * PlannedCostInvoicedAmtPct
	  */
	public BigDecimal getPlannedCostInvoicedAmtPct();

    /** Column name PlannedCostInvoicedAmtPctDiff */
    public static final String COLUMNNAME_PlannedCostInvoicedAmtPctDiff = "PlannedCostInvoicedAmtPctDiff";

	/** Set PlannedCostInvoicedAmtPctDiff.
	  * PlannedCostInvoicedAmtPctDiff
	  */
	public void setPlannedCostInvoicedAmtPctDiff (BigDecimal PlannedCostInvoicedAmtPctDiff);

	/** Get PlannedCostInvoicedAmtPctDiff.
	  * PlannedCostInvoicedAmtPctDiff
	  */
	public BigDecimal getPlannedCostInvoicedAmtPctDiff();

    /** Column name PlannedCostReceivedAmtPct */
    public static final String COLUMNNAME_PlannedCostReceivedAmtPct = "PlannedCostReceivedAmtPct";

	/** Set PlannedCostReceivedAmtPct.
	  * PlannedCostReceivedAmtPct
	  */
	public void setPlannedCostReceivedAmtPct (BigDecimal PlannedCostReceivedAmtPct);

	/** Get PlannedCostReceivedAmtPct.
	  * PlannedCostReceivedAmtPct
	  */
	public BigDecimal getPlannedCostReceivedAmtPct();

    /** Column name PlannedCostReceivedAmtPctDiff */
    public static final String COLUMNNAME_PlannedCostReceivedAmtPctDiff = "PlannedCostReceivedAmtPctDiff";

	/** Set PlannedCostReceivedAmtPctDiff.
	  * PlannedCostReceivedAmtPctDiff
	  */
	public void setPlannedCostReceivedAmtPctDiff (BigDecimal PlannedCostReceivedAmtPctDiff);

	/** Get PlannedCostReceivedAmtPctDiff.
	  * PlannedCostReceivedAmtPctDiff
	  */
	public BigDecimal getPlannedCostReceivedAmtPctDiff();

    /** Column name PlannedDeliveredAmtPct */
    public static final String COLUMNNAME_PlannedDeliveredAmtPct = "PlannedDeliveredAmtPct";

	/** Set PlannedDeliveredAmtPct.
	  * PlannedDeliveredAmtPct
	  */
	public void setPlannedDeliveredAmtPct (BigDecimal PlannedDeliveredAmtPct);

	/** Get PlannedDeliveredAmtPct.
	  * PlannedDeliveredAmtPct
	  */
	public BigDecimal getPlannedDeliveredAmtPct();

    /** Column name PlannedDeliveredAmtPctDiff */
    public static final String COLUMNNAME_PlannedDeliveredAmtPctDiff = "PlannedDeliveredAmtPctDiff";

	/** Set PlannedDeliveredAmtPctDiff.
	  * PlannedDeliveredAmtPctDiff
	  */
	public void setPlannedDeliveredAmtPctDiff (BigDecimal PlannedDeliveredAmtPctDiff);

	/** Get PlannedDeliveredAmtPctDiff.
	  * PlannedDeliveredAmtPctDiff
	  */
	public BigDecimal getPlannedDeliveredAmtPctDiff();

    /** Column name PlannedDeliveredQtyPct */
    public static final String COLUMNNAME_PlannedDeliveredQtyPct = "PlannedDeliveredQtyPct";

	/** Set PlannedDeliveredQtyPct.
	  * PlannedDeliveredQtyPct
	  */
	public void setPlannedDeliveredQtyPct (BigDecimal PlannedDeliveredQtyPct);

	/** Get PlannedDeliveredQtyPct.
	  * PlannedDeliveredQtyPct
	  */
	public BigDecimal getPlannedDeliveredQtyPct();

    /** Column name PlannedDeliveredQtyPctDiff */
    public static final String COLUMNNAME_PlannedDeliveredQtyPctDiff = "PlannedDeliveredQtyPctDiff";

	/** Set PlannedDeliveredQtyPctDiff.
	  * PlannedDeliveredQtyPctDiff
	  */
	public void setPlannedDeliveredQtyPctDiff (BigDecimal PlannedDeliveredQtyPctDiff);

	/** Get PlannedDeliveredQtyPctDiff.
	  * PlannedDeliveredQtyPctDiff
	  */
	public BigDecimal getPlannedDeliveredQtyPctDiff();

    /** Column name PlannedInvoicedAmtPct */
    public static final String COLUMNNAME_PlannedInvoicedAmtPct = "PlannedInvoicedAmtPct";

	/** Set PlannedInvoicedAmtPct.
	  * PlannedInvoicedAmtPct
	  */
	public void setPlannedInvoicedAmtPct (BigDecimal PlannedInvoicedAmtPct);

	/** Get PlannedInvoicedAmtPct.
	  * PlannedInvoicedAmtPct
	  */
	public BigDecimal getPlannedInvoicedAmtPct();

    /** Column name PlannedInvoicedAmtPctDiff */
    public static final String COLUMNNAME_PlannedInvoicedAmtPctDiff = "PlannedInvoicedAmtPctDiff";

	/** Set PlannedInvoicedAmtPctDiff.
	  * PlannedInvoicedAmtPctDiff
	  */
	public void setPlannedInvoicedAmtPctDiff (BigDecimal PlannedInvoicedAmtPctDiff);

	/** Get PlannedInvoicedAmtPctDiff.
	  * PlannedInvoicedAmtPctDiff
	  */
	public BigDecimal getPlannedInvoicedAmtPctDiff();

    /** Column name PlannedInvoicedQtyPct */
    public static final String COLUMNNAME_PlannedInvoicedQtyPct = "PlannedInvoicedQtyPct";

	/** Set PlannedInvoicedQtyPct.
	  * PlannedInvoicedQtyPct
	  */
	public void setPlannedInvoicedQtyPct (BigDecimal PlannedInvoicedQtyPct);

	/** Get PlannedInvoicedQtyPct.
	  * PlannedInvoicedQtyPct
	  */
	public BigDecimal getPlannedInvoicedQtyPct();

    /** Column name PlannedInvoicedQtyPctDiff */
    public static final String COLUMNNAME_PlannedInvoicedQtyPctDiff = "PlannedInvoicedQtyPctDiff";

	/** Set PlannedInvoicedQtyPctDiff.
	  * PlannedInvoicedQtyPctDiff
	  */
	public void setPlannedInvoicedQtyPctDiff (BigDecimal PlannedInvoicedQtyPctDiff);

	/** Get PlannedInvoicedQtyPctDiff.
	  * PlannedInvoicedQtyPctDiff
	  */
	public BigDecimal getPlannedInvoicedQtyPctDiff();

    /** Column name PlannedMarginAmt */
    public static final String COLUMNNAME_PlannedMarginAmt = "PlannedMarginAmt";

	/** Set PlannedMarginAmt.
	  * PlannedMarginAmt
	  */
	public void setPlannedMarginAmt (BigDecimal PlannedMarginAmt);

	/** Get PlannedMarginAmt.
	  * PlannedMarginAmt
	  */
	public BigDecimal getPlannedMarginAmt();

    /** Column name PlannedOrderedAmtPct */
    public static final String COLUMNNAME_PlannedOrderedAmtPct = "PlannedOrderedAmtPct";

	/** Set PlannedOrderedAmtPct.
	  * PlannedOrderedAmtPct
	  */
	public void setPlannedOrderedAmtPct (BigDecimal PlannedOrderedAmtPct);

	/** Get PlannedOrderedAmtPct.
	  * PlannedOrderedAmtPct
	  */
	public BigDecimal getPlannedOrderedAmtPct();

    /** Column name PlannedOrderedAmtPctDiff */
    public static final String COLUMNNAME_PlannedOrderedAmtPctDiff = "PlannedOrderedAmtPctDiff";

	/** Set PlannedOrderedAmtPctDiff.
	  * PlannedOrderedAmtPctDiff
	  */
	public void setPlannedOrderedAmtPctDiff (BigDecimal PlannedOrderedAmtPctDiff);

	/** Get PlannedOrderedAmtPctDiff.
	  * PlannedOrderedAmtPctDiff
	  */
	public BigDecimal getPlannedOrderedAmtPctDiff();

    /** Column name PlannedOrderedQtyPct */
    public static final String COLUMNNAME_PlannedOrderedQtyPct = "PlannedOrderedQtyPct";

	/** Set PlannedOrderedQtyPct.
	  * PlannedOrderedQtyPct
	  */
	public void setPlannedOrderedQtyPct (BigDecimal PlannedOrderedQtyPct);

	/** Get PlannedOrderedQtyPct.
	  * PlannedOrderedQtyPct
	  */
	public BigDecimal getPlannedOrderedQtyPct();

    /** Column name PlannedOrderedQtyPctDiff */
    public static final String COLUMNNAME_PlannedOrderedQtyPctDiff = "PlannedOrderedQtyPctDiff";

	/** Set PlannedOrderedQtyPctDiff.
	  * PlannedOrderedQtyPctDiff
	  */
	public void setPlannedOrderedQtyPctDiff (BigDecimal PlannedOrderedQtyPctDiff);

	/** Get PlannedOrderedQtyPctDiff.
	  * PlannedOrderedQtyPctDiff
	  */
	public BigDecimal getPlannedOrderedQtyPctDiff();

    /** Column name PlannedQty */
    public static final String COLUMNNAME_PlannedQty = "PlannedQty";

	/** Set PlannedQty.
	  * PlannedQty
	  */
	public void setPlannedQty (BigDecimal PlannedQty);

	/** Get PlannedQty.
	  * PlannedQty
	  */
	public BigDecimal getPlannedQty();

    /** Column name PlannedReceivedQtyPct */
    public static final String COLUMNNAME_PlannedReceivedQtyPct = "PlannedReceivedQtyPct";

	/** Set PlannedReceivedQtyPct.
	  * PlannedReceivedQtyPct
	  */
	public void setPlannedReceivedQtyPct (BigDecimal PlannedReceivedQtyPct);

	/** Get PlannedReceivedQtyPct.
	  * PlannedReceivedQtyPct
	  */
	public BigDecimal getPlannedReceivedQtyPct();

    /** Column name PlannedReceivedQtyPctDiff */
    public static final String COLUMNNAME_PlannedReceivedQtyPctDiff = "PlannedReceivedQtyPctDiff";

	/** Set PlannedReceivedQtyPctDiff.
	  * PlannedReceivedQtyPctDiff
	  */
	public void setPlannedReceivedQtyPctDiff (BigDecimal PlannedReceivedQtyPctDiff);

	/** Get PlannedReceivedQtyPctDiff.
	  * PlannedReceivedQtyPctDiff
	  */
	public BigDecimal getPlannedReceivedQtyPctDiff();

    /** Column name PlannedShippedAmtPct */
    public static final String COLUMNNAME_PlannedShippedAmtPct = "PlannedShippedAmtPct";

	/** Set PlannedShippedAmtPct.
	  * PlannedShippedAmtPct
	  */
	public void setPlannedShippedAmtPct (BigDecimal PlannedShippedAmtPct);

	/** Get PlannedShippedAmtPct.
	  * PlannedShippedAmtPct
	  */
	public BigDecimal getPlannedShippedAmtPct();

    /** Column name PlannedShippedAmtPctDiff */
    public static final String COLUMNNAME_PlannedShippedAmtPctDiff = "PlannedShippedAmtPctDiff";

	/** Set PlannedShippedAmtPctDiff.
	  * PlannedShippedAmtPctDiff
	  */
	public void setPlannedShippedAmtPctDiff (BigDecimal PlannedShippedAmtPctDiff);

	/** Get PlannedShippedAmtPctDiff.
	  * PlannedShippedAmtPctDiff
	  */
	public BigDecimal getPlannedShippedAmtPctDiff();

    /** Column name PlannedShippedQtyPct */
    public static final String COLUMNNAME_PlannedShippedQtyPct = "PlannedShippedQtyPct";

	/** Set PlannedShippedQtyPct.
	  * PlannedShippedQtyPct
	  */
	public void setPlannedShippedQtyPct (BigDecimal PlannedShippedQtyPct);

	/** Get PlannedShippedQtyPct.
	  * PlannedShippedQtyPct
	  */
	public BigDecimal getPlannedShippedQtyPct();

    /** Column name PlannedShippedQtyPctDiff */
    public static final String COLUMNNAME_PlannedShippedQtyPctDiff = "PlannedShippedQtyPctDiff";

	/** Set PlannedShippedQtyPctDiff.
	  * PlannedShippedQtyPctDiff
	  */
	public void setPlannedShippedQtyPctDiff (BigDecimal PlannedShippedQtyPctDiff);

	/** Get PlannedShippedQtyPctDiff.
	  * PlannedShippedQtyPctDiff
	  */
	public BigDecimal getPlannedShippedQtyPctDiff();

    /** Column name ProfitPlannedAmt */
    public static final String COLUMNNAME_ProfitPlannedAmt = "ProfitPlannedAmt";

	/** Set ProfitPlannedAmt.
	  * ProfitPlannedAmt
	  */
	public void setProfitPlannedAmt (BigDecimal ProfitPlannedAmt);

	/** Get ProfitPlannedAmt.
	  * ProfitPlannedAmt
	  */
	public BigDecimal getProfitPlannedAmt();

    /** Column name ProfitRealizedAmt */
    public static final String COLUMNNAME_ProfitRealizedAmt = "ProfitRealizedAmt";

	/** Set ProfitRealizedAmt.
	  * ProfitRealizedAmt
	  */
	public void setProfitRealizedAmt (BigDecimal ProfitRealizedAmt);

	/** Get ProfitRealizedAmt.
	  * ProfitRealizedAmt
	  */
	public BigDecimal getProfitRealizedAmt();

    /** Column name ProgressPercent */
    public static final String COLUMNNAME_ProgressPercent = "ProgressPercent";

	/** Set ProgressPercent.
	  * ProgressPercent
	  */
	public void setProgressPercent (BigDecimal ProgressPercent);

	/** Get ProgressPercent.
	  * ProgressPercent
	  */
	public BigDecimal getProgressPercent();

    /** Column name ProgressPercentDiff */
    public static final String COLUMNNAME_ProgressPercentDiff = "ProgressPercentDiff";

	/** Set ProgressPercentDiff.
	  * ProgressPercentDiff
	  */
	public void setProgressPercentDiff (BigDecimal ProgressPercentDiff);

	/** Get ProgressPercentDiff.
	  * ProgressPercentDiff
	  */
	public BigDecimal getProgressPercentDiff();

    /** Column name ProgressType */
    public static final String COLUMNNAME_ProgressType = "ProgressType";

	/** Set Progress Type.
	  * How the progress percentage of the project is calculated
	  */
	public void setProgressType (String ProgressType);

	/** Get Progress Type.
	  * How the progress percentage of the project is calculated
	  */
	public String getProgressType();

    /** Column name ProjectBalanceAmt */
    public static final String COLUMNNAME_ProjectBalanceAmt = "ProjectBalanceAmt";

	/** Set ProjectBalanceAmt.
	  * ProjectBalanceAmt
	  */
	public void setProjectBalanceAmt (BigDecimal ProjectBalanceAmt);

	/** Get ProjectBalanceAmt.
	  * ProjectBalanceAmt
	  */
	public BigDecimal getProjectBalanceAmt();

    /** Column name QtyDelivered */
    public static final String COLUMNNAME_QtyDelivered = "QtyDelivered";

	/** Set QtyDelivered.
	  * QtyDelivered
	  */
	public void setQtyDelivered (BigDecimal QtyDelivered);

	/** Get QtyDelivered.
	  * QtyDelivered
	  */
	public BigDecimal getQtyDelivered();

    /** Column name QtyOrdered */
    public static final String COLUMNNAME_QtyOrdered = "QtyOrdered";

	/** Set QtyOrdered.
	  * QtyOrdered
	  */
	public void setQtyOrdered (BigDecimal QtyOrdered);

	/** Get QtyOrdered.
	  * QtyOrdered
	  */
	public BigDecimal getQtyOrdered();

    /** Column name SalesRep_ID */
    public static final String COLUMNNAME_SalesRep_ID = "SalesRep_ID";

	/** Set Sales Representative.
	  * Sales Representative or Company Agent
	  */
	public void setSalesRep_ID (int SalesRep_ID);

	/** Get Sales Representative.
	  * Sales Representative or Company Agent
	  */
	public int getSalesRep_ID();

    /** Column name ShippedAmt */
    public static final String COLUMNNAME_ShippedAmt = "ShippedAmt";

	/** Set ShippedAmt.
	  * ShippedAmt
	  */
	public void setShippedAmt (BigDecimal ShippedAmt);

	/** Get ShippedAmt.
	  * ShippedAmt
	  */
	public BigDecimal getShippedAmt();

    /** Column name ShippedQty */
    public static final String COLUMNNAME_ShippedQty = "ShippedQty";

	/** Set ShippedQty.
	  * ShippedQty
	  */
	public void setShippedQty (BigDecimal ShippedQty);

	/** Get ShippedQty.
	  * ShippedQty
	  */
	public BigDecimal getShippedQty();

    /** Column name UUID */
    public static final String COLUMNNAME_UUID = "UUID";

	/** Set Immutable Universally Unique Identifier.
	  * Immutable Universally Unique Identifier
	  */
	public void setUUID (String UUID);

	/** Get Immutable Universally Unique Identifier.
	  * Immutable Universally Unique Identifier
	  */
	public String getUUID();

}
