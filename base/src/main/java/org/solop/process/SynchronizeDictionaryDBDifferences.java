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

import org.adempiere.core.domains.models.I_AD_Column;
import org.adempiere.core.domains.models.I_AD_Table;
import org.adempiere.exceptions.AdempiereException;
import org.compiere.db.DatabaseColumn;
import org.compiere.model.MColumn;
import org.compiere.model.MTable;
import org.compiere.model.Query;
import org.compiere.util.DB;
import org.compiere.util.Msg;
import org.compiere.util.Trx;
import org.compiere.util.Util;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Generated Process for (Synchronize Dictionary DataBase Differences)
 *  @author Gabriel Escalona
 *  @version Release 3.9.4
 *
 *  Compares every active table of the dictionary, and every column of it, with the database: existence, data type, size,
 *  mandatory and default value. Only what is different is synchronized, and it is compared again after the change.
 *  A table or column that fails is reported in the log and the next ones continue, until the end of the dictionary.
 *
 *  The optional parameter <code>OnlyMissing</code> (not shown in the window, used by the migrator) restricts the
 *  synchronization to what does not exist in the database (tables and columns): the differences of an existing
 *  column (mandatory, default, type) are listed in the log and are not changed.
 */
public class SynchronizeDictionaryDBDifferences extends SynchronizeDictionaryDBDifferencesAbstract
{
	/**	Only create the missing tables and columns	*/
	public static final String PARAMETER_ONLY_MISSING = "OnlyMissing";
	/**	Time to wait for a table in use by another session: without a limit it would stop the process	*/
	private static final String LOCK_TIMEOUT = "30s";

	/**	Technical tables filled with SQL: their structure belongs to the code (the key of the dictionary would reject the inserts)	*/
	private static final Set<String> EXCLUDED_TABLES = Set.of("t_selection", "t_selection2", "t_selection_browse",
			"t_alter_column", "t_sp036_copyreference");

	private boolean onlyMissing = false;
	private int tableCount = 0;
	private int tableSynchronizedCount = 0;
	private int tableErrorCount = 0;
	private int columnCount = 0;
	private int columnSynchronizedCount = 0;
	private int columnErrorCount = 0;
	private int skippedCount = 0;
	private int viewErrorCount = 0;

	@Override
	protected void prepare()
	{
		super.prepare();
		onlyMissing = getParameterAsBoolean(PARAMETER_ONLY_MISSING);
	}

	@Override
	protected String doIt() throws Exception
	{
		setLockTimeout(true);
		try {
			Set<String> databaseTables = DatabaseColumn.getTableNames(getConnection());
			Map<String, Map<String, DatabaseColumn>> databaseColumns = DatabaseColumn.getAllColumns(getConnection());
			//	The structure of the dictionary goes first: the rest of the tables is read from it
			int[] tableIds = new Query(getCtx(), I_AD_Table.Table_Name, "IsView = 'N'", get_TrxName())
				.setOnlyActiveRecords(true)
				.setOrderBy("CASE WHEN AD_Table_ID IN (" + I_AD_Table.Table_ID + ", " + I_AD_Column.Table_ID + ") THEN 0 ELSE 1 END, TableName")
				.getIDs();
			for (int tableId : tableIds) {
				String tableName = "AD_Table_ID=" + tableId;
				try {
					MTable table = new MTable(getCtx(), tableId, get_TrxName());
					tableName = table.getTableName();
					if (EXCLUDED_TABLES.contains(tableName.toLowerCase())) {
						addLog(tableName + ": technical table, it is not synchronized");
						continue;
					}
					synchronizeTable(table, databaseTables, databaseColumns.get(tableName.toLowerCase()));
				} catch (Exception e) {
					//	An error in one table does not stop the next ones
					tableErrorCount++;
					reportFailure(tableName, e);
				}
				tableCount++;
				if (tableCount % 100 == 0) {
					log.info("Tables: " + tableCount + "/" + tableIds.length);
				}
			}
			listViewDifferences(databaseColumns);
		} finally {
			setLockTimeout(false);
		}

		//	Translated here: a result with the text of error as a tag marks the whole process as failed, and the process is
		//	complete (what failed is in the log)
		return Msg.parseTranslation(getCtx(), "@AD_Table_ID@: " + tableSynchronizedCount + "/" + tableCount
			+ " | @AD_Table_ID@ @Error@ " + tableErrorCount
			+ " | @AD_Column_ID@: " + columnSynchronizedCount + "/" + columnCount
			+ " | @AD_Column_ID@ @Error@ " + columnErrorCount
			+ (onlyMissing ? " | " + skippedCount + " differences listed, not synchronized" : "")
			+ (viewErrorCount > 0 ? " | @IsView@ @Error@ " + viewErrorCount + " (listed, not synchronized)" : ""));
	}

	/**
	 * Create the table if it does not exist and synchronize each column with differences
	 * @param table
	 * @param databaseTables names of the tables of the database
	 * @param currentColumns columns of the table in the database, null when it does not exist
	 */
	private void synchronizeTable(MTable table, Set<String> databaseTables, Map<String, DatabaseColumn> currentColumns) throws SQLException {
		String tableName = table.getTableName();
		if (!databaseTables.contains(tableName.toLowerCase())) {
			//	Creates it, or renames the previous one
			String message = table.syncDatabase(getConnection());
			commitTrx();
			currentColumns = DatabaseColumn.getColumns(getConnection(), tableName);
			if (currentColumns.isEmpty() || !DatabaseColumn.getTableNames(getConnection()).contains(tableName.toLowerCase())) {
				tableErrorCount++;
				reportFailure(tableName, message);
				return;
			}
			tableSynchronizedCount++;
			addLog(tableName + ": " + message);
		}
		if (currentColumns == null) {
			currentColumns = Collections.emptyMap();
		}

		List<Integer> upToDateColumnIds = new ArrayList<>();
		//	A copy: the synchronization of a column reads the columns of the table again
		for (MColumn column : new ArrayList<>(table.getColumnsAsList(true))) {
			if (!column.isActive() || column.isVirtualColumn()) {
				continue;
			}
			columnCount++;
			String columnName = tableName + "." + column.getColumnName();
			try {
				if (synchronizeColumn(table, column, columnName, currentColumns.get(column.getColumnName().toLowerCase()),
						isRenamePending(column, currentColumns)) && column.isRequiresSync()) {
					upToDateColumnIds.add(column.getAD_Column_ID());
				}
			} catch (Exception e) {
				//	A failed column is reported in the log and the next one continues
				columnErrorCount++;
				reportFailure(columnName, e);
			}
		}
		clearRequiresSync(upToDateColumnIds);
	}

	/**
	 * List the views of the dictionary that do not exist in the database, and the columns of a view that the view of the
	 * database does not have. A view is created by its own script, so it is only listed, never synchronized
	 * @param databaseColumns columns of the database by table, the views included
	 */
	private void listViewDifferences(Map<String, Map<String, DatabaseColumn>> databaseColumns) {
		String sql = "SELECT t.TableName, c.ColumnName FROM AD_Table t "
			+ "LEFT JOIN AD_Column c ON (c.AD_Table_ID = t.AD_Table_ID AND c.IsActive = 'Y' "
			+ "AND (c.ColumnSQL IS NULL OR TRIM(c.ColumnSQL) = '')) "
			+ "WHERE t.IsView = 'Y' AND t.IsActive = 'Y' "
			+ "ORDER BY t.TableName, c.ColumnName";
		Set<String> missingViews = new HashSet<>();
		DB.runResultSet(get_TrxName(), sql, null, resultSet -> {
			while (resultSet.next()) {
				String viewName = resultSet.getString(1);
				String columnName = resultSet.getString(2);
				//	A view always has columns: without them it does not exist
				Map<String, DatabaseColumn> viewColumns = databaseColumns.get(viewName.toLowerCase());
				if (viewColumns == null) {
					if (missingViews.add(viewName.toLowerCase())) {
						viewErrorCount++;
						addLog("@Error@ @IsView@ " + viewName + ": the view does not exist in the database (not synchronized)");
					}
				} else if (columnName != null && !viewColumns.containsKey(columnName.toLowerCase())) {
					viewErrorCount++;
					addLog("@Error@ @IsView@ " + viewName + "." + columnName + ": the column does not exist in the view (not synchronized)");
				}
			}
		}).onFailure(throwable -> addLog("@Error@ @IsView@ " + throwable.getLocalizedMessage()));
	}

	/**	The column was renamed in the dictionary and the database still has the previous one	*/
	private boolean isRenamePending(MColumn column, Map<String, DatabaseColumn> currentColumns) {
		String oldName = column.getNameOldValue();
		return !Util.isEmpty(oldName, true)
				&& !oldName.equalsIgnoreCase(column.getColumnName())
				&& currentColumns.containsKey(oldName.toLowerCase());
	}

	/**
	 * Synchronize a column if it has differences
	 * @param table
	 * @param column
	 * @param columnName name for the log
	 * @param current column of the database, null when it does not exist
	 * @param isRenamePending the previous column still exists
	 * @return true if the column was already equal to the database
	 */
	private boolean synchronizeColumn(MTable table, MColumn column, String columnName, DatabaseColumn current, boolean isRenamePending) throws SQLException {
		if (column.isDefaultValueNotValid()) {
			addLog(columnName + ": @DefaultValue@ " + column.getDefaultValue() + " is not valid for " + column.getSQLDataType() + ", it is not synchronized");
		}
		if (current != null) {
			List<String> differences = column.getDatabaseDifferences(table, current);
			if (differences.isEmpty() && !isRenamePending) {
				return true;
			}
			if (onlyMissing) {
				//	Existing column with a difference (type, default, mandatory): it is only listed
				skippedCount++;
				addLog(columnName + ": " + String.join(", ", differences) + " (difference not synchronized, only missing)");
				return false;
			}
		}

		//	An instance of its own, loaded in the transaction
		String message;
		try {
			message = new MColumn(getCtx(), column.getAD_Column_ID(), get_TrxName()).syncDatabase(getConnection());
			commitTrx();
		} catch (Exception e) {
			rollbackTrx();
			message = getMessage(e);
		}

		//	What counts is the database, not the message: compare again
		DatabaseColumn synchronizedColumn = DatabaseColumn.getColumns(getConnection(), table.getTableName())
				.get(column.getColumnName().toLowerCase());
		List<String> pending = synchronizedColumn == null
				? List.of("@AD_Column_ID@ @NotFound@")
				: column.getDatabaseDifferences(table, synchronizedColumn);
		if (!pending.isEmpty() || (isRenamePending && current != null)) {
			columnErrorCount++;
			reportFailure(columnName, String.join(", ", pending) + "<br>" + message);
			return false;
		}
		columnSynchronizedCount++;
		addLog(columnName + ": " + message);
		return false;
	}

	/**
	 * Clear the pending mark of the columns that are already equal to the database
	 */
	private void clearRequiresSync(List<Integer> columnIds) {
		if (onlyMissing || columnIds.isEmpty()) {
			return;
		}
		DB.executeUpdateEx("UPDATE AD_Column SET RequiresSync = 'N', NameOldValue = NULL WHERE AD_Column_ID IN ("
				+ columnIds.stream().map(String::valueOf).collect(Collectors.joining(",")) + ")", get_TrxName());
		commitTrx();
	}

	/**
	 * Limit the time waiting for the lock of a table. It is a value of the session, so it is restored at the end
	 */
	private void setLockTimeout(boolean isLimited) {
		if (!DB.isPostgreSQL()) {
			return;
		}
		try {
			DB.executeUpdateEx(isLimited ? "SET lock_timeout = '" + LOCK_TIMEOUT + "'" : "RESET lock_timeout", get_TrxName());
			commitTrx();
		} catch (Exception e) {
			log.warning(getMessage(e));
			rollbackTrx();
		}
	}

	private Connection getConnection() {
		return Trx.get(get_TrxName(), true).getConnection();
	}

	/**	Every table and column is confirmed on its own: a failure does not undo the previous ones	*/
	private void commitTrx() {
		try {
			Trx.get(get_TrxName(), true).commit(true);
		} catch (SQLException e) {
			throw new AdempiereException(e);
		}
	}

	private void rollbackTrx() {
		Trx.get(get_TrxName(), true).rollback();
	}

	private String getMessage(Exception e) {
		return e.getLocalizedMessage() == null ? e.toString() : e.getLocalizedMessage();
	}

	private void reportFailure(String name, Exception e) {
		reportFailure(name, getMessage(e));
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
		rollbackTrx();
	}
}
