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
package org.compiere.process;

import java.math.BigDecimal;
import java.sql.Timestamp;

import org.adempiere.exceptions.AdempiereException;
import org.compiere.model.MBPartner;
import org.compiere.model.MOrder;
import org.compiere.model.MOrderLine;
import org.compiere.model.MOrgInfo;
import org.compiere.model.MRfQ;
import org.compiere.model.MRfQResponse;
import org.compiere.model.MRfQResponseLine;
import org.compiere.model.MRfQResponseLineQty;
import org.compiere.model.MWarehouse;
import org.compiere.util.Util;

/**
 * 	Create RfQ PO.
 *	Create purchase order(s) for the resonse(s) and lines marked as
 *	Selected Winner using the selected Purchase Quantity (in RfQ Line Quantity)
 *
 *  @author Jorg Janke
 *  @version $Id: RfQCreatePO.java,v 1.2 2006/07/30 00:51:02 jjanke Exp $
 *
 *  @author Teo Sarca, teo.sarca@gmail.com
 *  	<li>BF [ 2892588 ] Create PO from RfQ is not setting correct the price fields
 *  		https://sourceforge.net/tracker/?func=detail&aid=2892588&group_id=176962&atid=879332
 *  <li> Use the awarded quantity when the response line quantity has it, keep the references
 *  	to RfQ / RfQ line, use the RfQ organization, set the
 *  	promised date by line, skip responses with an active order and process the order with
 *  	the document action parameter
 */
public class RfQCreatePO extends RfQCreatePOAbstract {

	/**
	 * 	Process.
	 * 	Create purchase order(s) for the resonse(s) and lines marked as
	 * 	Selected Winner using the selected Purchase Quantity (in RfQ Line Quantity) .
	 * 	If a Response is marked as Selected Winner, all lines are created
	 * 	(and Selected Winner of other responses ignored).
	 * 	If there is no response marked as Selected Winner, the lines are used.
	 * 	Responses that already have an active order are skipped.
	 *	@return message
	 */
	protected String doIt () throws Exception {
		MRfQ rfq = new MRfQ (getCtx(), getRecord_ID(), get_TrxName());
		if (rfq.get_ID() == 0)
			throw new IllegalArgumentException("No RfQ found");
		log.info(rfq.toString());

		//	Complete
		MRfQResponse[] responses = rfq.getResponses(true, true);
		log.config("#Responses=" + responses.length);
		if (responses.length == 0)
			throw new IllegalArgumentException("No completed RfQ Responses found");

		//	Winner for entire RfQ
		for (int i = 0; i < responses.length; i++)
		{
			MRfQResponse response = responses[i];
			if (!response.isSelectedWinner())
				continue;
			if (hasActiveOrder(response))
				return "@C_Order_ID@ " + response.getC_Order().getDocumentNo();
			//
			MOrder order = createOrder(rfq, response);
			MRfQResponseLine[] lines = response.getLines(false);
			for (int j = 0; j < lines.length; j++)
			{
				//	Respones Line
				MRfQResponseLine line = lines[j];
				if (!line.isActive())
					continue;
				createOrderLines(order, line);
			}
			processOrder(order);
			response.setC_Order_ID(order.getC_Order_ID());
			response.saveEx();
			return order.getDocumentNo();
		}


		//	Selected Winner on Line Level
		int noOrders = 0;
		for (int i = 0; i < responses.length; i++)
		{
			MRfQResponse response = responses[i];
			if (hasActiveOrder(response))
			{
				addLog(0, null, null, "@C_Order_ID@ " + response.getC_Order().getDocumentNo()
					+ " (@C_BPartner_ID@ " + response.getC_BPartner().getName() + ")");
				continue;
			}
			MOrder order = null;
			//	For all Response Lines
			MRfQResponseLine[] lines = response.getLines(false);
			for (int j = 0; j < lines.length; j++)
			{
				MRfQResponseLine line = lines[j];
				if (!line.isActive() || !line.isSelectedWinner())
					continue;
				if (!hasQuantityToPurchase(line))
					continue;
				log.config("Line=" + line + ", Winner=" + response.getC_BPartner_ID());
				//	New Order
				if (order == null)
				{
					order = createOrder(rfq, response);
					noOrders++;
				}
				createOrderLines(order, line);
			}	//	for all Response Lines
			if (order != null)
			{
				processOrder(order);
				addLog(0, null, null, order.getDocumentNo());
				response.setC_Order_ID(order.getC_Order_ID());
				response.saveEx();
			}
		}

		return "#" + noOrders;
	}	//	doIt

	/**
	 * 	Verify if the response already has an order that is not voided or reversed
	 *	@param response response
	 *	@return true if it has an active order
	 */
	private boolean hasActiveOrder(MRfQResponse response)
	{
		if (response.getC_Order_ID() <= 0)
			return false;
		MOrder order = new MOrder(getCtx(), response.getC_Order_ID(), get_TrxName());
		if (order.get_ID() == 0)
			return false;
		return !MOrder.DOCSTATUS_Voided.equals(order.getDocStatus())
			&& !MOrder.DOCSTATUS_Reversed.equals(order.getDocStatus());
	}	//	hasActiveOrder

	/**
	 * 	Create the purchase order header for a response
	 *	@param rfq RfQ
	 *	@param response response
	 *	@return saved order
	 */
	private MOrder createOrder(MRfQ rfq, MRfQResponse response)
	{
		MBPartner bp = new MBPartner(getCtx(), response.getC_BPartner_ID(), get_TrxName());
		log.config("Winner=" + bp);
		MOrder order = new MOrder (getCtx(), 0, get_TrxName());
		if (rfq.getAD_Org_ID() > 0)
		{
			order.setAD_Org_ID(rfq.getAD_Org_ID());
			int warehouseId = getDefaultWarehouseId(rfq.getAD_Org_ID());
			if (warehouseId > 0)
				order.setM_Warehouse_ID(warehouseId);
		}
		order.setIsSOTrx(false);
		if (getDocTypeId() != 0)
			order.setC_DocTypeTarget_ID(getDocTypeId());
		else
			order.setC_DocTypeTarget_ID();
		order.setBPartner(bp);
		order.setC_BPartner_Location_ID(response.getC_BPartner_Location_ID());
		order.setSalesRep_ID(rfq.getSalesRep_ID());
		if (response.getDateWorkComplete() != null)
			order.setDatePromised(response.getDateWorkComplete());
		else if (rfq.getDateWorkComplete() != null)
			order.setDatePromised(rfq.getDateWorkComplete());
		order.setC_RfQ_ID(rfq.getC_RfQ_ID());
		order.saveEx();
		return order;
	}	//	createOrder

	/**
	 * 	Get the default warehouse of an organization
	 *	@param orgId organization
	 *	@return warehouse or 0
	 */
	private int getDefaultWarehouseId(int orgId)
	{
		MOrgInfo orgInfo = MOrgInfo.get(getCtx(), orgId, get_TrxName());
		if (orgInfo != null && orgInfo.getM_Warehouse_ID() > 0)
			return orgInfo.getM_Warehouse_ID();
		MWarehouse[] warehouses = MWarehouse.getForOrg(getCtx(), orgId);
		if (warehouses.length > 0)
			return warehouses[0].getM_Warehouse_ID();
		return 0;
	}	//	getDefaultWarehouseId

	/**
	 * 	Verify if a response line has some quantity to purchase
	 *	@param line response line
	 *	@return true if at least one purchase quantity is greater than zero
	 */
	private boolean hasQuantityToPurchase(MRfQResponseLine line)
	{
		MRfQResponseLineQty[] qtys = line.getQtys(false);
		for (int k = 0; k < qtys.length; k++)
		{
			BigDecimal quantity = getQuantityToPurchase(qtys[k]);
			if (quantity != null && quantity.signum() > 0)
				return true;
		}
		return false;
	}	//	hasQuantityToPurchase

	/**
	 * 	Get the quantity to purchase for a response line quantity:
	 * 	the awarded quantity when it is greater than zero, otherwise the RfQ purchase quantity
	 *	@param qty response line quantity
	 *	@return quantity or null if it is not a purchase quantity
	 */
	private BigDecimal getQuantityToPurchase(MRfQResponseLineQty qty)
	{
		if (!qty.getRfQLineQty().isActive() || !qty.getRfQLineQty().isPurchaseQty())
			return null;
		if (qty.getQtyAwarded().signum() > 0)
			return qty.getQtyAwarded();
		return qty.getRfQLineQty().getQty();
	}	//	getQuantityToPurchase

	/**
	 * 	Create the order lines of a response line
	 *	@param order order
	 *	@param line response line
	 */
	private void createOrderLines(MOrder order, MRfQResponseLine line)
	{
		MRfQResponseLineQty[] qtys = line.getQtys(false);
		//	Response Line Qty
		for (int k = 0; k < qtys.length; k++)
		{
			MRfQResponseLineQty qty = qtys[k];
			BigDecimal quantity = getQuantityToPurchase(qty);
			if (quantity == null || quantity.signum() <= 0)
				continue;
			//	Create PO Line for all Purchase Line Qtys
			MOrderLine ol = new MOrderLine (order);
			ol.setM_Product_ID(line.getRfQLine().getM_Product_ID(),
				qty.getRfQLineQty().getC_UOM_ID());
			ol.setDescription(line.getDescription());
			ol.setQty(quantity);
			Timestamp datePromised = line.getDateWorkComplete();
			if (datePromised != null)
				ol.setDatePromised(datePromised);
			ol.setC_RfQLine_ID(line.getC_RfQLine_ID());
			BigDecimal price = qty.getNetAmt();
			ol.setPrice();
			ol.setPrice(price);
			ol.saveEx();
		}
	}	//	createOrderLines

	/**
	 * 	Process the order with the document action parameter (empty keeps it as draft)
	 *	@param order order
	 */
	private void processOrder(MOrder order)
	{
		if (Util.isEmpty(getDocAction(), true))
			return;
		order.setDocAction(getDocAction());
		if (!order.processIt(getDocAction()))
			throw new AdempiereException(order.getDocumentNo() + ": " + order.getProcessMsg());
		order.saveEx();
	}	//	processOrder
}	//	RfQCreatePO
