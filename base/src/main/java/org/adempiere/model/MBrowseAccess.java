/******************************************************************************
 * Product: ADempiere ERP & CRM Smart Business Solution                       *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program; if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 *****************************************************************************/
package org.adempiere.model;

import java.sql.ResultSet;
import java.util.Properties;

import org.adempiere.core.domains.models.X_AD_Browse_Access;
import org.compiere.model.MRole;

/**
 * 	Role access to a smart browser.
 * 	Drops the cached role (and the roles that include it) when the access
 * 	changes, so the next load of the role reads the changed access.
 */
public class MBrowseAccess extends X_AD_Browse_Access
{
	private static final long serialVersionUID = 1L;

	/**
	 * 	Standard Constructor
	 *	@param ctx context
	 *	@param AD_Browse_Access_ID id
	 *	@param trxName transaction
	 */
	public MBrowseAccess (Properties ctx, int AD_Browse_Access_ID, String trxName)
	{
		super(ctx, AD_Browse_Access_ID, trxName);
	}	//	MBrowseAccess

	/**
	 * 	Load Constructor
	 *	@param ctx context
	 *	@param rs result set
	 *	@param trxName transaction
	 */
	public MBrowseAccess (Properties ctx, ResultSet rs, String trxName)
	{
		super(ctx, rs, trxName);
	}	//	MBrowseAccess

	/**
	 * 	After Save: drop the cached role (and the roles that include it)
	 *	@param newRecord new
	 *	@param success success
	 *	@return success
	 */
	@Override
	protected boolean afterSave(boolean newRecord, boolean success)
	{
		if (success) {
			MRole.removeFromCacheWithParentRoles(getAD_Role_ID(), get_TrxName());
		}
		return success;
	}	//	afterSave

	/**
	 * 	After Delete: drop the cached role (and the roles that include it)
	 *	@param success success
	 *	@return success
	 */
	@Override
	protected boolean afterDelete(boolean success)
	{
		if (success) {
			MRole.removeFromCacheWithParentRoles(getAD_Role_ID(), get_TrxName());
		}
		return success;
	}	//	afterDelete

}	//	MBrowseAccess
