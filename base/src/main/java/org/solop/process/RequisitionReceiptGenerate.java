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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.exceptions.DBException;
import org.compiere.model.MDocType;
import org.compiere.model.MInOut;
import org.compiere.model.MInOutLine;
import org.compiere.model.MLocator;
import org.compiere.model.MOrder;
import org.compiere.model.MOrderLine;
import org.compiere.model.MOrg;
import org.compiere.model.MOrgInfo;
import org.compiere.model.MProduct;
import org.compiere.model.MRequisitionLine;
import org.compiere.model.MWarehouse;
import org.compiere.util.DB;
import org.compiere.util.Env;
import org.compiere.util.Util;

/**
 * Process of the "Receipt from Requisition" browse.
 * Generates one material receipt per purchase order and branch (organization of the requisition line)
 * with the selected quantities, linking each receipt line to its order line and requisition line.
 */
public class RequisitionReceiptGenerate extends RequisitionReceiptGenerateAbstract {

	private static final String QUANTITY_TO_RECEIVE = "RR_QtyToReceive";

	private final Map<String, MInOut> receipts = new LinkedHashMap<>();
	private final Map<Integer, BigDecimal> requisitionPending = new HashMap<>();
	private final Map<Integer, BigDecimal> orderPending = new HashMap<>();
	private final Set<Integer> searchInstances = new LinkedHashSet<>();
	private Timestamp movementDate;
	private int lines = 0;

	@Override
	protected String doIt() throws Exception {
		validateDocumentType();
		movementDate = Env.getContextAsDate(getCtx(), "#Date");
		if (movementDate == null) {
			movementDate = new Timestamp(System.currentTimeMillis());
		}
		List<Integer> keys = getSelectionKeys();
		if (keys == null || keys.isEmpty()) {
			throw new AdempiereException("@NoSelection@");
		}
		keys.forEach(this::receive);
		if (lines == 0) {
			throw new AdempiereException("@QtyToReceive@ = 0");
		}
		receipts.values().forEach(this::processReceipt);
		cleanTemporaryRows();
		return "@Created@ " + receipts.size() + " / @Lines@ " + lines;
	}

	private void validateDocumentType() {
		MDocType documentType = MDocType.get(getCtx(), getDocTypeId());
		if (documentType == null || documentType.getC_DocType_ID() <= 0
				|| !MDocType.DOCBASETYPE_MaterialReceipt.equals(documentType.getDocBaseType())
				|| documentType.isSOTrx()) {
			throw new AdempiereException("@C_DocType_ID@ @Invalid@");
		}
	}

	private void receive(Integer key) {
		ReceiptRow row = getRow(key);
		if (row == null) {
			return;
		}
		searchInstances.add(row.instanceId);
		BigDecimal quantity = getSelectionAsBigDecimal(key, QUANTITY_TO_RECEIVE);
		if (quantity == null) {
			quantity = row.quantityToReceive;
		}
		if (quantity == null || quantity.signum() <= 0) {
			return;
		}
		MOrderLine orderLine = new MOrderLine(getCtx(), row.orderLineId, get_TrxName());
		MRequisitionLine requisitionLine = new MRequisitionLine(getCtx(), row.requisitionLineId, get_TrxName());
		validateQuantity(quantity, requisitionLine, orderLine);
		MInOut receipt = getReceipt(row, orderLine);
		MInOutLine receiptLine = new MInOutLine(receipt);
		int locatorId = getLocatorId(receipt.getM_Warehouse_ID());
		receiptLine.setOrderLine(orderLine, locatorId, quantity);
		receiptLine.setQtyEntered(getQuantityEntered(orderLine, quantity));
		receiptLine.setMovementQty(quantity);
		receiptLine.set_ValueOfColumn(RequisitionReceiptSearch.REQUISITION_LINE_COLUMN, row.requisitionLineId);
		receiptLine.saveEx();
		lines++;
	}

	private void validateQuantity(BigDecimal quantity, MRequisitionLine requisitionLine, MOrderLine orderLine) {
		BigDecimal pendingForBranch = requisitionPending.computeIfAbsent(requisitionLine.getM_RequisitionLine_ID(),
				key -> requisitionLine.getQty().subtract(getReceivedQuantity(key)));
		BigDecimal pendingForOrder = orderPending.computeIfAbsent(orderLine.getC_OrderLine_ID(),
				key -> orderLine.getQtyOrdered().subtract(orderLine.getQtyDelivered()).subtract(getDraftQuantity(key)));
		String product = MProduct.get(getCtx(), orderLine.getM_Product_ID()).getValue();
		if (quantity.compareTo(pendingForBranch) > 0) {
			throw new AdempiereException("@QtyToReceive@ (" + quantity + ") > @QtyPending@ (" + pendingForBranch
					+ ") @M_RequisitionLine_ID@: " + product + " - "
					+ MOrg.get(getCtx(), requisitionLine.getAD_Org_ID()).getName());
		}
		if (quantity.compareTo(pendingForOrder) > 0) {
			throw new AdempiereException("@QtyToReceive@ (" + quantity + ") > @QtyPending@ (" + pendingForOrder
					+ ") @C_OrderLine_ID@: " + orderLine.getParent().getDocumentNo() + " - " + product);
		}
		requisitionPending.put(requisitionLine.getM_RequisitionLine_ID(), pendingForBranch.subtract(quantity));
		orderPending.put(orderLine.getC_OrderLine_ID(), pendingForOrder.subtract(quantity));
	}

	private BigDecimal getReceivedQuantity(int requisitionLineId) {
		BigDecimal received = DB.getSQLValueBD(get_TrxName(),
				"SELECT " + RequisitionReceiptSearch.getReceivedQuantitySql("rl")
						+ " FROM M_RequisitionLine rl WHERE rl.M_RequisitionLine_ID = ?", requisitionLineId);
		return received == null ? Env.ZERO : received;
	}

	private BigDecimal getDraftQuantity(int orderLineId) {
		BigDecimal draft = DB.getSQLValueBD(get_TrxName(),
				"SELECT " + RequisitionReceiptSearch.getDraftReceiptQuantitySql("ol")
						+ " FROM C_OrderLine ol WHERE ol.C_OrderLine_ID = ?", orderLineId);
		return draft == null ? Env.ZERO : draft;
	}

	private BigDecimal getQuantityEntered(MOrderLine orderLine, BigDecimal quantity) {
		MProduct product = orderLine.getProduct();
		if (product == null || orderLine.getC_UOM_ID() == product.getC_UOM_ID()
				|| orderLine.getQtyOrdered().signum() == 0) {
			return quantity;
		}
		return quantity.multiply(orderLine.getQtyEntered())
				.divide(orderLine.getQtyOrdered(), 12, RoundingMode.HALF_UP);
	}

	private MInOut getReceipt(ReceiptRow row, MOrderLine orderLine) {
		int warehouseId = row.warehouseId > 0
				? row.warehouseId
				: MOrgInfo.get(getCtx(), row.orgId, get_TrxName()).getM_Warehouse_ID();
		if (warehouseId <= 0) {
			throw new AdempiereException("@M_Warehouse_ID@ @NotFound@ @AD_Org_ID@: "
					+ MOrg.get(getCtx(), row.orgId).getName());
		}
		String key = orderLine.getC_Order_ID() + "|" + row.orgId + "|" + warehouseId;
		return receipts.computeIfAbsent(key, newKey -> {
			MOrder order = orderLine.getParent();
			MInOut receipt = new MInOut(order, getDocTypeId(), movementDate);
			receipt.setAD_Org_ID(row.orgId);
			receipt.setM_Warehouse_ID(warehouseId);
			receipt.saveEx();
			return receipt;
		});
	}

	private int getLocatorId(int warehouseId) {
		MLocator locator = MWarehouse.get(getCtx(), warehouseId).getDefaultLocator();
		if (locator == null || locator.getM_Locator_ID() <= 0) {
			throw new AdempiereException("@M_Locator_ID@ @NotFound@ @M_Warehouse_ID@: "
					+ MWarehouse.get(getCtx(), warehouseId).getName());
		}
		return locator.getM_Locator_ID();
	}

	private void processReceipt(MInOut receipt) {
		if (!Util.isEmpty(getDocAction(), true)) {
			if (!receipt.processIt(getDocAction())) {
				throw new AdempiereException("@Error@ " + receipt.getDocumentNo() + ": " + receipt.getProcessMsg());
			}
			receipt.saveEx();
		}
		addLog(receipt.getM_InOut_ID(), receipt.getMovementDate(), null,
				receipt.getDocumentNo() + " - " + MOrg.get(getCtx(), receipt.getAD_Org_ID()).getName());
	}

	private void cleanTemporaryRows() {
		searchInstances.stream().filter(Objects::nonNull).filter(instanceId -> instanceId > 0)
				.forEach(instanceId -> RequisitionReceiptSearch.deleteObsoleteRows(instanceId, get_TrxName()));
	}

	private ReceiptRow getRow(int key) {
		String sql = "SELECT AD_PInstance_ID, AD_Org_ID, M_RequisitionLine_ID, C_OrderLine_ID, M_Warehouse_ID,"
				+ " QtyToReceive FROM " + RequisitionReceiptSearch.TABLE_NAME + " WHERE T_RequisitionReceipt_ID = ?";
		try (PreparedStatement statement = DB.prepareStatement(sql, get_TrxName())) {
			statement.setInt(1, key);
			try (ResultSet resultSet = statement.executeQuery()) {
				if (resultSet.next()) {
					return new ReceiptRow(resultSet.getInt(1), resultSet.getInt(2), resultSet.getInt(3),
							resultSet.getInt(4), resultSet.getInt(5), resultSet.getBigDecimal(6));
				}
			}
		} catch (Exception e) {
			throw new DBException(e, sql);
		}
		return null;
	}

	private static final class ReceiptRow {
		private final int instanceId;
		private final int orgId;
		private final int requisitionLineId;
		private final int orderLineId;
		private final int warehouseId;
		private final BigDecimal quantityToReceive;

		private ReceiptRow(int instanceId, int orgId, int requisitionLineId, int orderLineId, int warehouseId,
				BigDecimal quantityToReceive) {
			this.instanceId = instanceId;
			this.orgId = orgId;
			this.requisitionLineId = requisitionLineId;
			this.orderLineId = orderLineId;
			this.warehouseId = warehouseId;
			this.quantityToReceive = quantityToReceive;
		}
	}
}
