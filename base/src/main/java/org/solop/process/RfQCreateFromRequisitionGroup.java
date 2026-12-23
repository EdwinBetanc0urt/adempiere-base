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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.adempiere.exceptions.AdempiereException;
import org.adempiere.exceptions.DBException;
import org.compiere.model.MRequisitionLine;
import org.compiere.model.MRfQ;
import org.compiere.model.MRfQLine;
import org.compiere.model.MRfQLineQty;
import org.compiere.util.DB;

/**
 * 	Create the lines of a Request for Quotation from the requisition groups selected in the browser: one RfQ line
 * 	per product and unit of measure (adding the quantity to the existing line when the RfQ already has it), and the
 * 	reference to that RfQ line in every requisition line of the group
 *  @author Gabriel Escalona, Solop <a href="http://www.solopsoftware.com">solopsoftware.com</a>
 */
public class RfQCreateFromRequisitionGroup extends RfQCreateFromRequisitionGroupAbstract {

	private MRfQ requestForQuotation;
	private final Map<String, MRfQLineQty> quantityByProductAndUom = new HashMap<>();
	private final AtomicInteger nextLineNo = new AtomicInteger(10);
	private int created = 0;
	private int updated = 0;
	private final Set<Integer> searchInstanceIds = new HashSet<>();

	@Override
	protected void prepare() {
		super.prepare();
		if (getRecord_ID() <= 0) {
			throw new AdempiereException("@C_RfQ_ID@ @NotFound@");
		}
	}

	@Override
	protected String doIt() throws Exception {
		requestForQuotation = new MRfQ(getCtx(), getRecord_ID(), get_TrxName());
		if (requestForQuotation.get_ID() <= 0) {
			throw new AdempiereException("@C_RfQ_ID@ @NotFound@");
		}
		if (requestForQuotation.isProcessed()) {
			throw new AdempiereException("@C_RfQ_ID@ @Processed@");
		}
		loadExistingLines();
		for (Integer groupId : getSelectionKeys()) {
			createFromGroup(groupId);
		}
		deleteSearchRows();
		return "@Created@ " + created + " / @Updated@ " + updated;
	}

	private void loadExistingLines() {
		Arrays.stream(requestForQuotation.getLines()).forEach(line -> {
			nextLineNo.set(Math.max(nextLineNo.get(), line.getLine() + 10));
			Arrays.stream(line.getQtys(true))
					.filter(MRfQLineQty::isActive)
					.filter(MRfQLineQty::isPurchaseQty)
					.forEach(quantity -> quantityByProductAndUom
							.putIfAbsent(key(line.getM_Product_ID(), quantity.getC_UOM_ID()), quantity));
		});
	}

	private void createFromGroup(int groupId) {
		int[] productAndUom = getProductAndUom(groupId);
		if (productAndUom == null) {
			return;
		}
		searchInstanceIds.add(productAndUom[2]);
		List<MRequisitionLine> freeLines = new ArrayList<>();
		BigDecimal quantity = BigDecimal.ZERO;
		for (int requisitionLineId : getRequisitionLineIds(groupId)) {
			MRequisitionLine requisitionLine = new MRequisitionLine(getCtx(), requisitionLineId, get_TrxName());
			if (requisitionLine.get_ID() <= 0 || requisitionLine.getC_RfQLine_ID() > 0) {
				continue;
			}
			freeLines.add(requisitionLine);
			quantity = quantity.add(requisitionLine.getQty());
		}
		if (freeLines.isEmpty() || quantity.signum() <= 0) {
			return;
		}
		MRfQLineQty lineQuantity = getOrCreateLineQuantity(productAndUom[0], productAndUom[1], quantity);
		for (MRequisitionLine requisitionLine : freeLines) {
			requisitionLine.setC_RfQLine_ID(lineQuantity.getC_RfQLine_ID());
			requisitionLine.saveEx();
		}
	}

	private MRfQLineQty getOrCreateLineQuantity(int productId, int uomId, BigDecimal quantity) {
		String key = key(productId, uomId);
		MRfQLineQty lineQuantity = quantityByProductAndUom.get(key);
		if (lineQuantity != null) {
			lineQuantity.setQty(lineQuantity.getQty().add(quantity));
			lineQuantity.saveEx();
			updated++;
			return lineQuantity;
		}
		MRfQLine line = new MRfQLine(requestForQuotation);
		line.setLine(nextLineNo.getAndAdd(10));
		line.setM_Product_ID(productId);
		line.saveEx();
		lineQuantity = new MRfQLineQty(line);
		lineQuantity.setC_UOM_ID(uomId);
		lineQuantity.setQty(quantity);
		lineQuantity.setIsPurchaseQty(true);
		lineQuantity.setIsRfQQty(true);
		lineQuantity.saveEx();
		quantityByProductAndUom.put(key, lineQuantity);
		created++;
		return lineQuantity;
	}

	private int[] getProductAndUom(int groupId) {
		String sql = "SELECT M_Product_ID, C_UOM_ID, AD_PInstance_ID FROM T_RfQRequisitionGroup"
				+ " WHERE T_RfQRequisitionGroup_ID = ? AND AD_PInstance_ID IS NOT NULL";
		try (PreparedStatement statement = DB.prepareStatement(sql, get_TrxName())) {
			statement.setInt(1, groupId);
			try (ResultSet resultSet = statement.executeQuery()) {
				if (resultSet.next()) {
					return new int[]{resultSet.getInt(1), resultSet.getInt(2), resultSet.getInt(3)};
				}
			}
		} catch (Exception e) {
			throw new DBException(e, sql);
		}
		return null;
	}

	private List<Integer> getRequisitionLineIds(int groupId) {
		String sql = "SELECT M_RequisitionLine_ID FROM T_RfQRequisitionGroupLine"
				+ " WHERE T_RfQRequisitionGroup_ID = ? ORDER BY M_RequisitionLine_ID";
		List<Integer> requisitionLineIds = new ArrayList<>();
		try (PreparedStatement statement = DB.prepareStatement(sql, get_TrxName())) {
			statement.setInt(1, groupId);
			try (ResultSet resultSet = statement.executeQuery()) {
				while (resultSet.next()) {
					requisitionLineIds.add(resultSet.getInt(1));
				}
			}
		} catch (Exception e) {
			throw new DBException(e, sql);
		}
		return requisitionLineIds;
	}

	private void deleteSearchRows() {
		for (Integer searchInstanceId : searchInstanceIds) {
			DB.executeUpdateEx("DELETE FROM T_RfQRequisitionGroupLine WHERE AD_PInstance_ID = ?",
					new Object[]{searchInstanceId}, get_TrxName());
			DB.executeUpdateEx("DELETE FROM T_RfQRequisitionGroup WHERE AD_PInstance_ID = ?",
					new Object[]{searchInstanceId}, get_TrxName());
		}
	}

	private static String key(int productId, int uomId) {
		return productId + "|" + uomId;
	}
}
