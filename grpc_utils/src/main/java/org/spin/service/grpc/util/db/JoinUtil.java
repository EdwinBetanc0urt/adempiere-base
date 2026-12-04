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

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Class for handle SQL JOIN
 * @author Edwin Betancourt, EdwinBetanc0urt@outlook.com, https://github.com/EdwinBetanc0urt
 */
public class JoinUtil {

	/**	Logger	*/
	private static final Logger log = Logger.getLogger(JoinUtil.class.getName());

	/**	Words that can follow a table name and are not an alias	*/
	private static final Set<String> RESERVED_AFTER_TABLE = new HashSet<>(Arrays.asList(
		"WHERE", "ORDER", "GROUP", "HAVING", "UNION", "LIMIT", "OFFSET",
		"JOIN", "LEFT", "RIGHT", "INNER", "FULL", "CROSS", "SELF", "ON"
	));

	private static final Pattern FROM_START_PATTERN = Pattern.compile(
		"^\\s*FROM\\b",
		Pattern.CASE_INSENSITIVE | Pattern.DOTALL
	);

	/** `tableName [AS] alias` followed by the rest of the sql	*/
	private static final Pattern LOOSE_TABLE_PATTERN = Pattern.compile(
		"^\\s*(\\S+)(?:\\s+AS)?\\s+(\\S+)(.*)$",
		Pattern.CASE_INSENSITIVE | Pattern.DOTALL
	);

	/**
	 * Replace the first comma (old style join `FROM A a, B b`) of the main `FROM` clause with an explicit
	 * `LEFT JOIN B b ON (1=1)`. The comma is searched at parenthesis depth 0 and outside string literals,
	 * so parentheses or commas inside the `ON (...)` of previous joins do not affect it.
	 * @param sql sql that starts with `FROM`
	 * @return the sql with the explicit join, or the same sql if there is no comma to replace
	 */
	public static String fixSqlFromClause(String sql) {
		if (sql == null || !FROM_START_PATTERN.matcher(sql).find()) {
			log.fine("The SQL does not start with FROM, it is not changed: " + sql);
			return sql;
		}

		final int commaPosition = SqlUtil.indexOfMainComma(sql);
		if (commaPosition < 0) {
			log.fine("The FROM clause has no comma to replace, it is not changed: " + sql);
			return sql;
		}

		final String initialSqlPart = sql.substring(0, commaPosition).trim();
		Matcher matcher = LOOSE_TABLE_PATTERN.matcher(sql.substring(commaPosition + 1));
		if (!matcher.matches()) {
			log.fine("Could not parse the table after the comma, it is not changed: " + sql);
			return sql;
		}

		String tableName = matcher.group(1).trim();
		String aliasName = matcher.group(2).trim();
		String remainingSql = matcher.group(3);
		if (RESERVED_AFTER_TABLE.contains(aliasName.toUpperCase())) {
			// without alias, the second token is the next clause: use the table name as alias
			remainingSql = " " + aliasName + remainingSql;
			aliasName = tableName;
		}

		final String newJoinClause = String.format("LEFT JOIN %s %s ON (1=1)", tableName, aliasName);
		return " " + initialSqlPart + " " + newJoinClause + remainingSql;
	}

}
