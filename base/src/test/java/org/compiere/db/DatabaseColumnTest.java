package org.compiere.db;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Comparison of the definition of the dictionary with the column of the database
 */
class DatabaseColumnTest {

	@ParameterizedTest(name = "{0}({1},{2}) with {3} => {4}")
	@CsvSource(delimiter = '|', nullValues = "null", value = {
		//	Equal
		"numeric|10|0|NUMBER(10)|null",
		"numeric|0|0|NUMBER(10)|null",
		"numeric|0|0|NUMBER|null",
		"varchar|60|0|NVARCHAR2(60)|null",
		"varchar|2|0|CHAR(2)|null",
		"bpchar|1|0|CHAR(1)|null",
		"timestamp|29|6|DATE|null",
		"text|2147483647|0|CLOB|null",
		"jsonb|2147483647|0|CLOB|null",
		"bytea|2147483647|0|BLOB|null",
		"_text|2147483647|0|TEXT[]|null",
		"varchar|60|0|NVARCHAR2(0)|null",
		//	A CHAR and a VARCHAR of the same length accept the same values
		"bpchar|60|0|NVARCHAR2(60)|null",
		"bpchar|3|0|NVARCHAR2(3)|null",
		//	Wider in the database: it is never made shorter
		"varchar|255|0|VARCHAR2(40)|null",
		"varchar|2147483647|0|NVARCHAR2(60)|null",
		"varchar|5|0|CHAR(1)|null",
		"bpchar|5|0|NVARCHAR2(3)|null",
		"text|2147483647|0|NVARCHAR2(60)|null",
		//	Size
		"varchar|60|0|NVARCHAR2(255)|NVARCHAR2(255)",
		"numeric|14|2|NUMBER|NUMBER",
		"numeric|10|0|NUMBER|NUMBER",
		"numeric|14|2|NUMBER(10)|NUMBER(10)",
		//	A longer CHAR would fill the values with blanks
		"bpchar|1|0|CHAR(20)|VARCHAR2(20)",
		"bpchar|3|0|NVARCHAR2(5)|NVARCHAR2(5)",
		//	Type
		"int4|10|0|NVARCHAR2(10)|NVARCHAR2(10)",
		"varchar|2000|0|CLOB|CLOB",
		"varchar|10|0|NUMBER(10)|NUMBER(10)",
		"int4|10|0|NUMBER(10)|NUMBER(10)",
		"timestamptz|35|6|DATE|DATE",
	})
	void comparesType(String typeName, int size, int scale, String dictionaryType, String expected) {
		assertEquals(expected, new DatabaseColumn("x", typeName, size, scale, false, false, null).getRequiredType(dictionaryType));
	}

	@ParameterizedTest(name = "{1} with {2} ({0}) => {3}")
	@CsvSource(delimiter = '|', quoteCharacter = '"', nullValues = "null", value = {
		"bpchar|'N'::bpchar|'N'|true",
		"varchar|'DR'::character varying|'DR'|true",
		"varchar|'a::b'::character varying(10)|'a::b'|true",
		"varchar|'It''s'::character varying|'It''s'|true",
		"varchar|null|'N'|false",
		"varchar|NULL::character varying|'N'|false",
		//	The previous comparison accepted it because it starts with the same text
		"varchar|'DRAFT'::character varying|'DR'|false",
		"varchar|'01'::character varying|'1'|false",
		"numeric|(0)::numeric|0|true",
		"numeric|'0'::numeric|0|true",
		"numeric|0.0|0|true",
		"numeric|'-1'::integer|-1|true",
		"numeric|100|10|false",
		"numeric|NULL::numeric|NULL|true",
		"numeric|null|NULL|true",
		"numeric|1|NULL|false",
		"timestamp|now()|SYSDATE|true",
		"timestamp|CURRENT_TIMESTAMP|SYSDATE|true",
		"timestamp|('now'::text)::timestamp without time zone|'2020-01-01'|false",
	})
	void comparesDefault(String typeName, String databaseDefault, String dictionaryDefault, boolean expected) {
		assertEquals(expected, new DatabaseColumn("x", typeName, 10, 0, false, false, databaseDefault).isSameDefault(dictionaryDefault));
	}

	@ParameterizedTest(name = "{0} => {1}")
	@CsvSource(delimiter = '|', value = {
		"bpchar|true",
		"character|true",
		"char|true",
		"varchar|false",
		"text|false",
		"numeric|false",
	})
	void detectsFixedCharacter(String typeName, boolean expected) {
		assertEquals(expected, new DatabaseColumn("x", typeName, 3, 0, false, false, null).isFixedCharacter());
	}

	@Test
	void splitsStatementsOutsideQuotes() {
		assertEquals(List.of("ALTER TABLE x ALTER COLUMN y SET DEFAULT 'a; b''s; c'", "UPDATE x SET y=1"),
				DatabaseColumn.splitStatements("ALTER TABLE x ALTER COLUMN y SET DEFAULT 'a; b''s; c'; UPDATE x SET y=1; "));
	}

	@Test
	void removesCastFromDefault() {
		assertEquals("'7'", new DatabaseColumn("x", "varchar", 20, 0, false, false, "'7'::character varying").getDefaultExpression());
		assertEquals("'0'", new DatabaseColumn("x", "numeric", 0, 0, false, false, "(0)::numeric").getDefaultExpression());
		assertEquals("now()", new DatabaseColumn("x", "timestamp", 0, 0, false, false, "now()").getDefaultExpression());
	}
}
