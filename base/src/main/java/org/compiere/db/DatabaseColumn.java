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
package org.compiere.db;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.compiere.util.DB;

/**
 *	Definition that a column really has in the database, and its comparison with the definition of the dictionary.
 *	The type of the dictionary is always the one returned by DisplayType.getSQLDataType (Oracle notation), the same used
 *	to create the column: what is compared and what is created can not be different.
 *	@author Gabriel Escalona
 */
public class DatabaseColumn {

	private static final Pattern TYPE_PATTERN = Pattern.compile("(\\w+)\\s*(?:\\(\\s*(\\d+)\\s*\\))?");
	/**	Cast at the end of a default value: 'N'::character varying, (0)::numeric(10,0)	*/
	private static final Pattern CAST_PATTERN = Pattern.compile(
			"^(.*)::[a-z_][a-z_ \"]*(?:\\(\\d+(?:,\\s*\\d+)?\\))?(?:[a-z_ ]*)(?:\\[\\])?$", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
	private static final Set<String> CURRENT_TIME_EXPRESSIONS = Set.of("sysdate", "now()", "current_timestamp",
			"current_date", "getdate()", "statement_timestamp()", "transaction_timestamp()", "localtimestamp");
	private static final String CURRENT_TIME = "now()";
	/**	From this size a type is reported without limit by the driver	*/
	private static final int UNLIMITED_NUMERIC_PRECISION = 1000;

	private enum Family { NUMERIC, INTEGER, VARCHAR, CHAR, TEXT, BINARY, TIMESTAMP, TEXT_ARRAY, OTHER }

	private final String name;
	private final String typeName;
	private final int size;
	private final int scale;
	private final boolean notNull;
	private final boolean primaryKey;
	private final String defaultValue;

	public DatabaseColumn(String name, String typeName, int size, int scale, boolean notNull, boolean primaryKey, String defaultValue) {
		this.name = name;
		this.typeName = typeName == null ? "" : typeName;
		this.size = size;
		this.scale = scale;
		this.notNull = notNull;
		this.primaryKey = primaryKey;
		this.defaultValue = defaultValue;
	}

	public String getName() {
		return name;
	}

	public int getSize() {
		return size;
	}

	public boolean isNotNull() {
		return notNull;
	}

	/**	Part of the primary key of the table	*/
	public boolean isPrimaryKey() {
		return primaryKey;
	}

	/**	Default value as the database reports it, or null when it has none	*/
	public String getDefaultValue() {
		return defaultValue;
	}

	/**
	 * Get the default value without its casts, so it is also valid for another data type: '7'::character varying is '7'
	 */
	public String getDefaultExpression() {
		String expression = removeCasts(defaultValue);
		//	A number can be used as text
		return expression.matches("-?\\d+(\\.\\d+)?") ? "'" + expression + "'" : expression;
	}

	/**	Has a default value different from NULL	*/
	public boolean hasDefaultValue() {
		return normalizeDefault(defaultValue) != null;
	}

	/**	Stores numbers without decimals	*/
	public boolean isInteger() {
		Family family = getFamily();
		return family == Family.INTEGER || (family == Family.NUMERIC && !isUnlimitedNumeric() && scale == 0);
	}

	/**
	 * The column has a fixed length text (CHAR): its values are read with trailing blanks
	 */
	public boolean isFixedCharacter() {
		return getFamily() == Family.CHAR;
	}

	/**	Stores text	*/
	public boolean isCharacter() {
		Family family = getFamily();
		return family == Family.VARCHAR || family == Family.CHAR || family == Family.TEXT;
	}

	/**	Type for the messages	*/
	public String getTypeDescription() {
		switch (getFamily()) {
			case NUMERIC:
				return isUnlimitedNumeric() ? typeName : typeName + "(" + size + "," + scale + ")";
			case VARCHAR:
			case CHAR:
				return size == Integer.MAX_VALUE ? typeName : typeName + "(" + size + ")";
			default:
				return typeName;
		}
	}

	private Family getFamily() {
		String type = typeName.toLowerCase();
		if (type.startsWith("timestamp")) {
			//	With time zone is another type; Oracle reports the precision: TIMESTAMP(6)
			return type.contains("tz") || type.contains("zone") ? Family.OTHER : Family.TIMESTAMP;
		}
		switch (type) {
			case "numeric":
			case "decimal":
			case "number":
				return Family.NUMERIC;
			case "int2":
			case "int4":
			case "int8":
			case "smallint":
			case "integer":
			case "bigint":
			case "smallserial":
			case "serial":
			case "bigserial":
				return Family.INTEGER;
			case "varchar":
			case "varchar2":
			case "nvarchar2":
			case "character varying":
				return Family.VARCHAR;
			case "bpchar":
			case "char":
			case "nchar":
			case "character":
				return Family.CHAR;
			//	A long text of the dictionary can be stored on purpose in a structured type
			case "text":
			case "clob":
			case "nclob":
			case "json":
			case "jsonb":
			case "xml":
				return Family.TEXT;
			case "bytea":
			case "blob":
			case "oid":
				return Family.BINARY;
			case "_text":
			case "_varchar":
			case "text[]":
				return Family.TEXT_ARRAY;
			case "date":
				//	In Oracle it includes the time, in PostgreSQL it does not
				return DB.isOracle() ? Family.TIMESTAMP : Family.OTHER;
			default:
				return Family.OTHER;
		}
	}

	private boolean isUnlimitedNumeric() {
		return size <= 0 || size > UNLIMITED_NUMERIC_PRECISION || scale == -127;
	}

	/**
	 * Compare the type and the size with the type of the dictionary
	 * @param dictionaryType type of the dictionary, in Oracle notation (DisplayType.getSQLDataType)
	 * @return type the column must be changed to (Oracle notation) or null when there is nothing to change
	 */
	public String getRequiredType(String dictionaryType) {
		if (dictionaryType == null) {
			return null;
		}
		Family family = getFamily();
		if (dictionaryType.toUpperCase().startsWith("TEXT[")) {
			return family == Family.TEXT_ARRAY ? null : dictionaryType;
		}
		Matcher matcher = TYPE_PATTERN.matcher(dictionaryType.trim());
		if (!matcher.matches()) {
			return null;
		}
		int length = matcher.group(2) == null ? 0 : Integer.parseInt(matcher.group(2));
		switch (matcher.group(1).toUpperCase()) {
			case "NUMBER":
				//	A NUMERIC without precision accepts any value: it is not a difference
				if (family == Family.NUMERIC && (isUnlimitedNumeric() || (length > 0 && size == length && scale == 0))) {
					return null;
				}
				return dictionaryType;
			case "DATE":
				return family == Family.TIMESTAMP ? null : dictionaryType;
			case "CLOB":
				return family == Family.TEXT ? null : dictionaryType;
			case "BLOB":
				return family == Family.BINARY ? null : dictionaryType;
			case "VARCHAR2":
			case "NVARCHAR2":
				if (length == 0 && isCharacter()) {
					return null;	//	The dictionary does not define the length
				}
				if (isWideEnough(family, length)) {
					return null;
				}
				return dictionaryType;
			case "CHAR":
				if (length == 0 && isCharacter()) {
					return null;
				}
				if (isWideEnough(family, length)) {
					return null;
				}
				//	A longer CHAR would fill the existing values with blanks
				return length == 1 ? dictionaryType : "VARCHAR2(" + length + ")";
			default:
				return null;
		}
	}

	/**
	 * A text column of the database that accepts every value of the length of the dictionary is not changed:
	 * - a CHAR and a VARCHAR of the same length accept the same values (converting a CHAR changes the values it is
	 *   read with, e.g. 'S  ' of AD_Role.UserLevel, the value of its list);
	 * - a wider one is never made shorter: it would fail when a value does not fit, every time the column is
	 *   synchronized, or it would lose room that the data uses (e.g. a message ID longer than the dictionary)
	 * @param family family of the database column
	 * @param length length of the dictionary
	 * @return true when the database column is equal or wider
	 */
	private boolean isWideEnough(Family family, int length) {
		if (family == Family.TEXT) {
			return true;
		}
		return (family == Family.VARCHAR || family == Family.CHAR) && size >= length;
	}

	/**
	 * Compare the default value
	 * @param dictionaryDefault default value of the dictionary as SQL expression
	 * @return true if the database has the same default value
	 */
	public boolean isSameDefault(String dictionaryDefault) {
		String expected = normalizeDefault(dictionaryDefault);
		String current = normalizeDefault(defaultValue);
		if (expected == null || current == null) {
			return expected == null && current == null;
		}
		if (expected.equals(current)) {
			return true;
		}
		//	A quoted value is text, 01 and 1 are not the same
		if (isCharacter()) {
			return false;
		}
		try {
			return new BigDecimal(expected).compareTo(new BigDecimal(current)) == 0;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	/**
	 * Remove casts, parentheses and quotes: (0)::numeric is 0, 'N'::bpchar is N
	 * @return value or null when there is no default value
	 */
	static String normalizeDefault(String value) {
		if (value == null || value.trim().isEmpty()) {
			return null;
		}
		String result = removeCasts(value);
		if (result.equalsIgnoreCase("NULL")) {
			return null;
		}
		if (CURRENT_TIME_EXPRESSIONS.contains(result.toLowerCase())) {
			return CURRENT_TIME;
		}
		if (result.length() >= 2 && result.startsWith("'") && result.endsWith("'")) {
			return result.substring(1, result.length() - 1).replace("''", "'");
		}
		return result;
	}

	private static String removeCasts(String value) {
		String result = value.trim();
		while (true) {
			String previous = result;
			Matcher matcher = CAST_PATTERN.matcher(result);
			if (matcher.matches()) {
				result = matcher.group(1).trim();
			}
			if (isEnclosed(result)) {
				result = result.substring(1, result.length() - 1).trim();
			}
			if (result.equals(previous)) {
				return result;
			}
		}
	}

	/**
	 * Split a list of statements by DB.SQLSTATEMENT_SEPARATOR, except inside a quoted text (a default value can contain it)
	 * @param sql
	 * @return statements, without the empty ones
	 */
	public static List<String> splitStatements(String sql) {
		List<String> statements = new ArrayList<>();
		boolean isQuoted = false;
		int start = 0;
		for (int i = 0; i < sql.length(); i++) {
			if (sql.charAt(i) == '\'') {
				isQuoted = !isQuoted;
			} else if (!isQuoted && sql.startsWith(DB.SQLSTATEMENT_SEPARATOR, i)) {
				statements.add(sql.substring(start, i));
				start = i + DB.SQLSTATEMENT_SEPARATOR.length();
				i = start - 1;
			}
		}
		statements.add(sql.substring(start));
		statements.removeIf(statement -> statement.trim().isEmpty());
		return statements;
	}

	/**	The first parenthesis is closed by the last one	*/
	private static boolean isEnclosed(String value) {
		if (value.length() < 2 || value.charAt(0) != '(' || value.charAt(value.length() - 1) != ')') {
			return false;
		}
		int depth = 0;
		boolean isQuoted = false;
		for (int i = 0; i < value.length(); i++) {
			char character = value.charAt(i);
			if (character == '\'') {
				isQuoted = !isQuoted;
			} else if (!isQuoted && character == '(') {
				depth++;
			} else if (!isQuoted && character == ')') {
				depth--;
				if (depth == 0 && i < value.length() - 1) {
					return false;
				}
			}
		}
		return depth == 0;
	}

	/**
	 * Get the names of the tables (without the views) of the database
	 * @param connection
	 * @return names in lower case
	 */
	public static Set<String> getTableNames(Connection connection) throws SQLException {
		Set<String> tableNames = new HashSet<>();
		try (ResultSet rs = connection.getMetaData().getTables(DB.getDatabase().getCatalog(), DB.getDatabase().getSchema(),
				"%", new String[] {"TABLE", "PARTITIONED TABLE"})) {
			while (rs.next()) {
				tableNames.add(rs.getString("TABLE_NAME").toLowerCase());
			}
		}
		return tableNames;
	}

	/**
	 * Get the columns of a table
	 * @param connection
	 * @param tableName
	 * @return columns by name in lower case, empty when the table does not exist
	 */
	public static Map<String, DatabaseColumn> getColumns(Connection connection, String tableName) throws SQLException {
		DatabaseMetaData metaData = connection.getMetaData();
		String name = tableName;
		if (metaData.storesUpperCaseIdentifiers()) {
			name = name.toUpperCase();
		} else if (metaData.storesLowerCaseIdentifiers()) {
			name = name.toLowerCase();
		}
		return getAllColumns(connection, metaData, name).getOrDefault(tableName.toLowerCase(), Collections.emptyMap());
	}

	/**
	 * Get the columns of every table with only one reading of the database metadata
	 * @param connection
	 * @return columns by table name and column name, both in lower case
	 */
	public static Map<String, Map<String, DatabaseColumn>> getAllColumns(Connection connection) throws SQLException {
		return getAllColumns(connection, connection.getMetaData(), null);
	}

	private static Map<String, Map<String, DatabaseColumn>> getAllColumns(Connection connection, DatabaseMetaData metaData, String tableName) throws SQLException {
		String catalog = DB.getDatabase().getCatalog();
		String schema = DB.getDatabase().getSchema();
		Set<String> primaryKeys = new HashSet<>();
		try (ResultSet rs = metaData.getPrimaryKeys(catalog, schema, tableName)) {
			while (rs.next()) {
				primaryKeys.add((rs.getString("TABLE_NAME") + "." + rs.getString("COLUMN_NAME")).toLowerCase());
			}
		}
		//	The table name is a pattern: the underscore is any character
		String tablePattern = tableName == null ? "%" : tableName.replace("_", metaData.getSearchStringEscape() + "_");
		Map<String, Map<String, DatabaseColumn>> tables = new HashMap<>();
		try (ResultSet rs = metaData.getColumns(catalog, schema, tablePattern, "%")) {
			while (rs.next()) {
				//	Oracle needs the default value (LONG) before the rest of the columns
				String defaultValue = rs.getString("COLUMN_DEF");
				String table = rs.getString("TABLE_NAME").toLowerCase();
				String column = rs.getString("COLUMN_NAME").toLowerCase();
				tables.computeIfAbsent(table, key -> new HashMap<>()).put(column, new DatabaseColumn(
						column,
						rs.getString("TYPE_NAME"),
						rs.getInt("COLUMN_SIZE"),
						rs.getInt("DECIMAL_DIGITS"),
						DatabaseMetaData.columnNoNulls == rs.getInt("NULLABLE"),
						primaryKeys.contains(table + "." + column),
						defaultValue));
			}
		}
		return tables;
	}
}
