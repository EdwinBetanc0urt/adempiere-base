/************************************************************************************
 * Copyright (C) 2018-present E.R.P. Consultores y Asociados, C.A.                  *
 * Contributor(s): Edwin Betancourt, EdwinBetanc0urt@outlook.com                    *
 * This program is free software: you can redistribute it and/or modify             *
 * it under the terms of the GNU General Public License as published by             *
 * the Free Software Foundation, either version 2 of the License, or                *
 * (at your option) any later version.                                              *
 * This program is distributed in the hope that it will be useful,                  *
 * but WITHOUT ANY WARRANTY; without even the implied warranty of                   *
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the                     *
 * GNU General Public License for more details.                                     *
 * You should have received a copy of the GNU General Public License                *
 * along with this program. If not, see <https://www.gnu.org/licenses/>.            *
 ************************************************************************************/
package org.spin.service.grpc.util.db;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.compiere.util.DB;

/**
 * Class for handle SQL Count records
 * @author Edwin Betancourt, EdwinBetanc0urt@outlook.com, https://github.com/EdwinBetanc0urt
 */
public class CountUtil {

	/**
	 * Count records
	 * @param sql
	 * @param tableName
	 * @param parameters
	 * @return
	 */
	public static int countRecords(String sql, String tableName, List<Object> parameters) {
		return countRecords(sql, tableName, parameters, null);
	}

	/**
	 * Count records using transaction name
	 * @param sql
	 * @param tableName
	 * @param parameters
	 * @param transactionName
	 * @return
	 */
	public static int countRecords(String sql, String tableName, List<Object> parameters, String transactionName) {
		return countRecords(sql, tableName, null, parameters, transactionName);
	}
	
	/**
	 * Count records
	 * @param sql
	 * @param tableName
	 * @param tableNameAlias
	 * @param parameters
	 * @return
	 */
	public static int countRecords(String sql, String tableName, String tableNameAlias, List<Object> parameters) {
		return countRecords(sql, tableName, tableNameAlias, parameters, null);
	}

	/**
	 * Count records using transaction name
	 * @param sql
	 * @param tableName
	 * @param tableNameAlias
	 * @param parameters
	 * @param transactionName
	 * @return
	 */
	public static int countRecords(String originalSql, String tableName, String tableNameAlias, List<Object> parameters, String transactionName) {
		final String queryCount = getCountQuery(originalSql, tableName, tableNameAlias);
		if (queryCount == null) {
			// whitout `FROM` clause
			return 0;
		}

		// Ensure parameters list is not null for `DB.getSQLValueEx`
		if (parameters == null) {
			parameters = new ArrayList<Object>();
		}

		// Execute the count query using Adempiere's DB utility.
		int recordsLength = DB.getSQLValueEx(transactionName, queryCount, parameters);
		return recordsLength;
	}

	/**
	 * Build the count query from a select query, keeping the main `FROM` clause and removing the main `ORDER BY`.
	 * The main `FROM` is the one at parenthesis depth 0, so a sub-select over the same table
	 * (e.g. a display column or a circular reference) is never taken as the main one.
	 * @param originalSql select query
	 * @param tableName main table name
	 * @param tableNameAlias main table alias, can be null
	 * @return count query, or null if the main `FROM` clause was not found
	 */
	public static String getCountQuery(String originalSql, String tableName, String tableNameAlias) {
		// tableName tableName, tableName AS tableName
		String tableWithAliases = FromUtil.getPatternTableName(tableName, tableNameAlias);

		String regex = "\\s+(FROM)\\s+(" + tableWithAliases + ")"
			+ "\\s+(\\bWHERE\\b|\\bORDER\\s+BY\\b|"
			+ "((LEFT|INNER|RIGHT|FULL|SELF|CROSS)\\s+(OUTER\\s+){0,1}){0,1}JOIN)"
		;

		// remove comments and duplicated spaces
		final String sql = SqlUtil.cleanSQL(originalSql);

		// without JOIN/WHERE/ORDER BY
		String regexSimply = "\\s+(FROM)\\s+(" + tableWithAliases + ")";

		// first, the `FROM` of the main query (depth 0), then the nested ones as before
		int positionFrom = getFromPosition(sql, regex, true);
		if (positionFrom < 0) {
			positionFrom = getFromPosition(sql, regexSimply, true);
		}
		if (positionFrom < 0) {
			positionFrom = getFromPosition(sql, regex, false);
		}
		if (positionFrom < 0) {
			positionFrom = getFromPosition(sql, regexSimply, false);
		}
		if (positionFrom < 0) {
			return null;
		}

		String selectColumn = "SELECT COUNT(*) ";

		// verify if has DISTINCT
		if (SelectUtil.isDistinct(sql)) {
			// TODO: Add support with first column
			// String firstSelectColumn = "*";
			// selectColumn = "SELECT COUNT(DISTINCT " + firstSelectColumn + ") ";
		}

		String queryCount = selectColumn + sql.substring(positionFrom, sql.length());
		// remove order by clause
		return OrderByUtil.removeOrderBy(queryCount);
	}

	/**
	 * Position of the `FROM` that matches the regex
	 * @param sql clean SQL
	 * @param regex pattern of `FROM table ...`
	 * @param onlyMainQuery true to accept only matches at parenthesis depth 0 (not inside sub-selects),
	 * false to return the first match wherever it is
	 * @return position of the whitespace before `FROM`, or -1 if there is no match
	 */
	private static int getFromPosition(String sql, String regex, boolean onlyMainQuery) {
		Matcher matcher = Pattern.compile(
			regex,
			Pattern.CASE_INSENSITIVE | Pattern.DOTALL
		).matcher(sql);
		List<MatchResult> fromParts = matcher.results()
			.collect(
				Collectors.toList()
			)
		;
		for (MatchResult fromPart : fromParts) {
			if (!onlyMainQuery || SqlUtil.isMainQueryPosition(sql, fromPart.start())) {
				return fromPart.start();
			}
		}
		return -1;
	}

}
