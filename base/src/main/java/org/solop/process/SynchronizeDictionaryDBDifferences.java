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

import org.compiere.model.MColumn;
import org.compiere.model.Query;
import org.compiere.process.ProcessInfo;
import org.compiere.util.DB;
import org.compiere.util.Trx;
import org.eevolution.services.dsl.ProcessBuilder;

import java.util.concurrent.atomic.AtomicInteger;

/** Generated Process for (Synchronize Dictionary DataBase Differences)
 *  @author Gabriel Escalona
 *  @version Release 3.9.4
 *
 *  The optional parameter <code>OnlyMissing</code> (not shown in the window, used by the migrator) restricts the
 *  synchronization to what does not exist in the database (tables and columns): the differences of an existing
 *  column (mandatory, default, type) are listed in the log and are not changed.
 *  A table or column that fails is reported in the log and the next ones continue.
 */
public class SynchronizeDictionaryDBDifferences extends SynchronizeDictionaryDBDifferencesAbstract
{
	/**	Only create the missing tables and columns	*/
	public static final String PARAMETER_ONLY_MISSING = "OnlyMissing";
	/**	Inconsistency type of a column that does not exist in the database	*/
	private static final String INCONSISTENCY_NOT_EXISTS = "NE";
	/**	View registered in the dictionary that does not exist in the database	*/
	private static final String ELEMENT_VIEW = "VW";
	/**	View column registered in the dictionary that does not exist in the database view	*/
	private static final String ELEMENT_VIEW_COLUMN = "VC";

	private boolean onlyMissing = false;

	@Override
	protected void prepare()
	{
		super.prepare();
		onlyMissing = getParameterAsBoolean(PARAMETER_ONLY_MISSING);
	}

	/**
	 * Report a failure in the process log and in the terminal, and clean the transaction so the next one can continue
	 * @param name table or column
	 * @param message reason
	 */
	private void reportFailure(String name, String message) {
		String text = name + ": " + message;
		log.warning(text);
		addLog("@Error@ " + text);
		try {
			Trx trx = Trx.get(get_TrxName(), false);
			if (trx != null) {
				trx.rollback();
			}
		} catch (Exception ignored) {
			//	Nothing else to do
		}
	}

	@Override
	protected String doIt() throws Exception
	{

		AtomicInteger synchronizedTables = new AtomicInteger(0);
		AtomicInteger totalDifferentColumnCount = new AtomicInteger(0);
		AtomicInteger totalColumnErrorCount = new AtomicInteger(0);
		AtomicInteger totalTableErrorCount = new AtomicInteger(0);
		AtomicInteger totalSkippedCount = new AtomicInteger(0);
		//Mark every existing Column with Differences as RequiresSync
		String sql = "UPDATE AD_Column c SET RequiresSync = 'Y' " +
			"WHERE EXISTS (SELECT 1 FROM DictionaryInconsistency di " +
			"WHERE di.DB_ElementType = 'CO' AND di.DB_Element_ID = c.AD_Column_ID" +
			(onlyMissing ? " AND di.DB_InconsistencyType = '" + INCONSISTENCY_NOT_EXISTS + "'" : "") + ")"
		;
		DB.executeUpdate(sql, get_TrxName());

		//For missing Tables, Sync first column from each table
		sql = "SELECT DB_Element_ID, DB_ElementName FROM DictionaryInconsistency " +
			"WHERE DB_ElementType = 'TA'";
		DB.runResultSet(get_TrxName(),sql, null, resultSet ->{
			while (resultSet.next()){
				//	An error in one table does not stop the next ones
				String tableName = resultSet.getString(2);
				try {
					String whereClause = "AD_Table_ID = ?";
					int columnId = new Query(getCtx(), MColumn.Table_Name, whereClause, get_TrxName())
						.setParameters(resultSet.getInt(1))
						.setOnlyActiveRecords(true)
						.firstId();
					ProcessInfo processInfo = ProcessBuilder.create(getCtx())
						.process(org.compiere.process.ColumnSync.class)
						.withTitle("Sync Database")
						.withRecordId(MColumn.Table_ID , columnId)
						.withoutTransactionClose()
						.execute(get_TrxName());
					if (processInfo.isError()) {
						totalTableErrorCount.getAndIncrement();
						reportFailure(tableName, processInfo.getSummary());
					} else {
						synchronizedTables.getAndIncrement();
						addLog(tableName + ": " + processInfo.getSummary());
					}
				} catch (Exception e) {
					totalTableErrorCount.getAndIncrement();
					reportFailure(tableName, e.getLocalizedMessage());
				}
			}
		}).onFailure( throwable -> addLog(throwable.getLocalizedMessage()));


		//Sync every remaining column with differences (Existing and Non-Existing)
		sql = "SELECT di.DB_Element_ID, t.TableName || '.' || di.DB_ElementName, di.DB_InconsistencyType " +
			"FROM DictionaryInconsistency di " +
			"INNER JOIN AD_Column c ON (c.AD_Column_ID = di.DB_Element_ID) " +
			"INNER JOIN AD_Table t ON (t.AD_Table_ID = c.AD_Table_ID) " +
			"WHERE di.DB_ElementType = 'CO'"
		;
		DB.runResultSet(get_TrxName(), sql, null, resultSet -> {

			while (resultSet.next()){
				String columnName = resultSet.getString(2);
				String inconsistencyType = resultSet.getString(3);
				if (onlyMissing && !INCONSISTENCY_NOT_EXISTS.equals(inconsistencyType)) {
					//	Existing column with a difference (type, default, mandatory): it is only listed
					totalSkippedCount.getAndIncrement();
					addLog(columnName + " [" + inconsistencyType + "]: difference not synchronized (only missing)");
					continue;
				}
				try{
					ProcessInfo processInfo = ProcessBuilder.create(getCtx())
							.process(org.compiere.process.ColumnSync.class)
							.withTitle("Sync Database")
							.withRecordId(MColumn.Table_ID , resultSet.getInt(1))
							.withoutTransactionClose()
							.execute(get_TrxName());
					if (processInfo.isError()) {
						totalColumnErrorCount.getAndIncrement();
						reportFailure(columnName, processInfo.getSummary());
					} else {
						totalDifferentColumnCount.getAndIncrement();
						addLog(columnName + ": " + processInfo.getSummary());
					}
				} catch (Exception e) {
					//	A failed column is reported in the log and the next one continues
					totalColumnErrorCount.getAndIncrement();
					reportFailure(columnName, e.getLocalizedMessage());
				}

			}

		}).onFailure(throwable -> addLog(throwable.getLocalizedMessage()));

		//	Views can not be synchronized (the view definition is SQL): their differences are only listed,
		//	so the view or its dictionary columns can be fixed before a window, browser or report fails
		AtomicInteger totalViewDifferenceCount = new AtomicInteger(0);
		sql = "SELECT di.DB_ElementType, di.DB_ElementName, t.TableName " +
			"FROM DictionaryInconsistency di " +
			"LEFT JOIN AD_Column c ON (di.DB_ElementType = '" + ELEMENT_VIEW_COLUMN + "' AND c.AD_Column_ID = di.DB_Element_ID) " +
			"LEFT JOIN AD_Table t ON (t.AD_Table_ID = c.AD_Table_ID) " +
			"WHERE di.DB_ElementType IN ('" + ELEMENT_VIEW + "', '" + ELEMENT_VIEW_COLUMN + "') " +
			"ORDER BY COALESCE(t.TableName, di.DB_ElementName), di.DB_ElementType DESC, di.DB_ElementName"
		;
		DB.runResultSet(get_TrxName(), sql, null, resultSet -> {
			while (resultSet.next()) {
				String elementType = resultSet.getString(1);
				String elementName = resultSet.getString(2);
				totalViewDifferenceCount.getAndIncrement();
				if (ELEMENT_VIEW.equals(elementType)) {
					addLog("@Error@ @IsView@ " + elementName + ": the view does not exist in the database (not synchronized)");
				} else {
					addLog("@Error@ @IsView@ " + resultSet.getString(3) + "." + elementName + ": the column does not exist in the view (not synchronized)");
				}
			}
		}).onFailure(throwable -> addLog(throwable.getLocalizedMessage()));

		return "@AD_Table_ID@: " + synchronizedTables.get() + " | @AD_Table_ID@ @Error@ " + totalTableErrorCount.get()
			+ " | @AD_Column_ID@: " + totalDifferentColumnCount.get() + " | @AD_Column_ID@ @Error@ " + totalColumnErrorCount.get()
			+ (onlyMissing ? " | " + totalSkippedCount.get() + " differences listed, not synchronized" : "")
			+ (totalViewDifferenceCount.get() > 0 ? " | @IsView@ @Error@ " + totalViewDifferenceCount.get() + " (listed, not synchronized)" : "")
		;
	}
}
