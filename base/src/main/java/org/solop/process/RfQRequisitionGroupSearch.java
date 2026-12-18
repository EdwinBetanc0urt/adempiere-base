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

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.adempiere.exceptions.DBException;
import org.compiere.model.MRole;
import org.compiere.util.DB;
import org.compiere.util.Env;

/**
 * 	Search the completed requisition lines that are not quoted yet and group them by product, unit of measure
 * 	and warehouse in T_RfQRequisitionGroup (with the lines of each group in T_RfQRequisitionGroupLine), for the
 * 	browser that creates RfQ lines from requisitions
 *  @author Gabriel Escalona, Solop <a href="http://www.solopsoftware.com">solopsoftware.com</a>
 */
public class RfQRequisitionGroupSearch extends RfQRequisitionGroupSearchAbstract {

	private static final String GROUP_TABLE = "T_RfQRequisitionGroup";
	private static final String GROUP_LINE_TABLE = "T_RfQRequisitionGroupLine";

	@Override
	protected String doIt() throws Exception {
		deleteOldRows();
		Map<GroupKey, List<RequisitionLineCandidate>> groups = getGroups();
		groups.forEach(this::insertGroup);
		return "@Created@ " + groups.size();
	}

	private void deleteOldRows() {
		String obsolete = "(AD_PInstance_ID = ? OR Created < (now() - INTERVAL '1 day'))";
		DB.executeUpdateEx("DELETE FROM " + GROUP_LINE_TABLE + " WHERE " + obsolete,
				new Object[]{getAD_PInstance_ID()}, get_TrxName());
		DB.executeUpdateEx("DELETE FROM " + GROUP_TABLE + " WHERE " + obsolete,
				new Object[]{getAD_PInstance_ID()}, get_TrxName());
	}

	private Map<GroupKey, List<RequisitionLineCandidate>> getGroups() {
		List<Object> parameters = new ArrayList<>();
		StringBuilder sql = new StringBuilder("SELECT rl.M_RequisitionLine_ID, rl.M_Requisition_ID, rl.M_Product_ID,"
				+ " COALESCE(rl.C_UOM_ID, p.C_UOM_ID), r.M_Warehouse_ID, rl.Qty, r.DateRequired"
				+ " FROM M_Requisition r"
				+ " INNER JOIN M_RequisitionLine rl ON (rl.M_Requisition_ID = r.M_Requisition_ID)"
				+ " INNER JOIN M_Product p ON (p.M_Product_ID = rl.M_Product_ID)"
				+ " WHERE r.AD_Client_ID = ?"
				+ " AND r.DocStatus = 'CO'"
				+ " AND rl.IsActive = 'Y'"
				+ " AND rl.C_RfQLine_ID IS NULL"
				+ " AND rl.C_OrderLine_ID IS NULL"
				+ " AND rl.Qty > 0");
		parameters.add(Env.getAD_Client_ID(getCtx()));
		if (getOrgId() > 0) {
			sql.append(" AND rl.AD_Org_ID = ?");
			parameters.add(getOrgId());
		}
		if (getWarehouseId() > 0) {
			sql.append(" AND r.M_Warehouse_ID = ?");
			parameters.add(getWarehouseId());
		}
		if (getRequisitionId() > 0) {
			sql.append(" AND r.M_Requisition_ID = ?");
			parameters.add(getRequisitionId());
		}
		if (getRequestId() > 0) {
			sql.append(" AND (rl.R_Request_ID = ? OR r.R_Request_ID = ?)");
			parameters.add(getRequestId());
			parameters.add(getRequestId());
		}
		if (getProductId() > 0) {
			sql.append(" AND rl.M_Product_ID = ?");
			parameters.add(getProductId());
		}
		if (getProductCategoryId() > 0) {
			sql.append(" AND p.M_Product_Category_ID = ?");
			parameters.add(getProductCategoryId());
		}
		if (getRfQTopicId() > 0) {
			String topicRestriction = "SELECT 1 FROM C_RfQ_TopicSubscriberOnly so"
					+ " INNER JOIN C_RfQ_TopicSubscriber s ON (s.C_RfQ_TopicSubscriber_ID = so.C_RfQ_TopicSubscriber_ID)"
					+ " WHERE s.C_RfQ_Topic_ID = ? AND s.IsActive = 'Y' AND so.IsActive = 'Y'";
			sql.append(" AND (NOT EXISTS (").append(topicRestriction).append(")")
					.append(" OR EXISTS (").append(topicRestriction)
					.append(" AND (so.M_Product_ID = rl.M_Product_ID OR so.M_Product_Category_ID = p.M_Product_Category_ID)))");
			parameters.add(getRfQTopicId());
			parameters.add(getRfQTopicId());
		}
		if (getDateRequired() != null) {
			sql.append(" AND TRUNC(r.DateRequired) >= TRUNC(?)");
			parameters.add(getDateRequired());
		}
		if (getDateRequiredTo() != null) {
			sql.append(" AND TRUNC(r.DateRequired) <= TRUNC(?)");
			parameters.add(getDateRequiredTo());
		}
		String accessSql = MRole.getDefault(getCtx(), false)
				.addAccessSQL(sql.toString(), "r", MRole.SQL_FULLYQUALIFIED, MRole.SQL_RO);
		Map<GroupKey, List<RequisitionLineCandidate>> groups = new LinkedHashMap<>();
		try (PreparedStatement statement = DB.prepareStatement(accessSql
				+ " ORDER BY rl.M_Product_ID, r.M_Warehouse_ID, r.DateRequired, rl.M_RequisitionLine_ID", get_TrxName())) {
			DB.setParameters(statement, parameters);
			try (ResultSet resultSet = statement.executeQuery()) {
				while (resultSet.next()) {
					GroupKey key = new GroupKey(resultSet.getInt(3), resultSet.getInt(4), resultSet.getInt(5));
					groups.computeIfAbsent(key, newKey -> new ArrayList<>())
							.add(new RequisitionLineCandidate(resultSet.getInt(1), resultSet.getInt(2),
									resultSet.getBigDecimal(6), resultSet.getTimestamp(7)));
				}
			}
		} catch (Exception e) {
			throw new DBException(e, accessSql);
		}
		return groups;
	}

	private void insertGroup(GroupKey key, List<RequisitionLineCandidate> lines) {
		int clientId = Env.getAD_Client_ID(getCtx());
		int orgId = Math.max(getOrgId(), 0);
		int userId = getAD_User_ID();
		int groupId = DB.getNextID(clientId, GROUP_TABLE, get_TrxName());
		BigDecimal quantity = lines.stream().map(RequisitionLineCandidate::quantity)
				.filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
		Timestamp dateRequired = lines.stream().map(RequisitionLineCandidate::dateRequired)
				.filter(Objects::nonNull).min(Timestamp::compareTo).orElse(null);
		long requisitionCount = lines.stream().map(RequisitionLineCandidate::requisitionId).distinct().count();
		DB.executeUpdateEx("INSERT INTO " + GROUP_TABLE + " (T_RfQRequisitionGroup_ID, AD_PInstance_ID,"
						+ " AD_Client_ID, AD_Org_ID, IsActive, Created, CreatedBy, Updated, UpdatedBy, UUID,"
						+ " M_Product_ID, C_UOM_ID, M_Warehouse_ID, Qty, DateRequired,"
						+ " RequisitionLineCount, RequisitionCount, M_Requisition_ID, R_Request_ID, C_RfQ_Topic_ID)"
						+ " VALUES (?, ?, ?, ?, 'Y', now(), ?, now(), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
				new Object[]{groupId, getAD_PInstance_ID(), clientId, orgId, userId, userId,
						UUID.randomUUID().toString(), key.productId(), key.uomId(), key.warehouseId(), quantity,
						dateRequired, lines.size(), (int) requisitionCount,
						nullIfEmpty(getRequisitionId()), nullIfEmpty(getRequestId()), nullIfEmpty(getRfQTopicId())},
				get_TrxName());
		lines.forEach(line -> DB.executeUpdateEx("INSERT INTO " + GROUP_LINE_TABLE
						+ " (T_RfQRequisitionGroupLine_ID, AD_PInstance_ID, T_RfQRequisitionGroup_ID,"
						+ " AD_Client_ID, AD_Org_ID, IsActive, Created, CreatedBy, Updated, UpdatedBy, UUID,"
						+ " M_Requisition_ID, M_RequisitionLine_ID, Qty)"
						+ " VALUES (?, ?, ?, ?, ?, 'Y', now(), ?, now(), ?, ?, ?, ?, ?)",
				new Object[]{DB.getNextID(clientId, GROUP_LINE_TABLE, get_TrxName()), getAD_PInstance_ID(), groupId,
						clientId, orgId, userId, userId, UUID.randomUUID().toString(),
						line.requisitionId(), line.requisitionLineId(), line.quantity()},
				get_TrxName()));
	}

	private static Object nullIfEmpty(int id) {
		return id > 0 ? id : null;
	}

	private static final class GroupKey {
		private final int productId;
		private final int uomId;
		private final int warehouseId;

		private GroupKey(int productId, int uomId, int warehouseId) {
			this.productId = productId;
			this.uomId = uomId;
			this.warehouseId = warehouseId;
		}

		private int productId() {
			return productId;
		}

		private int uomId() {
			return uomId;
		}

		private int warehouseId() {
			return warehouseId;
		}

		@Override
		public boolean equals(Object other) {
			if (this == other) {
				return true;
			}
			if (!(other instanceof GroupKey)) {
				return false;
			}
			GroupKey key = (GroupKey) other;
			return productId == key.productId && uomId == key.uomId && warehouseId == key.warehouseId;
		}

		@Override
		public int hashCode() {
			return Objects.hash(productId, uomId, warehouseId);
		}
	}

	private static final class RequisitionLineCandidate {
		private final int requisitionLineId;
		private final int requisitionId;
		private final BigDecimal quantity;
		private final Timestamp dateRequired;

		private RequisitionLineCandidate(int requisitionLineId, int requisitionId, BigDecimal quantity,
				Timestamp dateRequired) {
			this.requisitionLineId = requisitionLineId;
			this.requisitionId = requisitionId;
			this.quantity = quantity;
			this.dateRequired = dateRequired;
		}

		private int requisitionLineId() {
			return requisitionLineId;
		}

		private int requisitionId() {
			return requisitionId;
		}

		private BigDecimal quantity() {
			return quantity;
		}

		private Timestamp dateRequired() {
			return dateRequired;
		}
	}
}
