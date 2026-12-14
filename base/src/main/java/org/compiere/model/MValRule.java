/******************************************************************************
 * Product: Adempiere ERP & CRM Smart Business Solution                       *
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
 * Copyright (C) 2003-2016 E.R.P. Consultores y Asociados, C.A.               *
 * All Rights Reserved.                                                       *
 * Contributor(s): Yamel Senih www.erpcya.com                                 *
 *****************************************************************************/
package org.compiere.model;

import java.sql.ResultSet;
import java.util.Properties;

import org.adempiere.core.domains.models.X_AD_Val_Rule;
import org.adempiere.exceptions.AdempiereException;
import org.compiere.util.CCache;


/**
 * Generated for use cache
 * @author Yamel Senih, ysenih@erpcya.com, ERPCyA http://www.erpcya.com
 *		<a href="https://github.com/adempiere/adempiere/issues/566">
 * 		@see FR [ 566 ] Process parameter don't have a parameter like only information</a>
 *
 */
public class MValRule extends X_AD_Val_Rule {

	/**
	 * 
	 */
	private static final long serialVersionUID = 4037593173381313147L;

	/**
	 * @param ctx
	 * @param AD_Val_Rule_ID
	 * @param trxName
	 */
	public MValRule(Properties ctx, int AD_Val_Rule_ID, String trxName) {
		super(ctx, AD_Val_Rule_ID, trxName);
	}

	/**
	 * @param ctx
	 * @param rs
	 * @param trxName
	 */
	public MValRule(Properties ctx, ResultSet rs, String trxName) {
		super(ctx, rs, trxName);
	}
	
	/**	Cache						*/
	private static CCache<Integer, MValRule>	s_cache	= new CCache<Integer, MValRule>(Table_Name, 20);
	
	/**
	 * Get Validatio Rule from Cache
	 * @param ctx
	 * @param valRuleId
	 * @return
	 */
	public static MValRule get (Properties ctx, int valRuleId) {
		MValRule retValue = s_cache.get(valRuleId);
		if (retValue != null)
			return retValue;
		retValue = new MValRule(ctx, valRuleId, null);
		if (retValue.get_ID () != 0)
			s_cache.put (valRuleId, retValue);
		return retValue;
	}	//	get

	/**
	 * Before Save: a validation rule must have code, an empty rule never filters the lookup.
	 * Not validated on direct load (migration, pack-in), so existing dictionary data is still applied.
	 * @param newRecord new
	 * @return true
	 */
	@Override
	protected boolean beforeSave(boolean newRecord) {
		if (isDirectLoad()) {
			return true;
		}
		String code = getCode();
		if (code == null || code.trim().isEmpty()) {
			throw new AdempiereException("@Code@ @IsMandatory@");
		}
		//	The validation code is parsed with Env.parseContext (MLookup, gRPC lookups), which:
		//	- does not support the @SQL= prefix (default value syntax)
		//	- returns the code without parsing when it has an odd number of @ (a literal @, e.g. an email)
		//	Only warnings: a literal @ without context variables (e.g. Email LIKE '%@%') is valid
		if (code.trim().matches("(?is)^@SQL\\s*=.*")) {
			log.warning("@Code@ of " + getName() + " starts with @SQL=, the default value syntax: "
				+ "a validation rule does not support it and its context variables are not parsed: " + code);
		} else {
			long atCount = code.chars().filter(character -> character == '@').count();
			if (atCount % 2 != 0) {
				log.warning("@Code@ of " + getName() + " has an odd number of @: Env.parseContext does not parse it, "
					+ "so none of its context variables is replaced (a variable may not be closed): " + code);
			}
		}
		return true;
	}	//	beforeSave
}
