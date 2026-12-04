package org.spin.service.grpc.util.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SqlUtilTest {

	@Test
	void mainQueryPositionIgnoresParenthesisAndLiterals() {
		String sql = "SELECT (SELECT 1 FROM A) x, ')' y FROM B";
		assertFalse(SqlUtil.isMainQueryPosition(sql, sql.indexOf("FROM A")));
		assertTrue(SqlUtil.isMainQueryPosition(sql, sql.indexOf("FROM B")));
	}

	@Test
	void escapedQuoteInsideLiteralKeepsLiteralState() {
		String sql = "SELECT 'it''s (not' z FROM B";
		assertTrue(SqlUtil.isMainQueryPosition(sql, sql.indexOf("FROM B")));
	}

	@Test
	void mainCommaIgnoresNestedAndLiteralCommas() {
		String sql = "FROM A a LEFT JOIN C c ON (x, ',') , B b";
		assertEquals(sql.indexOf(") ,") + 2, SqlUtil.indexOfMainComma(sql));
		assertEquals(-1, SqlUtil.indexOfMainComma("FROM A a WHERE x IN (1, 2) AND y = ','"));
	}

	@Test
	void mainOrderByStillIgnoresSubSelects() {
		String sql = "SELECT * FROM A WHERE x = (SELECT y FROM B ORDER BY y LIMIT 1) ORDER BY z";
		assertEquals(sql.lastIndexOf(" ORDER BY z"), OrderByUtil.getMainOrderByPosition(sql));
		assertEquals(-1, OrderByUtil.getMainOrderByPosition("SELECT * FROM A WHERE x = (SELECT y FROM B ORDER BY y)"));
	}

}
