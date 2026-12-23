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
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.adempiere.exceptions.AdempiereException;
import org.compiere.model.MRfQ;
import org.compiere.model.MRfQLine;
import org.compiere.model.MRfQLineQty;
import org.compiere.model.MRfQResponse;
import org.compiere.model.MRfQResponseLine;
import org.compiere.model.MRfQResponseLineQty;
import org.compiere.util.Env;

/**
 * Select the RfQ winners awarding the purchase quantity of each line in cascade:
 * offers are ordered by net amount (same formula as RfQResponseRank), then by promised date
 * and then by the oldest response; each offer receives the minimum between its offered
 * quantity and the pending quantity until the line quantity is covered.
 */
public class RfQSelectWinner extends RfQSelectWinnerAbstract {

	public static final String COLUMNNAME_QtyOffered = "QtyOffered";
	public static final String COLUMNNAME_QtyAwarded = "QtyAwarded";
	private static final int INVALID_RANKING = 999;

	private final Map<Integer, MRfQResponse> completedResponses = new HashMap<>();
	private final Map<Integer, MRfQResponseLine> responseLines = new HashMap<>();
	private final Set<Integer> winnerResponseLineIds = new HashSet<>();

	@Override
	protected void prepare() {
		super.prepare();
		if (getRecord_ID() <= 0) {
			throw new AdempiereException("@C_RfQ_ID@ @NotFound@");
		}
	}

	@Override
	protected String doIt() throws Exception {
		MRfQ rfq = new MRfQ(getCtx(), getRecord_ID(), get_TrxName());
		if (rfq.get_ID() <= 0) {
			throw new AdempiereException("@C_RfQ_ID@ @NotFound@");
		}
		resetPreviousAwards(rfq);
		Arrays.stream(rfq.getResponses(true, true))
				.forEach(response -> completedResponses.put(response.getC_RfQResponse_ID(), response));
		if (completedResponses.isEmpty()) {
			throw new AdempiereException("@C_RfQResponse_ID@ @NotFound@");
		}
		int awardedLines = 0;
		for (MRfQLine rfqLine : rfq.getLines()) {
			if (!rfqLine.isActive()) {
				continue;
			}
			for (MRfQLineQty rfqLineQty : rfqLine.getQtys()) {
				if (!rfqLineQty.isActive() || !rfqLineQty.isPurchaseQty()) {
					continue;
				}
				if (awardLineQuantity(rfqLine, rfqLineQty)) {
					awardedLines++;
				}
			}
		}
		for (Integer responseLineId : winnerResponseLineIds) {
			MRfQResponseLine responseLine = getResponseLine(responseLineId);
			responseLine.setIsSelectedWinner(true);
			responseLine.saveEx();
		}
		return "@C_RfQLine_ID@ " + awardedLines + " - @C_RfQResponseLine_ID@ @IsSelectedWinner@ " + winnerResponseLineIds.size();
	}

	private void resetPreviousAwards(MRfQ rfq) {
		for (MRfQResponse response : rfq.getResponses(false, false)) {
			if (response.isSelectedWinner()) {
				response.setIsSelectedWinner(false);
				response.saveEx();
			}
			for (MRfQResponseLine responseLine : response.getLines(true)) {
				if (responseLine.isSelectedWinner()) {
					responseLine.setIsSelectedWinner(false);
					responseLine.saveEx();
				}
				for (MRfQResponseLineQty responseLineQty : responseLine.getQtys(true)) {
					BigDecimal awarded = getQuantity(responseLineQty, COLUMNNAME_QtyAwarded);
					if (awarded.signum() != 0) {
						responseLineQty.set_ValueOfColumn(COLUMNNAME_QtyAwarded, Env.ZERO);
						responseLineQty.saveEx();
					}
				}
			}
		}
	}

	private boolean awardLineQuantity(MRfQLine rfqLine, MRfQLineQty rfqLineQty) {
		List<MRfQResponseLineQty> candidates = new ArrayList<>();
		for (MRfQResponseLineQty responseLineQty : rfqLineQty.getResponseQtys(false)) {
			MRfQResponseLine responseLine = getResponseLine(responseLineQty.getC_RfQResponseLine_ID());
			if (!completedResponses.containsKey(responseLine.getC_RfQResponse_ID())) {
				continue;
			}
			if (!responseLine.isActive()
					|| !responseLineQty.isValidAmt()
					|| getQuantity(responseLineQty, COLUMNNAME_QtyOffered).signum() <= 0) {
				responseLineQty.setRanking(INVALID_RANKING);
				responseLineQty.saveEx();
				continue;
			}
			candidates.add(responseLineQty);
		}
		if (candidates.isEmpty()) {
			addLog("@C_RfQLine_ID@ " + rfqLine.getLine() + ": @NoVendorForProduct@");
			return false;
		}
		candidates.sort(getOfferComparator());
		rfqLineQty.setBestResponseAmt(candidates.get(0).getNetAmt());
		rfqLineQty.saveEx();
		BigDecimal pending = rfqLineQty.getQty() == null ? Env.ZERO : rfqLineQty.getQty();
		int ranking = 1;
		for (MRfQResponseLineQty candidate : candidates) {
			BigDecimal awarded = Env.ZERO;
			if (pending.signum() > 0) {
				awarded = getQuantity(candidate, COLUMNNAME_QtyOffered).min(pending);
				pending = pending.subtract(awarded);
			}
			candidate.setRanking(ranking++);
			candidate.set_ValueOfColumn(COLUMNNAME_QtyAwarded, awarded);
			candidate.saveEx();
			if (awarded.signum() > 0) {
				winnerResponseLineIds.add(candidate.getC_RfQResponseLine_ID());
			}
		}
		if (pending.signum() > 0) {
			addLog("@C_RfQLine_ID@ " + rfqLine.getLine() + ": @QtyAwarded@ < @Qty@ (@Pending@ " + pending + ")");
		}
		return true;
	}

	private Comparator<MRfQResponseLineQty> getOfferComparator() {
		return Comparator.comparing(MRfQResponseLineQty::getNetAmt)
				.thenComparing(responseLineQty -> getResponseLine(responseLineQty.getC_RfQResponseLine_ID()).getDateWorkComplete(),
						Comparator.nullsLast(Comparator.<Timestamp>naturalOrder()))
				.thenComparing(responseLineQty -> getResponse(responseLineQty).getCreated())
				.thenComparingInt(responseLineQty -> getResponse(responseLineQty).getC_RfQResponse_ID());
	}

	private MRfQResponse getResponse(MRfQResponseLineQty responseLineQty) {
		return completedResponses.get(getResponseLine(responseLineQty.getC_RfQResponseLine_ID()).getC_RfQResponse_ID());
	}

	private MRfQResponseLine getResponseLine(int responseLineId) {
		return responseLines.computeIfAbsent(responseLineId,
				id -> new MRfQResponseLine(getCtx(), id, get_TrxName()));
	}

	private BigDecimal getQuantity(MRfQResponseLineQty responseLineQty, String columnName) {
		Object value = responseLineQty.get_Value(columnName);
		return value instanceof BigDecimal ? (BigDecimal) value : Env.ZERO;
	}
}
