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
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.Properties;
import org.compiere.model.*;
import org.compiere.util.Env;

/** Generated Model for C_ProjectProgress
 *  @author Adempiere (generated) 
 */
public class X_C_ProjectProgress extends PO implements I_C_ProjectProgress, I_Persistent 
{

	private static final long serialVersionUID = 20261209L;

    /** Standard Constructor */
    public X_C_ProjectProgress (Properties ctx, int C_ProjectProgress_ID, String trxName)
    {
      super (ctx, C_ProjectProgress_ID, trxName);
    }

    /** Load Constructor */
    public X_C_ProjectProgress (Properties ctx, ResultSet rs, String trxName)
    {
      super (ctx, rs, trxName);
    }

    /** AccessLevel
      * @return 3 - Client - Org 
      */
    protected int get_AccessLevel()
    {
      return accessLevel.intValue();
    }

    /** Load Meta Data */
    protected POInfo initPO (Properties ctx)
    {
      POInfo poi = POInfo.getPOInfo (ctx, Table_ID, get_TrxName());
      return poi;
    }

    public String toString()
    {
      StringBuffer sb = new StringBuffer ("X_C_ProjectProgress[")
        .append(get_ID()).append("]");
      return sb.toString();
    }

	/** Get Project Progress.
	  */
	public int getC_ProjectProgress_ID () 
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_C_ProjectProgress_ID);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}

	/** ProgressType AD_Reference_ID=2000110 */
	public static final int PROGRESSTYPE_AD_Reference_ID=2000110;
	/** Delivered Amount = DA */
	public static final String PROGRESSTYPE_DeliveredAmount = "DA";
	/** Manual = MA */
	public static final String PROGRESSTYPE_Manual = "MA";
	/** Set Business Partner.
		@param C_BPartner_ID 
		Identifies a Business Partner
	  */
	public void setC_BPartner_ID (int C_BPartner_ID)
	{
		if (C_BPartner_ID < 1) 
			set_ValueNoCheck (COLUMNNAME_C_BPartner_ID, null);
		else 
			set_ValueNoCheck (COLUMNNAME_C_BPartner_ID, Integer.valueOf(C_BPartner_ID));
	}

	/** Get Business Partner.
		@return Identifies a Business Partner
	  */
	public int getC_BPartner_ID () 
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_C_BPartner_ID);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}

	/** Set Currency.
		@param C_Currency_ID 
		The Currency for this record
	  */
	public void setC_Currency_ID (int C_Currency_ID)
	{
		if (C_Currency_ID < 1) 
			set_ValueNoCheck (COLUMNNAME_C_Currency_ID, null);
		else 
			set_ValueNoCheck (COLUMNNAME_C_Currency_ID, Integer.valueOf(C_Currency_ID));
	}

	/** Get Currency.
		@return The Currency for this record
	  */
	public int getC_Currency_ID () 
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_C_Currency_ID);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}

	/** Set Project.
		@param C_Project_ID 
		Financial Project
	  */
	public void setC_Project_ID (int C_Project_ID)
	{
		if (C_Project_ID < 1) 
			set_ValueNoCheck (COLUMNNAME_C_Project_ID, null);
		else 
			set_ValueNoCheck (COLUMNNAME_C_Project_ID, Integer.valueOf(C_Project_ID));
	}

	/** Get Project.
		@return Financial Project
	  */
	public int getC_Project_ID () 
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_C_Project_ID);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}

	/** Set Project Type.
		@param C_ProjectType_ID 
		Type of the project
	  */
	public void setC_ProjectType_ID (int C_ProjectType_ID)
	{
		if (C_ProjectType_ID < 1) 
			set_ValueNoCheck (COLUMNNAME_C_ProjectType_ID, null);
		else 
			set_ValueNoCheck (COLUMNNAME_C_ProjectType_ID, Integer.valueOf(C_ProjectType_ID));
	}

	/** Get Project Type.
		@return Type of the project
	  */
	public int getC_ProjectType_ID () 
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_C_ProjectType_ID);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}

	/** Set CommittedAmt.
		@param CommittedAmt 
		CommittedAmt
	  */
	public void setCommittedAmt (BigDecimal CommittedAmt)
	{
		set_ValueNoCheck (COLUMNNAME_CommittedAmt, CommittedAmt);
	}

	/** Get CommittedAmt.
		@return CommittedAmt
	  */
	public BigDecimal getCommittedAmt () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_CommittedAmt);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set CommittedQty.
		@param CommittedQty 
		CommittedQty
	  */
	public void setCommittedQty (BigDecimal CommittedQty)
	{
		set_ValueNoCheck (COLUMNNAME_CommittedQty, CommittedQty);
	}

	/** Get CommittedQty.
		@return CommittedQty
	  */
	public BigDecimal getCommittedQty () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_CommittedQty);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set CostConsumedAmt.
		@param CostConsumedAmt 
		CostConsumedAmt
	  */
	public void setCostConsumedAmt (BigDecimal CostConsumedAmt)
	{
		set_ValueNoCheck (COLUMNNAME_CostConsumedAmt, CostConsumedAmt);
	}

	/** Get CostConsumedAmt.
		@return CostConsumedAmt
	  */
	public BigDecimal getCostConsumedAmt () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_CostConsumedAmt);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set CostConsumedQty.
		@param CostConsumedQty 
		CostConsumedQty
	  */
	public void setCostConsumedQty (BigDecimal CostConsumedQty)
	{
		set_ValueNoCheck (COLUMNNAME_CostConsumedQty, CostConsumedQty);
	}

	/** Get CostConsumedQty.
		@return CostConsumedQty
	  */
	public BigDecimal getCostConsumedQty () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_CostConsumedQty);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set CostInvoicedAmt.
		@param CostInvoicedAmt 
		CostInvoicedAmt
	  */
	public void setCostInvoicedAmt (BigDecimal CostInvoicedAmt)
	{
		set_ValueNoCheck (COLUMNNAME_CostInvoicedAmt, CostInvoicedAmt);
	}

	/** Get CostInvoicedAmt.
		@return CostInvoicedAmt
	  */
	public BigDecimal getCostInvoicedAmt () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_CostInvoicedAmt);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set CostInvoicedQty.
		@param CostInvoicedQty 
		CostInvoicedQty
	  */
	public void setCostInvoicedQty (BigDecimal CostInvoicedQty)
	{
		set_ValueNoCheck (COLUMNNAME_CostInvoicedQty, CostInvoicedQty);
	}

	/** Get CostInvoicedQty.
		@return CostInvoicedQty
	  */
	public BigDecimal getCostInvoicedQty () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_CostInvoicedQty);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set CostOrderedAmt.
		@param CostOrderedAmt 
		CostOrderedAmt
	  */
	public void setCostOrderedAmt (BigDecimal CostOrderedAmt)
	{
		set_ValueNoCheck (COLUMNNAME_CostOrderedAmt, CostOrderedAmt);
	}

	/** Get CostOrderedAmt.
		@return CostOrderedAmt
	  */
	public BigDecimal getCostOrderedAmt () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_CostOrderedAmt);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set CostOrderedQty.
		@param CostOrderedQty 
		CostOrderedQty
	  */
	public void setCostOrderedQty (BigDecimal CostOrderedQty)
	{
		set_ValueNoCheck (COLUMNNAME_CostOrderedQty, CostOrderedQty);
	}

	/** Get CostOrderedQty.
		@return CostOrderedQty
	  */
	public BigDecimal getCostOrderedQty () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_CostOrderedQty);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set CostPlannedAmt.
		@param CostPlannedAmt 
		CostPlannedAmt
	  */
	public void setCostPlannedAmt (BigDecimal CostPlannedAmt)
	{
		set_ValueNoCheck (COLUMNNAME_CostPlannedAmt, CostPlannedAmt);
	}

	/** Get CostPlannedAmt.
		@return CostPlannedAmt
	  */
	public BigDecimal getCostPlannedAmt () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_CostPlannedAmt);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set CostReceivedAmt.
		@param CostReceivedAmt 
		CostReceivedAmt
	  */
	public void setCostReceivedAmt (BigDecimal CostReceivedAmt)
	{
		set_ValueNoCheck (COLUMNNAME_CostReceivedAmt, CostReceivedAmt);
	}

	/** Get CostReceivedAmt.
		@return CostReceivedAmt
	  */
	public BigDecimal getCostReceivedAmt () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_CostReceivedAmt);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set CostReceivedQty.
		@param CostReceivedQty 
		CostReceivedQty
	  */
	public void setCostReceivedQty (BigDecimal CostReceivedQty)
	{
		set_ValueNoCheck (COLUMNNAME_CostReceivedQty, CostReceivedQty);
	}

	/** Get CostReceivedQty.
		@return CostReceivedQty
	  */
	public BigDecimal getCostReceivedQty () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_CostReceivedQty);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set DeliveredAmt.
		@param DeliveredAmt 
		DeliveredAmt
	  */
	public void setDeliveredAmt (BigDecimal DeliveredAmt)
	{
		set_ValueNoCheck (COLUMNNAME_DeliveredAmt, DeliveredAmt);
	}

	/** Get DeliveredAmt.
		@return DeliveredAmt
	  */
	public BigDecimal getDeliveredAmt () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_DeliveredAmt);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set InvoicedAmt.
		@param InvoicedAmt 
		InvoicedAmt
	  */
	public void setInvoicedAmt (BigDecimal InvoicedAmt)
	{
		set_ValueNoCheck (COLUMNNAME_InvoicedAmt, InvoicedAmt);
	}

	/** Get InvoicedAmt.
		@return InvoicedAmt
	  */
	public BigDecimal getInvoicedAmt () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_InvoicedAmt);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set InvoicedQty.
		@param InvoicedQty 
		InvoicedQty
	  */
	public void setInvoicedQty (BigDecimal InvoicedQty)
	{
		set_ValueNoCheck (COLUMNNAME_InvoicedQty, InvoicedQty);
	}

	/** Get InvoicedQty.
		@return InvoicedQty
	  */
	public BigDecimal getInvoicedQty () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_InvoicedQty);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set OrderedAmt.
		@param OrderedAmt 
		OrderedAmt
	  */
	public void setOrderedAmt (BigDecimal OrderedAmt)
	{
		set_ValueNoCheck (COLUMNNAME_OrderedAmt, OrderedAmt);
	}

	/** Get OrderedAmt.
		@return OrderedAmt
	  */
	public BigDecimal getOrderedAmt () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_OrderedAmt);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedAmt.
		@param PlannedAmt 
		PlannedAmt
	  */
	public void setPlannedAmt (BigDecimal PlannedAmt)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedAmt, PlannedAmt);
	}

	/** Get PlannedAmt.
		@return PlannedAmt
	  */
	public BigDecimal getPlannedAmt () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedAmt);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedCostInvoicedAmtPct.
		@param PlannedCostInvoicedAmtPct 
		PlannedCostInvoicedAmtPct
	  */
	public void setPlannedCostInvoicedAmtPct (BigDecimal PlannedCostInvoicedAmtPct)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedCostInvoicedAmtPct, PlannedCostInvoicedAmtPct);
	}

	/** Get PlannedCostInvoicedAmtPct.
		@return PlannedCostInvoicedAmtPct
	  */
	public BigDecimal getPlannedCostInvoicedAmtPct () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedCostInvoicedAmtPct);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedCostInvoicedAmtPctDiff.
		@param PlannedCostInvoicedAmtPctDiff 
		PlannedCostInvoicedAmtPctDiff
	  */
	public void setPlannedCostInvoicedAmtPctDiff (BigDecimal PlannedCostInvoicedAmtPctDiff)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedCostInvoicedAmtPctDiff, PlannedCostInvoicedAmtPctDiff);
	}

	/** Get PlannedCostInvoicedAmtPctDiff.
		@return PlannedCostInvoicedAmtPctDiff
	  */
	public BigDecimal getPlannedCostInvoicedAmtPctDiff () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedCostInvoicedAmtPctDiff);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedCostReceivedAmtPct.
		@param PlannedCostReceivedAmtPct 
		PlannedCostReceivedAmtPct
	  */
	public void setPlannedCostReceivedAmtPct (BigDecimal PlannedCostReceivedAmtPct)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedCostReceivedAmtPct, PlannedCostReceivedAmtPct);
	}

	/** Get PlannedCostReceivedAmtPct.
		@return PlannedCostReceivedAmtPct
	  */
	public BigDecimal getPlannedCostReceivedAmtPct () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedCostReceivedAmtPct);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedCostReceivedAmtPctDiff.
		@param PlannedCostReceivedAmtPctDiff 
		PlannedCostReceivedAmtPctDiff
	  */
	public void setPlannedCostReceivedAmtPctDiff (BigDecimal PlannedCostReceivedAmtPctDiff)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedCostReceivedAmtPctDiff, PlannedCostReceivedAmtPctDiff);
	}

	/** Get PlannedCostReceivedAmtPctDiff.
		@return PlannedCostReceivedAmtPctDiff
	  */
	public BigDecimal getPlannedCostReceivedAmtPctDiff () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedCostReceivedAmtPctDiff);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedDeliveredAmtPct.
		@param PlannedDeliveredAmtPct 
		PlannedDeliveredAmtPct
	  */
	public void setPlannedDeliveredAmtPct (BigDecimal PlannedDeliveredAmtPct)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedDeliveredAmtPct, PlannedDeliveredAmtPct);
	}

	/** Get PlannedDeliveredAmtPct.
		@return PlannedDeliveredAmtPct
	  */
	public BigDecimal getPlannedDeliveredAmtPct () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedDeliveredAmtPct);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedDeliveredAmtPctDiff.
		@param PlannedDeliveredAmtPctDiff 
		PlannedDeliveredAmtPctDiff
	  */
	public void setPlannedDeliveredAmtPctDiff (BigDecimal PlannedDeliveredAmtPctDiff)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedDeliveredAmtPctDiff, PlannedDeliveredAmtPctDiff);
	}

	/** Get PlannedDeliveredAmtPctDiff.
		@return PlannedDeliveredAmtPctDiff
	  */
	public BigDecimal getPlannedDeliveredAmtPctDiff () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedDeliveredAmtPctDiff);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedDeliveredQtyPct.
		@param PlannedDeliveredQtyPct 
		PlannedDeliveredQtyPct
	  */
	public void setPlannedDeliveredQtyPct (BigDecimal PlannedDeliveredQtyPct)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedDeliveredQtyPct, PlannedDeliveredQtyPct);
	}

	/** Get PlannedDeliveredQtyPct.
		@return PlannedDeliveredQtyPct
	  */
	public BigDecimal getPlannedDeliveredQtyPct () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedDeliveredQtyPct);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedDeliveredQtyPctDiff.
		@param PlannedDeliveredQtyPctDiff 
		PlannedDeliveredQtyPctDiff
	  */
	public void setPlannedDeliveredQtyPctDiff (BigDecimal PlannedDeliveredQtyPctDiff)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedDeliveredQtyPctDiff, PlannedDeliveredQtyPctDiff);
	}

	/** Get PlannedDeliveredQtyPctDiff.
		@return PlannedDeliveredQtyPctDiff
	  */
	public BigDecimal getPlannedDeliveredQtyPctDiff () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedDeliveredQtyPctDiff);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedInvoicedAmtPct.
		@param PlannedInvoicedAmtPct 
		PlannedInvoicedAmtPct
	  */
	public void setPlannedInvoicedAmtPct (BigDecimal PlannedInvoicedAmtPct)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedInvoicedAmtPct, PlannedInvoicedAmtPct);
	}

	/** Get PlannedInvoicedAmtPct.
		@return PlannedInvoicedAmtPct
	  */
	public BigDecimal getPlannedInvoicedAmtPct () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedInvoicedAmtPct);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedInvoicedAmtPctDiff.
		@param PlannedInvoicedAmtPctDiff 
		PlannedInvoicedAmtPctDiff
	  */
	public void setPlannedInvoicedAmtPctDiff (BigDecimal PlannedInvoicedAmtPctDiff)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedInvoicedAmtPctDiff, PlannedInvoicedAmtPctDiff);
	}

	/** Get PlannedInvoicedAmtPctDiff.
		@return PlannedInvoicedAmtPctDiff
	  */
	public BigDecimal getPlannedInvoicedAmtPctDiff () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedInvoicedAmtPctDiff);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedInvoicedQtyPct.
		@param PlannedInvoicedQtyPct 
		PlannedInvoicedQtyPct
	  */
	public void setPlannedInvoicedQtyPct (BigDecimal PlannedInvoicedQtyPct)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedInvoicedQtyPct, PlannedInvoicedQtyPct);
	}

	/** Get PlannedInvoicedQtyPct.
		@return PlannedInvoicedQtyPct
	  */
	public BigDecimal getPlannedInvoicedQtyPct () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedInvoicedQtyPct);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedInvoicedQtyPctDiff.
		@param PlannedInvoicedQtyPctDiff 
		PlannedInvoicedQtyPctDiff
	  */
	public void setPlannedInvoicedQtyPctDiff (BigDecimal PlannedInvoicedQtyPctDiff)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedInvoicedQtyPctDiff, PlannedInvoicedQtyPctDiff);
	}

	/** Get PlannedInvoicedQtyPctDiff.
		@return PlannedInvoicedQtyPctDiff
	  */
	public BigDecimal getPlannedInvoicedQtyPctDiff () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedInvoicedQtyPctDiff);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedMarginAmt.
		@param PlannedMarginAmt 
		PlannedMarginAmt
	  */
	public void setPlannedMarginAmt (BigDecimal PlannedMarginAmt)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedMarginAmt, PlannedMarginAmt);
	}

	/** Get PlannedMarginAmt.
		@return PlannedMarginAmt
	  */
	public BigDecimal getPlannedMarginAmt () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedMarginAmt);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedOrderedAmtPct.
		@param PlannedOrderedAmtPct 
		PlannedOrderedAmtPct
	  */
	public void setPlannedOrderedAmtPct (BigDecimal PlannedOrderedAmtPct)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedOrderedAmtPct, PlannedOrderedAmtPct);
	}

	/** Get PlannedOrderedAmtPct.
		@return PlannedOrderedAmtPct
	  */
	public BigDecimal getPlannedOrderedAmtPct () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedOrderedAmtPct);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedOrderedAmtPctDiff.
		@param PlannedOrderedAmtPctDiff 
		PlannedOrderedAmtPctDiff
	  */
	public void setPlannedOrderedAmtPctDiff (BigDecimal PlannedOrderedAmtPctDiff)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedOrderedAmtPctDiff, PlannedOrderedAmtPctDiff);
	}

	/** Get PlannedOrderedAmtPctDiff.
		@return PlannedOrderedAmtPctDiff
	  */
	public BigDecimal getPlannedOrderedAmtPctDiff () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedOrderedAmtPctDiff);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedOrderedQtyPct.
		@param PlannedOrderedQtyPct 
		PlannedOrderedQtyPct
	  */
	public void setPlannedOrderedQtyPct (BigDecimal PlannedOrderedQtyPct)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedOrderedQtyPct, PlannedOrderedQtyPct);
	}

	/** Get PlannedOrderedQtyPct.
		@return PlannedOrderedQtyPct
	  */
	public BigDecimal getPlannedOrderedQtyPct () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedOrderedQtyPct);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedOrderedQtyPctDiff.
		@param PlannedOrderedQtyPctDiff 
		PlannedOrderedQtyPctDiff
	  */
	public void setPlannedOrderedQtyPctDiff (BigDecimal PlannedOrderedQtyPctDiff)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedOrderedQtyPctDiff, PlannedOrderedQtyPctDiff);
	}

	/** Get PlannedOrderedQtyPctDiff.
		@return PlannedOrderedQtyPctDiff
	  */
	public BigDecimal getPlannedOrderedQtyPctDiff () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedOrderedQtyPctDiff);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedQty.
		@param PlannedQty 
		PlannedQty
	  */
	public void setPlannedQty (BigDecimal PlannedQty)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedQty, PlannedQty);
	}

	/** Get PlannedQty.
		@return PlannedQty
	  */
	public BigDecimal getPlannedQty () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedQty);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedReceivedQtyPct.
		@param PlannedReceivedQtyPct 
		PlannedReceivedQtyPct
	  */
	public void setPlannedReceivedQtyPct (BigDecimal PlannedReceivedQtyPct)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedReceivedQtyPct, PlannedReceivedQtyPct);
	}

	/** Get PlannedReceivedQtyPct.
		@return PlannedReceivedQtyPct
	  */
	public BigDecimal getPlannedReceivedQtyPct () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedReceivedQtyPct);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedReceivedQtyPctDiff.
		@param PlannedReceivedQtyPctDiff 
		PlannedReceivedQtyPctDiff
	  */
	public void setPlannedReceivedQtyPctDiff (BigDecimal PlannedReceivedQtyPctDiff)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedReceivedQtyPctDiff, PlannedReceivedQtyPctDiff);
	}

	/** Get PlannedReceivedQtyPctDiff.
		@return PlannedReceivedQtyPctDiff
	  */
	public BigDecimal getPlannedReceivedQtyPctDiff () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedReceivedQtyPctDiff);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedShippedAmtPct.
		@param PlannedShippedAmtPct 
		PlannedShippedAmtPct
	  */
	public void setPlannedShippedAmtPct (BigDecimal PlannedShippedAmtPct)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedShippedAmtPct, PlannedShippedAmtPct);
	}

	/** Get PlannedShippedAmtPct.
		@return PlannedShippedAmtPct
	  */
	public BigDecimal getPlannedShippedAmtPct () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedShippedAmtPct);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedShippedAmtPctDiff.
		@param PlannedShippedAmtPctDiff 
		PlannedShippedAmtPctDiff
	  */
	public void setPlannedShippedAmtPctDiff (BigDecimal PlannedShippedAmtPctDiff)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedShippedAmtPctDiff, PlannedShippedAmtPctDiff);
	}

	/** Get PlannedShippedAmtPctDiff.
		@return PlannedShippedAmtPctDiff
	  */
	public BigDecimal getPlannedShippedAmtPctDiff () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedShippedAmtPctDiff);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedShippedQtyPct.
		@param PlannedShippedQtyPct 
		PlannedShippedQtyPct
	  */
	public void setPlannedShippedQtyPct (BigDecimal PlannedShippedQtyPct)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedShippedQtyPct, PlannedShippedQtyPct);
	}

	/** Get PlannedShippedQtyPct.
		@return PlannedShippedQtyPct
	  */
	public BigDecimal getPlannedShippedQtyPct () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedShippedQtyPct);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set PlannedShippedQtyPctDiff.
		@param PlannedShippedQtyPctDiff 
		PlannedShippedQtyPctDiff
	  */
	public void setPlannedShippedQtyPctDiff (BigDecimal PlannedShippedQtyPctDiff)
	{
		set_ValueNoCheck (COLUMNNAME_PlannedShippedQtyPctDiff, PlannedShippedQtyPctDiff);
	}

	/** Get PlannedShippedQtyPctDiff.
		@return PlannedShippedQtyPctDiff
	  */
	public BigDecimal getPlannedShippedQtyPctDiff () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_PlannedShippedQtyPctDiff);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set ProfitPlannedAmt.
		@param ProfitPlannedAmt 
		ProfitPlannedAmt
	  */
	public void setProfitPlannedAmt (BigDecimal ProfitPlannedAmt)
	{
		set_ValueNoCheck (COLUMNNAME_ProfitPlannedAmt, ProfitPlannedAmt);
	}

	/** Get ProfitPlannedAmt.
		@return ProfitPlannedAmt
	  */
	public BigDecimal getProfitPlannedAmt () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_ProfitPlannedAmt);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set ProfitRealizedAmt.
		@param ProfitRealizedAmt 
		ProfitRealizedAmt
	  */
	public void setProfitRealizedAmt (BigDecimal ProfitRealizedAmt)
	{
		set_ValueNoCheck (COLUMNNAME_ProfitRealizedAmt, ProfitRealizedAmt);
	}

	/** Get ProfitRealizedAmt.
		@return ProfitRealizedAmt
	  */
	public BigDecimal getProfitRealizedAmt () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_ProfitRealizedAmt);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set ProgressPercent.
		@param ProgressPercent 
		ProgressPercent
	  */
	public void setProgressPercent (BigDecimal ProgressPercent)
	{
		set_ValueNoCheck (COLUMNNAME_ProgressPercent, ProgressPercent);
	}

	/** Get ProgressPercent.
		@return ProgressPercent
	  */
	public BigDecimal getProgressPercent () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_ProgressPercent);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set ProgressPercentDiff.
		@param ProgressPercentDiff 
		ProgressPercentDiff
	  */
	public void setProgressPercentDiff (BigDecimal ProgressPercentDiff)
	{
		set_ValueNoCheck (COLUMNNAME_ProgressPercentDiff, ProgressPercentDiff);
	}

	/** Get ProgressPercentDiff.
		@return ProgressPercentDiff
	  */
	public BigDecimal getProgressPercentDiff () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_ProgressPercentDiff);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set Progress Type.
		@param ProgressType 
		How the progress percentage of the project is calculated
	  */
	public void setProgressType (String ProgressType)
	{
		set_ValueNoCheck (COLUMNNAME_ProgressType, ProgressType);
	}

	/** Get Progress Type.
		@return How the progress percentage of the project is calculated
	  */
	public String getProgressType () 
	{
		return (String)get_Value(COLUMNNAME_ProgressType);
	}

	/** Set ProjectBalanceAmt.
		@param ProjectBalanceAmt 
		ProjectBalanceAmt
	  */
	public void setProjectBalanceAmt (BigDecimal ProjectBalanceAmt)
	{
		set_ValueNoCheck (COLUMNNAME_ProjectBalanceAmt, ProjectBalanceAmt);
	}

	/** Get ProjectBalanceAmt.
		@return ProjectBalanceAmt
	  */
	public BigDecimal getProjectBalanceAmt () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_ProjectBalanceAmt);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set QtyDelivered.
		@param QtyDelivered 
		QtyDelivered
	  */
	public void setQtyDelivered (BigDecimal QtyDelivered)
	{
		set_ValueNoCheck (COLUMNNAME_QtyDelivered, QtyDelivered);
	}

	/** Get QtyDelivered.
		@return QtyDelivered
	  */
	public BigDecimal getQtyDelivered () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_QtyDelivered);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set QtyOrdered.
		@param QtyOrdered 
		QtyOrdered
	  */
	public void setQtyOrdered (BigDecimal QtyOrdered)
	{
		set_ValueNoCheck (COLUMNNAME_QtyOrdered, QtyOrdered);
	}

	/** Get QtyOrdered.
		@return QtyOrdered
	  */
	public BigDecimal getQtyOrdered () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_QtyOrdered);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set Sales Representative.
		@param SalesRep_ID 
		Sales Representative or Company Agent
	  */
	public void setSalesRep_ID (int SalesRep_ID)
	{
		if (SalesRep_ID < 1) 
			set_ValueNoCheck (COLUMNNAME_SalesRep_ID, null);
		else 
			set_ValueNoCheck (COLUMNNAME_SalesRep_ID, Integer.valueOf(SalesRep_ID));
	}

	/** Get Sales Representative.
		@return Sales Representative or Company Agent
	  */
	public int getSalesRep_ID () 
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_SalesRep_ID);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}

	/** Set ShippedAmt.
		@param ShippedAmt 
		ShippedAmt
	  */
	public void setShippedAmt (BigDecimal ShippedAmt)
	{
		set_ValueNoCheck (COLUMNNAME_ShippedAmt, ShippedAmt);
	}

	/** Get ShippedAmt.
		@return ShippedAmt
	  */
	public BigDecimal getShippedAmt () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_ShippedAmt);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set ShippedQty.
		@param ShippedQty 
		ShippedQty
	  */
	public void setShippedQty (BigDecimal ShippedQty)
	{
		set_ValueNoCheck (COLUMNNAME_ShippedQty, ShippedQty);
	}

	/** Get ShippedQty.
		@return ShippedQty
	  */
	public BigDecimal getShippedQty () 
	{
		BigDecimal bd = (BigDecimal)get_Value(COLUMNNAME_ShippedQty);
		if (bd == null)
			 return Env.ZERO;
		return bd;
	}

	/** Set Immutable Universally Unique Identifier.
		@param UUID 
		Immutable Universally Unique Identifier
	  */
	public void setUUID (String UUID)
	{
		set_Value (COLUMNNAME_UUID, UUID);
	}

	/** Get Immutable Universally Unique Identifier.
		@return Immutable Universally Unique Identifier
	  */
	public String getUUID () 
	{
		return (String)get_Value(COLUMNNAME_UUID);
	}

}
