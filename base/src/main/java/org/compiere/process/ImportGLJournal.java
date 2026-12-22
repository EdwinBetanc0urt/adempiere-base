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
 * Contributor: Carlos Ruiz - globalqss                                       *
 *****************************************************************************/
package org.compiere.process;

import org.adempiere.core.domains.models.X_I_GLJournal;
import org.adempiere.exceptions.AdempiereException;
import org.adempiere.exceptions.DBException;
import org.adempiere.model.ImportValidator;
import org.adempiere.process.ImportProcess;
import org.compiere.model.MAccount;
import org.compiere.model.MJournal;
import org.compiere.model.MJournalBatch;
import org.compiere.model.MJournalLine;
import org.compiere.model.ModelValidationEngine;
import org.compiere.model.PO;
import org.compiere.util.CLogger;
import org.compiere.util.DB;
import org.compiere.util.Msg;
import org.compiere.util.TimeUtil;
import org.compiere.util.Trx;
import org.compiere.util.Util;
import org.compiere.util.ValueNamePair;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;

/**
 *	Import GL Journal Batch/JournalLine from I_Journal
 *
 * 	@author 	Jorg Janke
 * 	@version 	$Id: ImportGLJournal.java,v 1.2 2006/07/30 00:51:02 jjanke Exp $
 */
public class ImportGLJournal extends SvrProcess implements ImportProcess
{
	/**	Client to be imported to		*/
	private int 			m_AD_Client_ID = 0;
	/**	Organization to be imported to	*/
	private int 			m_AD_Org_ID = 0;
	/**	Acct Schema to be imported to	*/
	private int				m_C_AcctSchema_ID = 0;
	/** Default Date					*/
	private Timestamp		m_DateAcct = null;
	/**	Delete old Imported				*/
	private boolean			m_DeleteOldImported = false;
	/**	Don't import					*/
	private boolean			m_IsValidateOnly = false;
	/** Import if no Errors				*/
	private boolean			m_IsImportOnlyNoErrors = true;


	/**
	 *  Prepare - e.g., get Parameters.
	 */
	protected void prepare()
	{
		ProcessInfoParameter[] para = getParameter();
		for (int i = 0; i < para.length; i++)
		{
			String name = para[i].getParameterName();
			if (para[i].getParameter() == null)
				;
			else if (name.equals("AD_Client_ID"))
				m_AD_Client_ID = ((BigDecimal)para[i].getParameter()).intValue();
			else if (name.equals("AD_Org_ID"))
				m_AD_Org_ID = ((BigDecimal)para[i].getParameter()).intValue();
			else if (name.equals("C_AcctSchema_ID"))
				m_C_AcctSchema_ID = ((BigDecimal)para[i].getParameter()).intValue();
			else if (name.equals("DateAcct"))
				m_DateAcct = (Timestamp)para[i].getParameter();
			else if (name.equals("IsValidateOnly"))
				m_IsValidateOnly = "Y".equals(para[i].getParameter());
			else if (name.equals("IsImportOnlyNoErrors"))
				m_IsImportOnlyNoErrors = "Y".equals(para[i].getParameter());
			else if (name.equals("DeleteOldImported"))
				m_DeleteOldImported = "Y".equals(para[i].getParameter());
			else
				log.log(Level.SEVERE, "Unknown Parameter: " + name);
		}
	}	//	prepare


	/**
	 *  Perform process.
	 *  @return Message
	 *  @throws Exception
	 */
	protected String doIt() throws java.lang.Exception
	{
		log.info("IsValidateOnly=" + m_IsValidateOnly + ", IsImportOnlyNoErrors=" + m_IsImportOnlyNoErrors);
		String clientCheck = " AND AD_Client_ID=" + m_AD_Client_ID;
		Trx.run((String trxName) -> {
				StringBuilder sql = new StringBuilder();
				int no = 0;
				//	****	Prepare	****

				//	Delete Old Imported
				if (m_DeleteOldImported)
				{
					sql = new StringBuilder ("DELETE I_GLJournal "
						  + "WHERE I_IsImported='Y'").append (clientCheck);
					no = DB.executeUpdate(sql.toString(), trxName);
					log.fine("Delete Old Impored =" + no);
				}

				ModelValidationEngine.get().fireImportValidate(this, null ,  null , ImportValidator.TIMING_BEFORE_VALIDATE);

							//	Set IsActive, Created/Updated
							sql = new StringBuilder("UPDATE I_GLJournal "
									+ "SET IsActive = COALESCE (IsActive, 'Y'),"
									+ " Created = COALESCE (Created, SysDate),"
									+ " CreatedBy = COALESCE (CreatedBy, 0),"
									+ " Updated = COALESCE (Updated, SysDate),"
									+ " UpdatedBy = COALESCE (UpdatedBy, 0),"
									+ " I_ErrorMsg = ' ',"
									+ " I_IsImported = 'N' "
									+ "WHERE I_IsImported<>'Y' OR I_IsImported IS NULL");
							no = DB.executeUpdate(sql.toString(), trxName);
							log.info("Reset=" + no);

							//	Set Client from Name
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET AD_Client_ID=(SELECT c.AD_Client_ID FROM AD_Client c WHERE c.Value=i.ClientValue) "
									+ "WHERE (AD_Client_ID IS NULL OR AD_Client_ID=0) AND ClientValue IS NOT NULL "
									+ "AND I_IsImported<>'Y'");
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set Client from Value=" + no);

							//	Set Default Client, Doc Org, AcctSchema, DatAcct
							sql = new StringBuilder("UPDATE I_GLJournal "
									+ "SET AD_Client_ID = COALESCE (AD_Client_ID,").append(m_AD_Client_ID).append("),"
									+ " AD_OrgDoc_ID = COALESCE (AD_OrgDoc_ID,").append(m_AD_Org_ID).append("),");
							if (m_C_AcctSchema_ID != 0)
								sql.append(" C_AcctSchema_ID = COALESCE (C_AcctSchema_ID,").append(m_C_AcctSchema_ID).append("),");
							if (m_DateAcct != null)
								sql.append(" DateAcct = COALESCE (DateAcct,").append(DB.TO_DATE(m_DateAcct)).append("),");
							sql.append(" Updated = COALESCE (Updated, SysDate) "
									+ "WHERE I_IsImported<>'Y' OR I_IsImported IS NULL");
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Client/DocOrg/Default=" + no);

							//	Error Doc Org
							sql = new StringBuilder("UPDATE I_GLJournal o "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' ERR=Invalid Doc Org, ' "
									+ "WHERE (AD_OrgDoc_ID IS NULL OR AD_OrgDoc_ID=0"
									+ " OR EXISTS (SELECT * FROM AD_Org oo WHERE o.AD_OrgDoc_ID=oo.AD_Org_ID AND (oo.IsSummary='Y' OR oo.IsActive='N')))"
									+ " AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Invalid Doc Org=" + no);


							//	Set AcctSchema
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET C_AcctSchema_ID=(SELECT a.C_AcctSchema_ID FROM C_AcctSchema a "
									+ "WHERE i.AcctSchemaName=a.Name AND i.AD_Client_ID=a.AD_Client_ID) "
									+ "WHERE C_AcctSchema_ID IS NULL AND AcctSchemaName IS NOT NULL "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set AcctSchema from Name=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET C_AcctSchema_ID=(SELECT c.C_AcctSchema1_ID FROM AD_ClientInfo c WHERE c.AD_Client_ID=i.AD_Client_ID) "
									+ "WHERE C_AcctSchema_ID IS NULL AND AcctSchemaName IS NULL "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set AcctSchema from Client=" + no);
							//	Error AcctSchema
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	|| ' ERR=Invalid AcctSchema, ' "
									+ "WHERE (C_AcctSchema_ID IS NULL OR C_AcctSchema_ID=0 "
									+ "OR NOT EXISTS (SELECT * FROM C_AcctSchema a WHERE i.AD_Client_ID=a.AD_Client_ID)) "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Invalid AcctSchema=" + no);

							//	Set DateAcct (mandatory)
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET DateAcct=SysDate "
									+ "WHERE DateAcct IS NULL "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set DateAcct=" + no);

							//	Document Type
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET C_DocType_ID=(SELECT d.C_DocType_ID FROM C_DocType d "
									+ "WHERE d.Name=i.DocTypeName AND d.DocBaseType='GLJ' AND i.AD_Client_ID=d.AD_Client_ID) "
									+ "WHERE C_DocType_ID IS NULL AND DocTypeName IS NOT NULL "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set DocType=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	|| ' ERR=Invalid DocType, ' "
									+ "WHERE (C_DocType_ID IS NULL OR C_DocType_ID=0 "
									+ "OR NOT EXISTS (SELECT * FROM C_DocType d WHERE i.AD_Client_ID=d.AD_Client_ID AND d.DocBaseType='GLJ')) "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Invalid DocType=" + no);


							//	GL Category
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET GL_Category_ID=(SELECT c.GL_Category_ID FROM GL_Category c "
									+ "WHERE c.Name=i.CategoryName AND i.AD_Client_ID=c.AD_Client_ID) "
									+ "WHERE GL_Category_ID IS NULL AND CategoryName IS NOT NULL "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set DocType=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	|| ' ERR=Invalid Category, ' "
									+ "WHERE (GL_Category_ID IS NULL OR GL_Category_ID=0) "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Invalid GLCategory=" + no);


							//	Set Currency
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET C_Currency_ID=(SELECT c.C_Currency_ID FROM C_Currency c "
									+ "WHERE c.ISO_Code=i.ISO_Code AND c.AD_Client_ID IN (0,i.AD_Client_ID)) "
									+ "WHERE C_Currency_ID IS NULL AND ISO_Code IS NOT NULL "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set Currency from ISO=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET C_Currency_ID=(SELECT a.C_Currency_ID FROM C_AcctSchema a "
									+ "WHERE a.C_AcctSchema_ID=i.C_AcctSchema_ID AND a.AD_Client_ID=i.AD_Client_ID) "
									+ "WHERE C_Currency_ID IS NULL AND ISO_Code IS NULL "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set Default Currency=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	|| ' ERR=Invalid Currency, ' "
									+ "WHERE (C_Currency_ID IS NULL OR C_Currency_ID=0) "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Invalid Currency=" + no);

							//	Set Conversion Type
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET ConversionTypeValue='S' "
									+ "WHERE C_ConversionType_ID IS NULL AND ConversionTypeValue IS NULL "
									+ "AND I_IsImported='N'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set CurrencyType Value to Spot =" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET C_ConversionType_ID=(SELECT c.C_ConversionType_ID FROM C_ConversionType c "
									+ "WHERE c.Value=i.ConversionTypeValue AND c.AD_Client_ID IN (0,i.AD_Client_ID)) "
									+ "WHERE C_ConversionType_ID IS NULL AND ConversionTypeValue IS NOT NULL "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set CurrencyType from Value=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' ERR=Invalid CurrencyType, ' "
									+ "WHERE (C_ConversionType_ID IS NULL OR C_ConversionType_ID=0) AND ConversionTypeValue IS NOT NULL "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Invalid CurrencyTypeValue=" + no);


							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' ERR=No ConversionType, ' "
									+ "WHERE (C_ConversionType_ID IS NULL OR C_ConversionType_ID=0) "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("No CourrencyType=" + no);

							//	Set/Overwrite Home Currency Rate
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET CurrencyRate=? WHERE EXISTS (SELECT * FROM C_AcctSchema a "
									+ "WHERE a.C_AcctSchema_ID=i.C_AcctSchema_ID AND a.C_Currency_ID=i.C_Currency_ID) "
									+ "AND C_Currency_ID IS NOT NULL AND I_IsImported<>?").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), new Object[] {1 , "Y"}, false , trxName);
							log.fine("Set Home CurrencyRate=" + no);
							//	Set Currency Rate
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET CurrencyRate=(SELECT MAX(r.MultiplyRate) FROM C_Conversion_Rate r, C_AcctSchema s "
									+ "WHERE s.C_AcctSchema_ID=i.C_AcctSchema_ID AND s.AD_Client_ID=i.AD_Client_ID "
									+ "AND r.C_Currency_ID=i.C_Currency_ID AND r.C_Currency_ID_TO=s.C_Currency_ID "
									+ "AND r.AD_Client_ID=i.AD_Client_ID AND r.AD_Org_ID=i.AD_OrgDoc_ID "
									+ "AND r.C_ConversionType_ID=i.C_ConversionType_ID "
									+ "AND i.DateAcct BETWEEN r.ValidFrom AND r.ValidTo "
									//	ORDER BY ValidFrom DESC
									+ ") WHERE CurrencyRate IS NULL OR CurrencyRate=0 AND C_Currency_ID>0 "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set Org Rate=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET CurrencyRate=(SELECT MAX(r.MultiplyRate) FROM C_Conversion_Rate r, C_AcctSchema s "
									+ "WHERE s.C_AcctSchema_ID=i.C_AcctSchema_ID AND s.AD_Client_ID=i.AD_Client_ID "
									+ "AND r.C_Currency_ID=i.C_Currency_ID AND r.C_Currency_ID_TO=s.C_Currency_ID "
									+ "AND r.AD_Client_ID=i.AD_Client_ID "
									+ "AND r.C_ConversionType_ID=i.C_ConversionType_ID "
									+ "AND i.DateAcct BETWEEN r.ValidFrom AND r.ValidTo "
									//	ORDER BY ValidFrom DESC
									+ ") WHERE CurrencyRate IS NULL OR CurrencyRate=0 AND C_Currency_ID>0 "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set Client Rate=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' ERR=No Rate, ' "
									+ "WHERE CurrencyRate IS NULL OR CurrencyRate=0 "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("No Rate=" + no);

							//	Set Period
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET C_Period_ID=(SELECT MAX(p.C_Period_ID) FROM C_Period p "
									+ "INNER JOIN C_Year y ON (y.C_Year_ID=p.C_Year_ID) "
									+ "INNER JOIN AD_ClientInfo c ON (c.C_Calendar_ID=y.C_Calendar_ID) "
									+ "WHERE c.AD_Client_ID=i.AD_Client_ID "
									// globalqss - cruiz - Bug [ 1577712 ] Financial Period Bug
									+ "AND i.DateAcct BETWEEN p.StartDate AND p.EndDate AND p.IsActive='Y' AND p.PeriodType='S') "
									+ "WHERE C_Period_ID IS NULL "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(),trxName );
							log.fine("Set Period=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' ERR=Invalid Period, ' "
									+ "WHERE C_Period_ID IS NULL OR C_Period_ID NOT IN "
									+ "(SELECT C_Period_ID FROM C_Period p "
									+ "INNER JOIN C_Year y ON (y.C_Year_ID=p.C_Year_ID) "
									+ "INNER JOIN AD_ClientInfo c ON (c.C_Calendar_ID=y.C_Calendar_ID) "
									+ "WHERE c.AD_Client_ID=i.AD_Client_ID "
									// globalqss - cruiz - Bug [ 1577712 ] Financial Period Bug
									+ "AND i.DateAcct BETWEEN p.StartDate AND p.EndDate AND p.IsActive='Y' AND p.PeriodType='S') "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Invalid Period=" + no);

							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' WARN=Period Closed, '  "
									+ "WHERE C_Period_ID IS NOT NULL AND NOT EXISTS "
									+ "(SELECT * FROM C_PeriodControl pc WHERE pc.C_Period_ID=i.C_Period_ID AND DocBaseType='GLJ' AND PeriodStatus='O') "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Period Closed=" + no);

							//	Posting Type
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET PostingType='A' "
									+ "WHERE PostingType IS NULL AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set Actual PostingType=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' ERR=Invalid PostingType, '  "
									+ "WHERE PostingType IS NULL OR NOT EXISTS "
									+ "(SELECT * FROM AD_Ref_List r WHERE r.AD_Reference_ID=125 AND i.PostingType=r.Value) "
									+ "AND I_IsImported<>'Y' ").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Invalid PostingTypee=" + no);

							//	** Account Elements (optional) **
							sql = new StringBuilder("UPDATE I_GLJournal i SET C_ValidCombination_ID=(SELECT MAX(C_ValidCombination_ID) ")
									.append("FROM C_ValidCombination vc WHERE vc.Alias=i.Alias) ")
									.append("WHERE I_IsImported<>'Y' AND C_ValidCombination_ID IS NULL AND Alias IS NOT NULL ");

							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Valid Combination =" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'') ||'ERR=Invalid Alias for C_ValidCombination_ID'  ")
									.append("WHERE I_IsImported<>'Y' AND C_ValidCombination_ID IS NULL AND Alias IS NOT NULL ");
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Valid Combination Not Found =" + no);

							//	Set Org from Name (* is overwritten and default)
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET AD_Org_ID=COALESCE((SELECT o.AD_Org_ID FROM AD_Org o "
									+ "WHERE o.Value=i.OrgValue AND o.IsSummary='N' AND i.AD_Client_ID=o.AD_Client_ID),AD_Org_ID) "
									+ "WHERE (AD_Org_ID IS NULL OR AD_Org_ID=0) AND OrgValue IS NOT NULL "
									+ "AND (C_ValidCombination_ID IS NULL OR C_ValidCombination_ID=0) AND I_IsImported<>'Y'");
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set Org from Value=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET AD_Org_ID=AD_OrgDoc_ID "
									+ "WHERE (AD_Org_ID IS NULL OR AD_Org_ID=0) AND OrgValue IS NULL AND AD_OrgDoc_ID IS NOT NULL AND AD_OrgDoc_ID<>0 "
									+ "AND (C_ValidCombination_ID IS NULL OR C_ValidCombination_ID=0) AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set Org from Doc Org=" + no);
							//	Error Org
							sql = new StringBuilder("UPDATE I_GLJournal o "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' ERR=Invalid Org, ' "
									+ "WHERE (AD_Org_ID IS NULL OR AD_Org_ID=0 "
									+ "OR EXISTS (SELECT * FROM AD_Org oo WHERE o.AD_Org_ID=oo.AD_Org_ID AND (oo.IsSummary='Y' OR oo.IsActive='N'))) "
									+ "AND (C_ValidCombination_ID IS NULL OR C_ValidCombination_ID=0) AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Invalid Org=" + no);

							//	Set Account
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET Account_ID=(SELECT MAX(ev.C_ElementValue_ID) FROM C_ElementValue ev "
									+ "INNER JOIN C_Element e ON (e.C_Element_ID=ev.C_Element_ID) "
									+ "INNER JOIN C_AcctSchema_Element ase ON (e.C_Element_ID=ase.C_Element_ID AND ase.ElementType='AC') "
									+ "WHERE ev.Value=i.AccountValue AND ev.IsSummary='N' "
									+ "AND i.C_AcctSchema_ID=ase.C_AcctSchema_ID AND i.AD_Client_ID=ev.AD_Client_ID) "
									+ "WHERE Account_ID IS NULL AND AccountValue IS NOT NULL "
									+ "AND (C_ValidCombination_ID IS NULL OR C_ValidCombination_ID=0) AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set Account from Value=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' ERR=Invalid Account, ' "
									+ "WHERE (Account_ID IS NULL OR Account_ID=0) "
									+ "AND (C_ValidCombination_ID IS NULL OR C_ValidCombination_ID=0) AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Invalid Account=" + no);

							//	Error Document Controlled Account (Actual on standard period, as MJournal.prepareIt)
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' ERR=Doc Controlled Account, ' "
									+ "WHERE PostingType='A' "
									+ "AND EXISTS (SELECT 1 FROM C_ElementValue ev WHERE ev.IsDocControlled='Y' "
									+ "AND ev.C_ElementValue_ID=COALESCE("
									+ "(SELECT vc.Account_ID FROM C_ValidCombination vc WHERE vc.C_ValidCombination_ID=i.C_ValidCombination_ID), i.Account_ID)) "
									+ "AND EXISTS (SELECT 1 FROM C_Period p WHERE p.C_Period_ID=i.C_Period_ID AND p.PeriodType='S') "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Doc Controlled Account=" + no);

							//	Set BPartner
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET C_BPartner_ID=(SELECT bp.C_BPartner_ID FROM C_BPartner bp "
									+ "WHERE bp.Value=i.BPartnerValue AND bp.IsSummary='N' AND i.AD_Client_ID=bp.AD_Client_ID) "
									+ "WHERE C_BPartner_ID IS NULL AND BPartnerValue IS NOT NULL "
									+ "AND (C_ValidCombination_ID IS NULL OR C_ValidCombination_ID=0) AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set BPartner from Value=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' ERR=Invalid BPartner, ' "
									+ "WHERE C_BPartner_ID IS NULL AND BPartnerValue IS NOT NULL "
									+ "AND (C_ValidCombination_ID IS NULL OR C_ValidCombination_ID=0) AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Invalid BPartner=" + no);

							//	Set Product
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET M_Product_ID=(SELECT MAX(p.M_Product_ID) FROM M_Product p "
									+ "WHERE (p.Value=i.ProductValue OR p.UPC=i.UPC OR p.SKU=i.SKU) "
									+ "AND p.IsSummary='N' AND i.AD_Client_ID=p.AD_Client_ID) "
									+ "WHERE M_Product_ID IS NULL AND (ProductValue IS NOT NULL OR UPC IS NOT NULL OR SKU IS NOT NULL) "
									+ "AND (C_ValidCombination_ID IS NULL OR C_ValidCombination_ID=0) AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set Product from Value=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' ERR=Invalid Product, ' "
									+ "WHERE M_Product_ID IS NULL AND (ProductValue IS NOT NULL OR UPC IS NOT NULL OR SKU IS NOT NULL) "
									+ "AND (C_ValidCombination_ID IS NULL OR C_ValidCombination_ID=0) AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Invalid Product=" + no);

							//	Set Project
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET C_Project_ID=(SELECT p.C_Project_ID FROM C_Project p "
									+ "WHERE p.Value=i.ProjectValue AND p.IsSummary='N' AND i.AD_Client_ID=p.AD_Client_ID) "
									+ "WHERE C_Project_ID IS NULL AND ProjectValue IS NOT NULL "
									+ "AND (C_ValidCombination_ID IS NULL OR C_ValidCombination_ID=0) AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set Project from Value=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' ERR=Invalid Project,' "
									+ "WHERE C_Project_ID IS NULL AND ProjectValue IS NOT NULL "
									+ "AND (C_ValidCombination_ID IS NULL OR C_ValidCombination_ID=0) AND I_IsImported<>'Y' ").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Invalid Project=" + no);

							//	Set TrxOrg
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET AD_OrgTrx_ID=(SELECT o.AD_Org_ID FROM AD_Org o "
									+ "WHERE o.Value=i.OrgTrxValue AND o.IsSummary='N' AND i.AD_Client_ID=o.AD_Client_ID) "
									+ "WHERE AD_OrgTrx_ID IS NULL AND OrgTrxValue IS NOT NULL "
									+ "AND (C_ValidCombination_ID IS NULL OR C_ValidCombination_ID=0) AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set OrgTrx from Value=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' ERR=Invalid OrgTrx, ' "
									+ "WHERE AD_OrgTrx_ID IS NULL AND OrgTrxValue IS NOT NULL "
									+ "AND (C_ValidCombination_ID IS NULL OR C_ValidCombination_ID=0) AND I_IsImported<>'Y' ").append(clientCheck);
							no = DB.executeUpdate(sql.toString(),trxName);
							if (no != 0)
								log.warning("Invalid OrgTrx=" + no);

							//Set Activity
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET C_Activity_ID=(SELECT a.C_Activity_ID FROM C_Activity a"
									+ " WHERE a.Value=i.D_ActivityValue AND i.AD_Client_ID=a.AD_Client_ID) "
									+ "WHERE C_Activity_ID IS NULL AND D_ActivityValue IS NOT NULL"
									+ " AND (C_ValidCombination_ID IS NULL OR C_ValidCombination_ID=0) AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set Activity from Value=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_IsImported='E', I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' ERR=Invalid Activity, '"
									+ "WHERE C_Activity_ID IS NULL AND D_ActivityValue IS NOT NULL"
									+ " AND (C_ValidCombination_ID IS NULL OR C_ValidCombination_ID=0) AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Invalid Activity=" + no);

							//	Source Amounts
							sql = new StringBuilder("UPDATE I_GLJournal "
									+ "SET AmtSourceDr = 0 "
									+ "WHERE AmtSourceDr IS NULL "
									+ "AND I_IsImported<>'Y' ").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Set 0 Source Dr=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal "
									+ "SET AmtSourceCr = 0 "
									+ "WHERE AmtSourceCr IS NULL "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_ErrorMsg=COALESCE(I_ErrorMsg,'')	|| ' WARN=Zero Source Balance, ' "
									+ "WHERE (AmtSourceDr-AmtSourceCr)=0 "
									+ "AND I_IsImported<>'Y' ").append(clientCheck);
							no = DB.executeUpdate(sql.toString(),trxName);
							if (no != 0)
								log.warning("Zero Source Balance=" + no);

							//	Unbalanced Journal: a journal has a single currency, grouped as in the import loop (with Journal Document No)
							String journalGroup = "AD_Client_ID, COALESCE(BatchDocumentNo, ' '), JournalDocumentNo, "
									+ "C_AcctSchema_ID, PostingType, C_DocType_ID, GL_Category_ID, C_Currency_ID, TRUNC(DateAcct, 'DD')";
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' WARN=Unbalanced Journal, ' "
									+ "WHERE JournalDocumentNo IS NOT NULL "
									+ "AND (" + journalGroup + ") IN (SELECT " + journalGroup + " FROM I_GLJournal "
									+ "WHERE JournalDocumentNo IS NOT NULL AND I_IsImported<>'Y'").append(clientCheck)
									.append(" GROUP BY ").append(journalGroup)
									.append(" HAVING SUM(AmtSourceDr)<>SUM(AmtSourceCr)) ")
									.append("AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Unbalanced Journal=" + no);

							//	Accounted Amounts (Only if No Error)
							sql = new StringBuilder("UPDATE I_GLJournal "
									+ "SET AmtAcctDr = ROUND(AmtSourceDr * CurrencyRate, 2) "    //	HARDCODED rounding
									+ "WHERE AmtAcctDr IS NULL OR AmtAcctDr=0 "
									+ "AND I_IsImported='N' ").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							sql = new StringBuilder("UPDATE I_GLJournal "
									+ "SET AmtAcctCr = ROUND(AmtSourceCr * CurrencyRate, 2) "
									+ "WHERE AmtAcctCr IS NULL OR AmtAcctCr=0 "
									+ "AND I_IsImported='N' ").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							log.fine("Calculate Acct Cr=" + no);
							sql = new StringBuilder("UPDATE I_GLJournal i "
									+ "SET I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||' WARN=Zero Acct Balance, ' "
									+ "WHERE (AmtSourceDr-AmtSourceCr)<>0 AND (AmtAcctDr-AmtAcctCr)=0 "
									+ "AND I_IsImported<>'Y'").append(clientCheck);
							no = DB.executeUpdate(sql.toString(), trxName);
							if (no != 0)
								log.warning("Zero Acct Balance=" + no);

							//AZ Goodwill
							//BF: 2391401 Remove account balance limitation in Import GL Journal
							/*
							sql = new StringBuilder ("UPDATE I_GLJournal i "
								+ "SET I_ErrorMsg=COALESCE(I_ErrorMsg,'')	||'WARN=Check Acct Balance, ' "
								+ "WHERE ABS(AmtAcctDr-AmtAcctCr)>100000000"	//	100 mio
								+ " AND I_IsImported<>'Y'").append (clientCheck);
							no = DB.executeUpdate(sql.toString(), get_TrxName());
							if (no != 0)
								log.warning ("Check Acct Balance=" + no);
							*/
							/*********************************************************************/

							//	Get Balance
							sql = new StringBuilder("SELECT SUM(AmtSourceDr)-SUM(AmtSourceCr), SUM(AmtAcctDr)-SUM(AmtAcctCr) "
									+ "FROM I_GLJournal "
									+ "WHERE I_IsImported='N'").append(clientCheck);
							PreparedStatement pstmt = null;
							try {
								pstmt = DB.prepareStatement(sql.toString(), trxName);
								ResultSet rs = pstmt.executeQuery();
								if (rs.next()) {
									BigDecimal source = rs.getBigDecimal(1);
									BigDecimal acct = rs.getBigDecimal(2);
									if (source != null && source.signum() == 0
											&& acct != null && acct.signum() == 0)
										log.info("Import Balance = 0");
									else
										log.warning("Balance Source=" + source + ", Acct=" + acct);
									if (source != null)
										addLog(0, null, source, "@AmtSourceDr@ - @AmtSourceCr@");
									if (acct != null)
										addLog(0, null, acct, "@AmtAcctDr@ - @AmtAcctCr@");
								}
								rs.close();
								pstmt.close();
								pstmt = null;
							} catch (SQLException ex) {
								log.log(Level.SEVERE, sql.toString(), ex);
							}
							try {
								if (pstmt != null)
									pstmt.close();
							} catch (SQLException ex1) {
							}
							pstmt = null;
				});

		//	Count Errors
		int errors = DB.getSQLValue(null, "SELECT COUNT(*) FROM I_GLJournal WHERE I_IsImported NOT IN ('Y','N') " + clientCheck);
		if (errors != 0) {
			if (m_IsValidateOnly || m_IsImportOnlyNoErrors)
				throw new AdempiereException("@Errors@=" + errors);
		}

		if(m_IsValidateOnly)
			return "@Errors@=" + errors;
		log.info("Validation Errors=" + errors);

		Trx.run((String trxName) -> {
					/*********************************************************************/
					int no = 0;
					int noInsert = 0;
					int noInsertJournal = 0;
					int noInsertLine = 0;
					StringBuilder sql = new StringBuilder();
					PreparedStatement pstmt = null;

					//	Go through Journal Records, empty Batch Document No is the same batch in the loop:
					//	keep lines of a Journal Document No together, without a batch keep the file order
					sql = new StringBuilder("SELECT * FROM I_GLJournal "
							+ "WHERE I_IsImported='N'").append(clientCheck).append(" ")
							.append("ORDER BY COALESCE(BatchDocumentNo, ' '), COALESCE(JournalDocumentNo, " +
									"TO_NCHAR(I_GLJournal_ID)||' '), C_AcctSchema_ID, PostingType, C_DocType_ID, GL_Category_ID, " +
									"C_Currency_ID, TRUNC(DateAcct, 'DD'), " +
									"CASE WHEN BatchDocumentNo IS NULL THEN I_GLJournal_ID END, Line, I_GLJournal_ID ");
					List<List<X_I_GLJournal>> journals = new ArrayList<>();
					ResultSet rs = null;
					try {
						pstmt = DB.prepareStatement(sql.toString(), trxName);
						rs = pstmt.executeQuery();
						X_I_GLJournal previous = null;
						while (rs.next()) {
							X_I_GLJournal imp = new X_I_GLJournal(getCtx(), rs, trxName);
							ModelValidationEngine.get().fireImportValidate(this, imp, null, ImportValidator.TIMING_AFTER_VALIDATE);
							if (previous == null || isNewBatch(previous, imp) || isNewJournal(previous, imp)) {
								journals.add(new ArrayList<>());
							}
							journals.get(journals.size() - 1).add(imp);
							previous = imp;
						}
					} catch (SQLException e) {
						throw new DBException(e, sql.toString());
					} finally {
						DB.close(rs, pstmt);
					}

					//	Import each journal completely or not at all, a failed journal does not stop the others
					Trx trx = Trx.get(trxName, false);
					MJournalBatch batch = null;        //	Change Batch per Batch DocumentNo
					X_I_GLJournal previous = null;
					for (List<X_I_GLJournal> journalLines : journals) {
						X_I_GLJournal first = journalLines.get(0);
						if (previous != null && isNewBatch(previous, first)) {
							batch = null;
						}
						previous = journalLines.get(journalLines.size() - 1);
						boolean isBatchCreated = false;
						X_I_GLJournal current = null;
						Savepoint savepoint = null;
						try {
							savepoint = trx.setSavepoint(null);
							if (batch == null) {
								isBatchCreated = true;
								batch = createBatch(first, trxName);
							}
							MJournal journal = createJournal(batch, first, trxName);
							for (X_I_GLJournal imp : journalLines) {
								current = imp;
								importLine(batch, journal, imp);
							}
							trx.releaseSavepoint(savepoint);
							if (isBatchCreated) {
								noInsert++;
							}
							noInsertJournal++;
							noInsertLine += journalLines.size();
						} catch (Exception e) {
							log.log(Level.SEVERE, "Journal not imported: " + first.getJournalDocumentNo(), e);
							if (savepoint == null) {
								throw new AdempiereException(e);
							}
							try {
								trx.rollback(savepoint);
							} catch (SQLException ex) {
								throw new DBException(ex);
							}
							//	The batch was rolled back with its first journal
							if (isBatchCreated) {
								batch = null;
							}
							setImportError(journalLines, current, e, trxName);
						}
					}

					//	Set Error to indicator to not imported
					sql = new StringBuilder("UPDATE I_GLJournal "
							+ "SET I_IsImported='N', Updated=SysDate "
							+ "WHERE I_IsImported<>'Y'").append(clientCheck);
					no = DB.executeUpdate(sql.toString(), trxName);
					addLog (0, null, new BigDecimal (no), "@Errors@");
					//
					addLog (0, null, new BigDecimal (noInsert), "@GL_JournalBatch_ID@: @Inserted@");
					addLog (0, null, new BigDecimal (noInsertJournal), "@GL_Journal_ID@: @Inserted@");
					addLog (0, null, new BigDecimal (noInsertLine), "@GL_JournalLine_ID@: @Inserted@");
		});

		return "";
	}	//	doIt

	/**
	 * 	Is a new Batch required for the import line
	 *	@param previous previous import line
	 *	@param imp import line
	 *	@return true if the line belongs to another batch
	 */
	private boolean isNewBatch(X_I_GLJournal previous, X_I_GLJournal imp)
	{
		return imp.isCreateNewBatch()
				|| previous.getC_AcctSchema_ID() != imp.getC_AcctSchema_ID()
				|| !Objects.toString(previous.getBatchDocumentNo(), "").equals(Objects.toString(imp.getBatchDocumentNo(), ""));
	}	//	isNewBatch

	/**
	 * 	Is a new Journal required for the import line
	 *	@param previous previous import line
	 *	@param imp import line
	 *	@return true if the line belongs to another journal
	 */
	private boolean isNewJournal(X_I_GLJournal previous, X_I_GLJournal imp)
	{
		return imp.isCreateNewJournal()
				|| !Objects.toString(previous.getJournalDocumentNo(), "").equals(Objects.toString(imp.getJournalDocumentNo(), ""))
				|| previous.getC_DocType_ID() != imp.getC_DocType_ID()
				|| previous.getGL_Category_ID() != imp.getGL_Category_ID()
				|| !Objects.equals(previous.getPostingType(), imp.getPostingType())
				|| previous.getC_Currency_ID() != imp.getC_Currency_ID()
				|| !TimeUtil.getDay(previous.getDateAcct()).equals(TimeUtil.getDay(imp.getDateAcct()));
	}	//	isNewJournal

	/**
	 * 	Create Batch, with the accounting date and period of its first journal
	 *	@param imp first import line of the batch
	 *	@param trxName transaction
	 *	@return saved batch
	 */
	private MJournalBatch createBatch(X_I_GLJournal imp, String trxName)
	{
		MJournalBatch batch = new MJournalBatch(getCtx(), 0, trxName);
		batch.setClientOrg(imp.getAD_Client_ID(), imp.getAD_OrgDoc_ID());
		if (imp.getBatchDocumentNo() != null
				&& imp.getBatchDocumentNo().length() > 0) {
			batch.setDocumentNo(imp.getBatchDocumentNo());
		}
		batch.setC_DocType_ID(imp.getC_DocType_ID());
		batch.setPostingType(imp.getPostingType());
		String description = imp.getBatchDescription();
		if (description == null || description.length() == 0) {
			description = "*Import-";
		} else {
			description += " *Import-";
		}
		description += new Timestamp(System.currentTimeMillis());
		batch.setDescription(description);
		//
		batch.setC_Period_ID(imp.getC_Period_ID());
		batch.setDateAcct(imp.getDateAcct());        //	sets Period if not defined
		batch.setDateDoc(imp.getDateAcct());
		save(batch);
		return batch;
	}	//	createBatch

	/**
	 * 	Create Journal
	 *	@param batch batch
	 *	@param imp first import line of the journal
	 *	@param trxName transaction
	 *	@return saved journal
	 */
	private MJournal createJournal(MJournalBatch batch, X_I_GLJournal imp, String trxName)
	{
		MJournal journal = new MJournal(getCtx(), 0, trxName);
		journal.setGL_JournalBatch_ID(batch.getGL_JournalBatch_ID());
		journal.setClientOrg(imp.getAD_Client_ID(), imp.getAD_OrgDoc_ID());
		//
		String description = imp.getBatchDescription();
		if (description == null || description.length() == 0) {
			description = "(Import)";
		}
		journal.setDescription(description);
		if (imp.getJournalDocumentNo() != null && imp.getJournalDocumentNo().length() > 0) {
			journal.setDocumentNo(imp.getJournalDocumentNo());
		}
		//
		journal.setC_AcctSchema_ID(imp.getC_AcctSchema_ID());
		journal.setC_DocType_ID(imp.getC_DocType_ID());
		journal.setGL_Category_ID(imp.getGL_Category_ID());
		journal.setPostingType(imp.getPostingType());
		journal.setGL_Budget_ID(imp.getGL_Budget_ID());
		//
		journal.setCurrency(imp.getC_Currency_ID(), imp.getC_ConversionType_ID(), imp.getCurrencyRate());
		//
		journal.setC_Period_ID(imp.getC_Period_ID());
		journal.setDateAcct(imp.getDateAcct());        //	sets Period if not defined
		journal.setDateDoc(imp.getDateAcct());
		save(journal);
		return journal;
	}	//	createJournal

	/**
	 * 	Create Journal Line and mark the import line as imported
	 *	@param batch batch
	 *	@param journal journal
	 *	@param imp import line
	 */
	private void importLine(MJournalBatch batch, MJournal journal, X_I_GLJournal imp)
	{
		MJournalLine line = new MJournalLine(journal);
		ModelValidationEngine.get().fireImportValidate(this, imp, line, ImportValidator.TIMING_BEFORE_IMPORT);
		line.setDescription(imp.getDescription());
		line.setCurrency(imp.getC_Currency_ID(), imp.getC_ConversionType_ID(), imp.getCurrencyRate());
		//	Set/Get Account Combination
		if (imp.getC_ValidCombination_ID() == 0) {
			MAccount acct = MAccount.get(getCtx(), imp.getAD_Client_ID(), imp.getAD_Org_ID(),
					imp.getC_AcctSchema_ID(), imp.getAccount_ID(), 0,
					imp.getM_Product_ID(), imp.getC_BPartner_ID(), imp.getAD_OrgTrx_ID(),
					imp.getC_LocFrom_ID(), imp.getC_LocTo_ID(), imp.getC_SalesRegion_ID(),
					imp.getC_Project_ID(), imp.getC_Campaign_ID(), imp.getC_Activity_ID(),
					imp.getUser1_ID(), imp.getUser2_ID(), imp.getUser3_ID(), imp.getUser4_ID(), 0, 0, 0, null);
			if (acct != null && acct.get_ID() == 0) {
				save(acct);
			}
			if (acct == null || acct.get_ID() == 0) {
				throw new AdempiereException("ERROR creating Account");
			}
			line.setC_ValidCombination_ID(acct.get_ID());
			imp.setC_ValidCombination_ID(acct.get_ID());
		} else {
			line.setC_ValidCombination_ID(imp.getC_ValidCombination_ID());
		}
		//
		line.setLine(imp.getLine());
		line.setAmtSourceCr(imp.getAmtSourceCr());
		line.setAmtSourceDr(imp.getAmtSourceDr());
		line.setAmtAcct(imp.getAmtAcctDr(), imp.getAmtAcctCr());    //	only if not 0
		line.setDateAcct(imp.getDateAcct());
		//
		line.setC_UOM_ID(imp.getC_UOM_ID());
		line.setQty(imp.getQty());
		save(line);
		imp.setGL_JournalBatch_ID(batch.getGL_JournalBatch_ID());
		imp.setGL_Journal_ID(journal.getGL_Journal_ID());
		imp.setGL_JournalLine_ID(line.getGL_JournalLine_ID());
		imp.setI_IsImported(true);
		imp.setProcessed(true);
		save(imp);
		ModelValidationEngine.get().fireImportValidate(this, imp, line, ImportValidator.TIMING_AFTER_IMPORT);
	}	//	importLine

	/**
	 * 	Save the record or throw the reason why it was not saved
	 *	@param entity record
	 */
	private void save(PO entity)
	{
		if (entity.save()) {
			return;
		}
		String message = null;
		ValueNamePair error = CLogger.retrieveError();
		if (error != null) {
			message = error.getName();
			//	The key has the reason and the name only the detail, e.g. FillMandatory - Organization
			if (!Util.isEmpty(error.getValue()) && !"Error".equals(error.getValue())) {
				message = Msg.getMsg(getCtx(), error.getValue()) + " " + Objects.toString(message, "");
			}
		}
		if (Util.isEmpty(message, true)) {
			message = Msg.getMsg(getCtx(), "SaveError") + " " + entity.get_TableName();
		}
		throw new AdempiereException(message);
	}	//	save

	/**
	 * 	Set the reason on all lines of a journal not imported
	 *	@param journalLines import lines of the journal
	 *	@param failedLine line that failed, null if the batch or journal failed
	 *	@param exception reason
	 *	@param trxName transaction
	 */
	private void setImportError(List<X_I_GLJournal> journalLines, X_I_GLJournal failedLine, Exception exception, String trxName)
	{
		String reason = exception.getLocalizedMessage();
		if (Util.isEmpty(reason, true)) {
			reason = exception.toString();
		}
		for (X_I_GLJournal imp : journalLines) {
			String message = " ERR=" + reason + ", ";
			if (failedLine != null && failedLine.getI_GLJournal_ID() != imp.getI_GLJournal_ID()) {
				message = " ERR=Journal not imported by error on Line " + failedLine.getLine()
						+ " (I_GLJournal_ID=" + failedLine.getI_GLJournal_ID() + "), ";
			}
			//	By SQL, the changes of the import record were rolled back
			DB.executeUpdateEx("UPDATE I_GLJournal "
					+ "SET I_ErrorMsg=SUBSTR(COALESCE(I_ErrorMsg,'') || ?, 1, 2000) "
					+ "WHERE I_GLJournal_ID=?",
					new Object[]{message, imp.getI_GLJournal_ID()}, trxName);
		}
		addLog(0, null, null, Objects.toString(journalLines.get(0).getJournalDocumentNo(), "") + " ERR=" + reason);
	}	//	setImportError

	public String getWhereClause()
	{
		return " AND AD_Client_ID=" + m_AD_Client_ID;
	}

	public String getImportTableName()
	{
		return X_I_GLJournal.Table_Name;
	}
}	//	ImportGLJournal
