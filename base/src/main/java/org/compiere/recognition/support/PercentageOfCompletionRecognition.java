package org.compiere.recognition.support;

import org.adempiere.exceptions.AdempiereException;
import org.compiere.model.MCurrency;
import org.compiere.model.MInvoice;
import org.compiere.model.MOrder;
import org.compiere.model.MProjectProgress;
import org.compiere.model.MRevenueRecognitionPlan;
import org.compiere.model.MRevenueRecognitionRun;
import org.compiere.util.DB;
import org.compiere.util.DisplayType;
import org.compiere.util.Env;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * Percentage of Completion Recognition: recognizes the plan amount in proportion to the
 * progress of its project, read from the project progress history (C_ProjectProgress).
 * <p>
 * The amount recognized up to the run date is {@code TotalAmt * progress% / 100}, taken from the
 * last progress record of the project dated on or before the run. Each run recognizes the difference
 * between that amount and what the plan already recognized, so it works the same whether the
 * recognition reverses the previous run before processing or not.
 * @author Gabriel Escalona
 */
public class PercentageOfCompletionRecognition implements IRecognitionRevenue {

    @Override
    public String run(MRevenueRecognitionRun recognitionRun) {
        MRevenueRecognitionPlan recognitionPlan = recognitionRun.getRevenueRecognitionPlan();
        int projectId = getProjectId(recognitionPlan);
        if(projectId <= 0) {
            throw new AdempiereException("@C_Project_ID@ @NotFound@ @C_RevenueRecognition_Plan_ID@ " + recognitionPlan.getC_RevenueRecognition_Plan_ID());
        }
        MProjectProgress projectProgress = MProjectProgress.getLast(recognitionRun.getCtx(), projectId, recognitionRun.getDateDoc(), recognitionRun.get_TrxName());
        if(projectProgress == null) {
            throw new AdempiereException("@" + MProjectProgress.COLUMNNAME_C_ProjectProgress_ID + "@ @NotFound@ @C_Project_ID@ " + projectId + " @DateDoc@ " + DisplayType.getDateFormat(DisplayType.Date).format(recognitionRun.getDateDoc()));
        }
        BigDecimal progressPercent = getProgressPercent(projectProgress);
        BigDecimal amountToRecognize = getAmountToRecognize(recognitionPlan, recognitionRun, progressPercent);
        recognitionRun.setC_ProjectProgress_ID(projectProgress.getC_ProjectProgress_ID());
        recognitionRun.setRecognizedAmt(amountToRecognize);
        recognitionRun.setSourceRecognizedAmt(amountToRecognize);
        String documentNo = "";
        if(recognitionPlan.getC_Invoice_ID() > 0) {
            MInvoice invoice = (MInvoice) recognitionPlan.getC_Invoice();
            recognitionRun.setC_ConversionType_ID(invoice.getC_ConversionType_ID());
            documentNo = invoice.getDocumentNo();
        } else if(recognitionPlan.getC_Order_ID() > 0) {
            MOrder order = (MOrder) recognitionPlan.getC_Order();
            recognitionRun.setC_ConversionType_ID(order.getC_ConversionType_ID());
            documentNo = order.getDocumentNo();
        }
        recognitionRun.saveEx();
        return documentNo
                + " @" + MProjectProgress.COLUMNNAME_ProgressPercent + "@: " + DisplayType.getNumberFormat(DisplayType.Number).format(progressPercent)
                + " @RecognizedAmt@: " + DisplayType.getNumberFormat(DisplayType.Amount).format(amountToRecognize);
    }

    /**
     * Project of the plan, or of its order when the plan has none
     * @param recognitionPlan
     * @return project id or 0
     */
    private int getProjectId(MRevenueRecognitionPlan recognitionPlan) {
        if(recognitionPlan.getC_Project_ID() > 0) {
            return recognitionPlan.getC_Project_ID();
        }
        if(recognitionPlan.getC_Order_ID() > 0) {
            return recognitionPlan.getC_Order().getC_Project_ID();
        }
        return 0;
    }

    /**
     * Progress percent of the record, limited between 0 and 100
     * @param projectProgress
     * @return progress percent
     */
    private BigDecimal getProgressPercent(MProjectProgress projectProgress) {
        BigDecimal progressPercent = Optional.ofNullable(projectProgress.getProgressPercent()).orElse(Env.ZERO);
        if(progressPercent.signum() < 0) {
            return Env.ZERO;
        }
        if(progressPercent.compareTo(Env.ONEHUNDRED) > 0) {
            return Env.ONEHUNDRED;
        }
        return progressPercent;
    }

    /**
     * Amount recognized up to the run date less the amount already recognized by the other runs of the plan.
     * Reversed runs and their reversals cancel each other out in the sum.
     * @param recognitionPlan
     * @param recognitionRun
     * @param progressPercent
     * @return amount to recognize in this run
     */
    private BigDecimal getAmountToRecognize(MRevenueRecognitionPlan recognitionPlan, MRevenueRecognitionRun recognitionRun, BigDecimal progressPercent) {
        BigDecimal totalAmount = Optional.ofNullable(recognitionPlan.getTotalAmt()).orElse(Env.ZERO);
        BigDecimal amountToDate = totalAmount.multiply(progressPercent).divide(Env.ONEHUNDRED, MathContext.DECIMAL128);
        BigDecimal alreadyRecognized = Optional.ofNullable(DB.getSQLValueBD(recognitionRun.get_TrxName(),
                "SELECT SUM(RecognizedAmt) FROM C_RevenueRecognition_Run "
                        + "WHERE C_RevenueRecognition_Plan_ID = ? "
                        + "AND C_RevenueRecognition_Run_ID <> ? "
                        + "AND DocStatus IN ('CO', 'CL', 'RE', 'VO')",
                recognitionPlan.getC_RevenueRecognition_Plan_ID(), recognitionRun.getC_RevenueRecognition_Run_ID())).orElse(Env.ZERO);
        int precision = MCurrency.getStdPrecision(recognitionRun.getCtx(), recognitionPlan.getC_Currency_ID());
        return amountToDate.subtract(alreadyRecognized).setScale(precision, RoundingMode.HALF_UP);
    }
}
