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
 * or via info@adempiere.net or http://www.adempiere.net/license.html         *
 *****************************************************************************/

package org.solop.process;

import java.sql.Timestamp;
import org.compiere.process.SvrProcess;

/** Generated Process for (RfQ Requisition Group Search)
 *  @author ADempiere (generated)
 *  @version Release 3.9.4
 */
public abstract class RfQRequisitionGroupSearchAbstract extends SvrProcess {
	/** Process Value 	*/
	private static final String VALUE_FOR_PROCESS = "RfQRequisitionGroupSearch";
	/** Process Name 	*/
	private static final String NAME_FOR_PROCESS = "RfQ Requisition Group Search";
	/** Process Id 	*/
	private static final int ID_FOR_PROCESS = 2000315;
	/**	Parameter Name for Organization	*/
	public static final String AD_ORG_ID = "AD_Org_ID";
	/**	Parameter Name for Warehouse	*/
	public static final String M_WAREHOUSE_ID = "M_Warehouse_ID";
	/**	Parameter Name for Requisition	*/
	public static final String M_REQUISITION_ID = "M_Requisition_ID";
	/**	Parameter Name for Request	*/
	public static final String R_REQUEST_ID = "R_Request_ID";
	/**	Parameter Name for Product	*/
	public static final String M_PRODUCT_ID = "M_Product_ID";
	/**	Parameter Name for Product Category	*/
	public static final String M_PRODUCT_CATEGORY_ID = "M_Product_Category_ID";
	/**	Parameter Name for RfQ Topic	*/
	public static final String C_RFQ_TOPIC_ID = "C_RfQ_Topic_ID";
	/**	Parameter Name for Date Required	*/
	public static final String DATEREQUIRED = "DateRequired";
	/**	Parameter Value for Organization	*/
	private int orgId;
	/**	Parameter Value for Warehouse	*/
	private int warehouseId;
	/**	Parameter Value for Requisition	*/
	private int requisitionId;
	/**	Parameter Value for Request	*/
	private int requestId;
	/**	Parameter Value for Product	*/
	private int productId;
	/**	Parameter Value for Product Category	*/
	private int productCategoryId;
	/**	Parameter Value for RfQ Topic	*/
	private int rfQTopicId;
	/**	Parameter Value for Date Required	*/
	private Timestamp dateRequired;
	/**	Parameter Value for Date Required(To)	*/
	private Timestamp dateRequiredTo;

	@Override
	protected void prepare() {
		orgId = getParameterAsInt(AD_ORG_ID);
		warehouseId = getParameterAsInt(M_WAREHOUSE_ID);
		requisitionId = getParameterAsInt(M_REQUISITION_ID);
		requestId = getParameterAsInt(R_REQUEST_ID);
		productId = getParameterAsInt(M_PRODUCT_ID);
		productCategoryId = getParameterAsInt(M_PRODUCT_CATEGORY_ID);
		rfQTopicId = getParameterAsInt(C_RFQ_TOPIC_ID);
		dateRequired = getParameterAsTimestamp(DATEREQUIRED);
		dateRequiredTo = getParameterToAsTimestamp(DATEREQUIRED);
	}

	/**	 Getter Parameter Value for Organization	*/
	protected int getOrgId() {
		return orgId;
	}

	/**	 Setter Parameter Value for Organization	*/
	protected void setOrgId(int orgId) {
		this.orgId = orgId;
	}

	/**	 Getter Parameter Value for Warehouse	*/
	protected int getWarehouseId() {
		return warehouseId;
	}

	/**	 Setter Parameter Value for Warehouse	*/
	protected void setWarehouseId(int warehouseId) {
		this.warehouseId = warehouseId;
	}

	/**	 Getter Parameter Value for Requisition	*/
	protected int getRequisitionId() {
		return requisitionId;
	}

	/**	 Setter Parameter Value for Requisition	*/
	protected void setRequisitionId(int requisitionId) {
		this.requisitionId = requisitionId;
	}

	/**	 Getter Parameter Value for Request	*/
	protected int getRequestId() {
		return requestId;
	}

	/**	 Setter Parameter Value for Request	*/
	protected void setRequestId(int requestId) {
		this.requestId = requestId;
	}

	/**	 Getter Parameter Value for Product	*/
	protected int getProductId() {
		return productId;
	}

	/**	 Setter Parameter Value for Product	*/
	protected void setProductId(int productId) {
		this.productId = productId;
	}

	/**	 Getter Parameter Value for Product Category	*/
	protected int getProductCategoryId() {
		return productCategoryId;
	}

	/**	 Setter Parameter Value for Product Category	*/
	protected void setProductCategoryId(int productCategoryId) {
		this.productCategoryId = productCategoryId;
	}

	/**	 Getter Parameter Value for RfQ Topic	*/
	protected int getRfQTopicId() {
		return rfQTopicId;
	}

	/**	 Setter Parameter Value for RfQ Topic	*/
	protected void setRfQTopicId(int rfQTopicId) {
		this.rfQTopicId = rfQTopicId;
	}

	/**	 Getter Parameter Value for Date Required	*/
	protected Timestamp getDateRequired() {
		return dateRequired;
	}

	/**	 Setter Parameter Value for Date Required	*/
	protected void setDateRequired(Timestamp dateRequired) {
		this.dateRequired = dateRequired;
	}

	/**	 Getter Parameter Value for Date Required(To)	*/
	protected Timestamp getDateRequiredTo() {
		return dateRequiredTo;
	}

	/**	 Setter Parameter Value for Date Required(To)	*/
	protected void setDateRequiredTo(Timestamp dateRequiredTo) {
		this.dateRequiredTo = dateRequiredTo;
	}

	/**	 Getter Parameter Value for Process ID	*/
	public static final int getProcessId() {
		return ID_FOR_PROCESS;
	}

	/**	 Getter Parameter Value for Process Value	*/
	public static final String getProcessValue() {
		return VALUE_FOR_PROCESS;
	}

	/**	 Getter Parameter Value for Process Name	*/
	public static final String getProcessName() {
		return NAME_FOR_PROCESS;
	}
}
