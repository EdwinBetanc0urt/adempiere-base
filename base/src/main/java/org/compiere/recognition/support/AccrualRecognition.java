package org.compiere.recognition.support;

import org.compiere.model.*;
import org.compiere.util.DisplayType;

import java.math.BigDecimal;
import java.math.MathContext;

/**
 * Accrual Recognition
 * @author Yamel Senih, yamel.senih@solopsoftware.com, Solop <a href="http://www.solopsoftware.com">http://www.solopsoftware.com</a>
 */
public class AccrualRecognition implements IRecognitionRevenue {
    @Override
    public String run(MRevenueRecognitionRun recognitionRun) {
        MRevenueRecognitionPlan recognitionPlan = recognitionRun.getRevenueRecognitionPlan();
        BigDecimal amountToRecognized = getAmountToRecognize(recognitionPlan);
        recognitionRun.setRecognizedAmt(amountToRecognized);
        recognitionRun.setSourceRecognizedAmt(amountToRecognized);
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
        return documentNo + " @RecognizedAmt@: " + DisplayType.getNumberFormat(DisplayType.Amount).format(amountToRecognized);
    }

    private BigDecimal getAmountToRecognize(MRevenueRecognitionPlan recognitionPlan) {
        MRevenueRecognition recognition = (MRevenueRecognition) recognitionPlan.getC_RevenueRecognition();
        int months = recognitionPlan.getRecognitionPlanQty();
        if(months <= 0) {
            months = 1;
        }
        BigDecimal recognitionAmount = recognitionPlan.getTotalAmt();
        if(recognition.isReverseBeforeProcess()) {
            return getAccumulatedAmount(recognitionAmount, months, recognitionPlan.getRecognizedRunQty() + 1);
        }
        return recognitionAmount.divide(BigDecimal.valueOf(months), MathContext.DECIMAL128);
    }

    /**
     * Amount accumulated up to the given month, never more than the total of the plan
     * @param totalAmount
     * @param months months of the plan
     * @param recognizedMonths months recognized including the current one
     * @return accumulated amount
     */
    static BigDecimal getAccumulatedAmount(BigDecimal totalAmount, int months, int recognizedMonths) {
        if(recognizedMonths >= months) {
            return totalAmount;
        }
        return totalAmount.divide(BigDecimal.valueOf(months), MathContext.DECIMAL128)
                .multiply(BigDecimal.valueOf(recognizedMonths));
    }
}
