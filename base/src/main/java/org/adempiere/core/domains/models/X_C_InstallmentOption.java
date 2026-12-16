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

import java.sql.ResultSet;
import java.util.Properties;
import org.compiere.model.I_Persistent;
import org.compiere.model.MTable;
import org.compiere.model.PO;
import org.compiere.model.POInfo;
import org.compiere.util.KeyNamePair;

/** Generated Model for C_InstallmentOption
 *  @author Adempiere (generated) 
 *  @version Release 3.9.4 - $Id$ */
public class X_C_InstallmentOption extends PO implements I_C_InstallmentOption, I_Persistent 
{

	/**
	 *
	 */
	private static final long serialVersionUID = 20261204L;

    /** Standard Constructor */
    public X_C_InstallmentOption (Properties ctx, int C_InstallmentOption_ID, String trxName)
    {
      super (ctx, C_InstallmentOption_ID, trxName);
      /** if (C_InstallmentOption_ID == 0)
        {
			setC_InstallmentGroup_ID (0);
			setC_InstallmentOption_ID (0);
			setInstallments (0);
// 1
			setName (null);
			setValue (null);
        } */
    }

    /** Load Constructor */
    public X_C_InstallmentOption (Properties ctx, ResultSet rs, String trxName)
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
      StringBuffer sb = new StringBuffer ("X_C_InstallmentOption[")
        .append(get_ID()).append("]");
      return sb.toString();
    }

	public org.adempiere.core.domains.models.I_C_InstallmentGroup getC_InstallmentGroup() throws RuntimeException
    {
		return (org.adempiere.core.domains.models.I_C_InstallmentGroup)MTable.get(getCtx(), org.adempiere.core.domains.models.I_C_InstallmentGroup.Table_Name)
			.getPO(getC_InstallmentGroup_ID(), get_TrxName());	}

	/** Set Installment Group.
		@param C_InstallmentGroup_ID 
		Group of installment options that can be offered by a store payment method
	  */
	public void setC_InstallmentGroup_ID (int C_InstallmentGroup_ID)
	{
		if (C_InstallmentGroup_ID < 1) 
			set_ValueNoCheck (COLUMNNAME_C_InstallmentGroup_ID, null);
		else 
			set_ValueNoCheck (COLUMNNAME_C_InstallmentGroup_ID, Integer.valueOf(C_InstallmentGroup_ID));
	}

	/** Get Installment Group.
		@return Group of installment options that can be offered by a store payment method
	  */
	public int getC_InstallmentGroup_ID () 
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_C_InstallmentGroup_ID);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}

	/** Set Installment Option.
		@param C_InstallmentOption_ID 
		Installment option used to charge a payment in installments
	  */
	public void setC_InstallmentOption_ID (int C_InstallmentOption_ID)
	{
		if (C_InstallmentOption_ID < 1) 
			set_ValueNoCheck (COLUMNNAME_C_InstallmentOption_ID, null);
		else 
			set_ValueNoCheck (COLUMNNAME_C_InstallmentOption_ID, Integer.valueOf(C_InstallmentOption_ID));
	}

	/** Get Installment Option.
		@return Installment option used to charge a payment in installments
	  */
	public int getC_InstallmentOption_ID () 
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_C_InstallmentOption_ID);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}

	/** Set Installment Plan.
		@param InstallmentPlan 
		Plan number sent to the payment processor for installment payments (0 = default plan)
	  */
	public void setInstallmentPlan (int InstallmentPlan)
	{
		set_Value (COLUMNNAME_InstallmentPlan, Integer.valueOf(InstallmentPlan));
	}

	/** Get Installment Plan.
		@return Plan number sent to the payment processor for installment payments (0 = default plan)
	  */
	public int getInstallmentPlan () 
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_InstallmentPlan);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}

	/** Set Installments.
		@param Installments 
		Number of installments the payment is split into
	  */
	public void setInstallments (int Installments)
	{
		set_Value (COLUMNNAME_Installments, Integer.valueOf(Installments));
	}

	/** Get Installments.
		@return Number of installments the payment is split into
	  */
	public int getInstallments () 
	{
		Integer ii = (Integer)get_Value(COLUMNNAME_Installments);
		if (ii == null)
			 return 0;
		return ii.intValue();
	}

	/** Set Name.
		@param Name 
		Alphanumeric identifier of the entity
	  */
	public void setName (String Name)
	{
		set_Value (COLUMNNAME_Name, Name);
	}

	/** Get Name.
		@return Alphanumeric identifier of the entity
	  */
	public String getName () 
	{
		return (String)get_Value(COLUMNNAME_Name);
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

	/** Set Search Key.
		@param Value 
		Search key for the record in the format required - must be unique
	  */
	public void setValue (String Value)
	{
		set_Value (COLUMNNAME_Value, Value);
	}

	/** Get Search Key.
		@return Search key for the record in the format required - must be unique
	  */
	public String getValue () 
	{
		return (String)get_Value(COLUMNNAME_Value);
	}

    /** Get Record ID/ColumnName
        @return ID/ColumnName pair
      */
    public KeyNamePair getKeyNamePair() 
    {
        return new KeyNamePair(get_ID(), getValue());
    }
}