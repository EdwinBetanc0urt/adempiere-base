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

package org.solop.process;

import org.compiere.process.SvrProcess;

/** Generated Process for (Requisition Receipt Search)
 *  @author ADempiere (generated)
 *  @version Release 3.9.4
 */
public abstract class RequisitionReceiptSearchAbstract extends SvrProcess {
	/** Process Value 	*/
	private static final String VALUE_FOR_PROCESS = "RequisitionReceiptSearch";
	/** Process Name 	*/
	private static final String NAME_FOR_PROCESS = "Requisition Receipt Search";
	/** Process Id 	*/
	private static final int ID_FOR_PROCESS = 2000319;
	/**	Parameter Name for Organization	*/
	public static final String AD_ORG_ID = "AD_Org_ID";
	/**	Parameter Name for Request	*/
	public static final String R_REQUEST_ID = "R_Request_ID";
	/**	Parameter Name for Requisition	*/
	public static final String M_REQUISITION_ID = "M_Requisition_ID";
	/**	Parameter Name for Requisition Line	*/
	public static final String M_REQUISITIONLINE_ID = "M_RequisitionLine_ID";
	/**	Parameter Name for RfQ	*/
	public static final String C_RFQ_ID = "C_RfQ_ID";
	/**	Parameter Name for RfQ Line	*/
	public static final String C_RFQLINE_ID = "C_RfQLine_ID";
	/**	Parameter Name for Purchase Order	*/
	public static final String C_ORDER_ID = "C_Order_ID";
	/**	Parameter Name for Business Partner 	*/
	public static final String C_BPARTNER_ID = "C_BPartner_ID";
	/**	Parameter Name for Order Line	*/
	public static final String C_ORDERLINE_ID = "C_OrderLine_ID";
	/**	Parameter Name for Product	*/
	public static final String M_PRODUCT_ID = "M_Product_ID";
	/**	Parameter Value for Organization	*/
	private int orgId;
	/**	Parameter Value for Request	*/
	private int requestId;
	/**	Parameter Value for Requisition	*/
	private int requisitionId;
	/**	Parameter Value for Requisition Line	*/
	private int requisitionLineId;
	/**	Parameter Value for RfQ	*/
	private int rfQId;
	/**	Parameter Value for RfQ Line	*/
	private int rfQLineId;
	/**	Parameter Value for Order	*/
	private int orderId;
	/**	Parameter Value for Business Partner 	*/
	private int businessPartnerId;
	/**	Parameter Value for Order Line	*/
	private int orderLineId;
	/**	Parameter Value for Product	*/
	private int productId;

	@Override
	protected void prepare() {
		orgId = getParameterAsInt(AD_ORG_ID);
		requestId = getParameterAsInt(R_REQUEST_ID);
		requisitionId = getParameterAsInt(M_REQUISITION_ID);
		requisitionLineId = getParameterAsInt(M_REQUISITIONLINE_ID);
		rfQId = getParameterAsInt(C_RFQ_ID);
		rfQLineId = getParameterAsInt(C_RFQLINE_ID);
		orderId = getParameterAsInt(C_ORDER_ID);
		businessPartnerId = getParameterAsInt(C_BPARTNER_ID);
		orderLineId = getParameterAsInt(C_ORDERLINE_ID);
		productId = getParameterAsInt(M_PRODUCT_ID);
	}

	/**	 Getter Parameter Value for Organization	*/
	protected int getOrgId() {
		return orgId;
	}

	/**	 Setter Parameter Value for Organization	*/
	protected void setOrgId(int orgId) {
		this.orgId = orgId;
	}

	/**	 Getter Parameter Value for Request	*/
	protected int getRequestId() {
		return requestId;
	}

	/**	 Setter Parameter Value for Request	*/
	protected void setRequestId(int requestId) {
		this.requestId = requestId;
	}

	/**	 Getter Parameter Value for Requisition	*/
	protected int getRequisitionId() {
		return requisitionId;
	}

	/**	 Setter Parameter Value for Requisition	*/
	protected void setRequisitionId(int requisitionId) {
		this.requisitionId = requisitionId;
	}

	/**	 Getter Parameter Value for Requisition Line	*/
	protected int getRequisitionLineId() {
		return requisitionLineId;
	}

	/**	 Setter Parameter Value for Requisition Line	*/
	protected void setRequisitionLineId(int requisitionLineId) {
		this.requisitionLineId = requisitionLineId;
	}

	/**	 Getter Parameter Value for RfQ	*/
	protected int getRfQId() {
		return rfQId;
	}

	/**	 Setter Parameter Value for RfQ	*/
	protected void setRfQId(int rfQId) {
		this.rfQId = rfQId;
	}

	/**	 Getter Parameter Value for RfQ Line	*/
	protected int getRfQLineId() {
		return rfQLineId;
	}

	/**	 Setter Parameter Value for RfQ Line	*/
	protected void setRfQLineId(int rfQLineId) {
		this.rfQLineId = rfQLineId;
	}

	/**	 Getter Parameter Value for Order	*/
	protected int getOrderId() {
		return orderId;
	}

	/**	 Setter Parameter Value for Order	*/
	protected void setOrderId(int orderId) {
		this.orderId = orderId;
	}

	/**	 Getter Parameter Value for Business Partner 	*/
	protected int getBusinessPartnerId() {
		return businessPartnerId;
	}

	/**	 Setter Parameter Value for Business Partner 	*/
	protected void setBusinessPartnerId(int businessPartnerId) {
		this.businessPartnerId = businessPartnerId;
	}

	/**	 Getter Parameter Value for Order Line	*/
	protected int getOrderLineId() {
		return orderLineId;
	}

	/**	 Setter Parameter Value for Order Line	*/
	protected void setOrderLineId(int orderLineId) {
		this.orderLineId = orderLineId;
	}

	/**	 Getter Parameter Value for Product	*/
	protected int getProductId() {
		return productId;
	}

	/**	 Setter Parameter Value for Product	*/
	protected void setProductId(int productId) {
		this.productId = productId;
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
