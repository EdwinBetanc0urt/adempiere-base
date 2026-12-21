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
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.adempiere.exceptions.DBException;
import org.compiere.model.MOrgInfo;
import org.compiere.model.MRole;
import org.compiere.util.DB;
import org.compiere.util.Env;

/**
 * Search process of the "Receipt from Requisition" browse.
 * Builds one row per requisition line (branch) and purchase order line that come from the same RfQ line,
 * with the quantity to receive suggested by allocating the pending quantity of each order line
 * to the pending quantity of each requisition line, in order.
 */
public class RequisitionReceiptSearch extends RequisitionReceiptSearchAbstract {

	static final String TABLE_NAME = "T_RequisitionReceipt";
	static final String REQUISITION_LINE_COLUMN = "M_RequisitionLine_ID";
	static final String VOID_STATUS = "('VO','RE')";
	static final String DRAFT_STATUS = "('DR','IP','IN')";

	private final Map<Integer, Integer> warehouseByOrg = new HashMap<>();
	private int created = 0;

	@Override
	protected String doIt() throws Exception {
		deleteObsoleteRows(getAD_PInstance_ID(), get_TrxName());
		Map<Integer, List<Candidate>> candidatesByRfQLine = getCandidates();
		candidatesByRfQLine.values().forEach(this::allocateAndInsert);
		return "@Created@ " + created;
	}

	static void deleteObsoleteRows(int instanceId, String trxName) {
		DB.executeUpdateEx("DELETE FROM " + TABLE_NAME
						+ " WHERE AD_PInstance_ID = ? OR Created < (now() - INTERVAL '1 day')",
				new Object[]{instanceId}, trxName);
	}

	static String getReceivedQuantitySql(String requisitionLineAlias) {
		return "(SELECT COALESCE(SUM(iol.MovementQty), 0) FROM M_InOutLine iol"
				+ " INNER JOIN M_InOut io ON (io.M_InOut_ID = iol.M_InOut_ID)"
				+ " WHERE iol." + REQUISITION_LINE_COLUMN + " = " + requisitionLineAlias + ".M_RequisitionLine_ID"
				+ " AND io.DocStatus NOT IN " + VOID_STATUS + ")";
	}

	static String getDraftReceiptQuantitySql(String orderLineAlias) {
		return "(SELECT COALESCE(SUM(iol.MovementQty), 0) FROM M_InOutLine iol"
				+ " INNER JOIN M_InOut io ON (io.M_InOut_ID = iol.M_InOut_ID)"
				+ " WHERE iol.C_OrderLine_ID = " + orderLineAlias + ".C_OrderLine_ID"
				+ " AND io.DocStatus IN " + DRAFT_STATUS + ")";
	}

	private Map<Integer, List<Candidate>> getCandidates() {
		List<Object> parameters = new ArrayList<>();
		StringBuilder rowFilter = new StringBuilder("1 = 1");
		addRowFilters(rowFilter, parameters);
		List<Object> allParameters = new ArrayList<>(parameters);
		allParameters.add(Env.getAD_Client_ID(getCtx()));
		StringBuilder lineFilter = new StringBuilder(rowFilter);
		allParameters.addAll(parameters);
		String sql = "SELECT rl.M_RequisitionLine_ID, rl.M_Requisition_ID, COALESCE(rl.R_Request_ID, r.R_Request_ID),"
				+ " rl.AD_Org_ID, rl.M_Product_ID, p.C_UOM_ID, rl.Qty, " + getReceivedQuantitySql("rl") + ","
				+ " rfl.C_RfQ_ID, rl.C_RfQLine_ID, ol.C_Order_ID, ol.C_OrderLine_ID, o.C_BPartner_ID,"
				+ " ol.QtyOrdered, ol.QtyDelivered, " + getDraftReceiptQuantitySql("ol") + ","
				+ " CASE WHEN " + rowFilter + " THEN 'Y' ELSE 'N' END,"
				+ " CASE WHEN w.AD_Org_ID = rl.AD_Org_ID THEN w.M_Warehouse_ID ELSE 0 END"
				+ " FROM M_RequisitionLine rl"
				+ " INNER JOIN M_Requisition r ON (r.M_Requisition_ID = rl.M_Requisition_ID)"
				+ " LEFT JOIN M_Warehouse w ON (w.M_Warehouse_ID = r.M_Warehouse_ID)"
				+ " INNER JOIN M_Product p ON (p.M_Product_ID = rl.M_Product_ID)"
				+ " INNER JOIN C_RfQLine rfl ON (rfl.C_RfQLine_ID = rl.C_RfQLine_ID)"
				+ " INNER JOIN C_OrderLine ol ON (ol.C_RfQLine_ID = rl.C_RfQLine_ID AND ol.M_Product_ID = rl.M_Product_ID)"
				+ " INNER JOIN C_Order o ON (o.C_Order_ID = ol.C_Order_ID)"
				+ " WHERE r.AD_Client_ID = ?"
				+ " AND r.DocStatus IN ('CO','CL')"
				+ " AND rl.IsActive = 'Y'"
				+ " AND o.IsSOTrx = 'N'"
				+ " AND o.DocStatus = 'CO'"
				+ " AND ol.IsActive = 'Y'"
				+ " AND rl.C_RfQLine_ID IN (SELECT rl.C_RfQLine_ID FROM M_RequisitionLine rl"
				+ " INNER JOIN M_Requisition r ON (r.M_Requisition_ID = rl.M_Requisition_ID)"
				+ " INNER JOIN C_RfQLine rfl ON (rfl.C_RfQLine_ID = rl.C_RfQLine_ID)"
				+ " INNER JOIN C_OrderLine ol ON (ol.C_RfQLine_ID = rl.C_RfQLine_ID AND ol.M_Product_ID = rl.M_Product_ID)"
				+ " INNER JOIN C_Order o ON (o.C_Order_ID = ol.C_Order_ID)"
				+ " WHERE " + lineFilter + ")";
		String accessSql = MRole.getDefault(getCtx(), false)
				.addAccessSQL(sql, "rl", MRole.SQL_FULLYQUALIFIED, MRole.SQL_RO);
		Map<Integer, List<Candidate>> candidates = new LinkedHashMap<>();
		try (PreparedStatement statement = DB.prepareStatement(accessSql
				+ " ORDER BY rl.C_RfQLine_ID, r.DateRequired, rl.AD_Org_ID, rl.M_RequisitionLine_ID,"
				+ " o.DatePromised, ol.C_OrderLine_ID", get_TrxName())) {
			DB.setParameters(statement, allParameters);
			try (ResultSet resultSet = statement.executeQuery()) {
				while (resultSet.next()) {
					Candidate candidate = new Candidate(resultSet);
					candidates.computeIfAbsent(candidate.rfQLineId, key -> new ArrayList<>()).add(candidate);
				}
			}
		} catch (Exception e) {
			throw new DBException(e, accessSql);
		}
		return candidates;
	}

	private void addRowFilters(StringBuilder filter, List<Object> parameters) {
		addFilter(filter, parameters, "rl.AD_Org_ID", getOrgId());
		if (getRequestId() > 0) {
			filter.append(" AND COALESCE(rl.R_Request_ID, r.R_Request_ID) = ?");
			parameters.add(getRequestId());
		}
		addFilter(filter, parameters, "rl.M_Requisition_ID", getRequisitionId());
		addFilter(filter, parameters, "rl.M_RequisitionLine_ID", getRequisitionLineId());
		addFilter(filter, parameters, "rfl.C_RfQ_ID", getRfQId());
		addFilter(filter, parameters, "rl.C_RfQLine_ID", getRfQLineId());
		addFilter(filter, parameters, "ol.C_Order_ID", getOrderId());
		addFilter(filter, parameters, "o.C_BPartner_ID", getBusinessPartnerId());
		addFilter(filter, parameters, "ol.C_OrderLine_ID", getOrderLineId());
		addFilter(filter, parameters, "rl.M_Product_ID", getProductId());
	}

	private static void addFilter(StringBuilder filter, List<Object> parameters, String columnName, int value) {
		if (value > 0) {
			filter.append(" AND ").append(columnName).append(" = ?");
			parameters.add(value);
		}
	}

	private void allocateAndInsert(List<Candidate> candidates) {
		Map<Integer, BigDecimal> requisitionPending = new HashMap<>();
		Map<Integer, BigDecimal> orderPending = new HashMap<>();
		candidates.forEach(candidate -> {
			requisitionPending.putIfAbsent(candidate.requisitionLineId, candidate.getRequisitionPending());
			orderPending.putIfAbsent(candidate.orderLineId, candidate.getOrderPending());
		});
		candidates.forEach(candidate -> {
			BigDecimal requisitionAvailable = requisitionPending.get(candidate.requisitionLineId);
			BigDecimal orderAvailable = orderPending.get(candidate.orderLineId);
			BigDecimal allocated = requisitionAvailable.min(orderAvailable).max(Env.ZERO);
			requisitionPending.put(candidate.requisitionLineId, requisitionAvailable.subtract(allocated));
			orderPending.put(candidate.orderLineId, orderAvailable.subtract(allocated));
			if (candidate.isMatch
					&& candidate.getRequisitionPending().signum() > 0
					&& candidate.getOrderPending().signum() > 0) {
				insert(candidate, allocated);
			}
		});
	}

	private void insert(Candidate candidate, BigDecimal quantityToReceive) {
		int clientId = Env.getAD_Client_ID(getCtx());
		int userId = getAD_User_ID();
		int warehouseId = candidate.warehouseId > 0
				? candidate.warehouseId
				: warehouseByOrg.computeIfAbsent(candidate.orgId,
						orgId -> MOrgInfo.get(getCtx(), orgId, get_TrxName()).getM_Warehouse_ID());
		DB.executeUpdateEx("INSERT INTO " + TABLE_NAME + " (T_RequisitionReceipt_ID, AD_PInstance_ID,"
						+ " AD_Client_ID, AD_Org_ID, IsActive, Created, CreatedBy, Updated, UpdatedBy, UUID,"
						+ " R_Request_ID, M_Requisition_ID, M_RequisitionLine_ID, C_RfQ_ID, C_RfQLine_ID,"
						+ " C_Order_ID, C_OrderLine_ID, C_BPartner_ID, M_Product_ID, C_UOM_ID, M_Warehouse_ID,"
						+ " Qty, QtyReceived, QtyOrdered, QtyDelivered, QtyToReceive)"
						+ " VALUES (?, ?, ?, ?, 'Y', now(), ?, now(), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
				new Object[]{DB.getNextID(clientId, TABLE_NAME, get_TrxName()), getAD_PInstance_ID(),
						clientId, candidate.orgId, userId, userId, UUID.randomUUID().toString(),
						nullIfEmpty(candidate.requestId), candidate.requisitionId, candidate.requisitionLineId,
						candidate.rfQId, candidate.rfQLineId, candidate.orderId, candidate.orderLineId,
						candidate.businessPartnerId, candidate.productId, nullIfEmpty(candidate.uomId),
						nullIfEmpty(warehouseId), candidate.quantity, candidate.received, candidate.ordered,
						candidate.delivered, quantityToReceive},
				get_TrxName());
		created++;
	}

	private static Object nullIfEmpty(int id) {
		return id > 0 ? id : null;
	}

	private static BigDecimal valueOrZero(BigDecimal value) {
		return value == null ? Env.ZERO : value;
	}

	private static final class Candidate {
		private final int requisitionLineId;
		private final int requisitionId;
		private final int requestId;
		private final int orgId;
		private final int productId;
		private final int uomId;
		private final BigDecimal quantity;
		private final BigDecimal received;
		private final int rfQId;
		private final int rfQLineId;
		private final int orderId;
		private final int orderLineId;
		private final int businessPartnerId;
		private final BigDecimal ordered;
		private final BigDecimal delivered;
		private final BigDecimal draftReceived;
		private final boolean isMatch;
		private final int warehouseId;

		private Candidate(ResultSet resultSet) throws Exception {
			requisitionLineId = resultSet.getInt(1);
			requisitionId = resultSet.getInt(2);
			requestId = resultSet.getInt(3);
			orgId = resultSet.getInt(4);
			productId = resultSet.getInt(5);
			uomId = resultSet.getInt(6);
			quantity = valueOrZero(resultSet.getBigDecimal(7));
			received = valueOrZero(resultSet.getBigDecimal(8));
			rfQId = resultSet.getInt(9);
			rfQLineId = resultSet.getInt(10);
			orderId = resultSet.getInt(11);
			orderLineId = resultSet.getInt(12);
			businessPartnerId = resultSet.getInt(13);
			ordered = valueOrZero(resultSet.getBigDecimal(14));
			delivered = valueOrZero(resultSet.getBigDecimal(15));
			draftReceived = valueOrZero(resultSet.getBigDecimal(16));
			isMatch = "Y".equals(resultSet.getString(17));
			warehouseId = resultSet.getInt(18);
		}

		private BigDecimal getRequisitionPending() {
			return quantity.subtract(received).max(Env.ZERO);
		}

		private BigDecimal getOrderPending() {
			return ordered.subtract(delivered).subtract(draftReceived).max(Env.ZERO);
		}
	}
}
