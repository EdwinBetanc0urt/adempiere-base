package org.spin.service.grpc.util.db;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class JoinUtilTest {

	@Test
	void commaIsReplacedByLeftJoin() {
		assertEquals(
			" FROM A a LEFT JOIN B b ON (1=1) WHERE a.A_ID = b.A_ID",
			JoinUtil.fixSqlFromClause("FROM A a, B b WHERE a.A_ID = b.A_ID")
		);
	}

	@Test
	void asKeywordIsOptional() {
		assertEquals(
			" FROM A AS a LEFT JOIN B b ON (1=1) WHERE 1=1",
			JoinUtil.fixSqlFromClause("FROM A AS a, B AS b WHERE 1=1")
		);
	}

	@Test
	void previousJoinWithSimpleOn() {
		assertEquals(
			" FROM A a INNER JOIN C c ON (c.A_ID = a.A_ID) LEFT JOIN B b ON (1=1) WHERE 1=1",
			JoinUtil.fixSqlFromClause("FROM A a INNER JOIN C c ON (c.A_ID = a.A_ID), B b WHERE 1=1")
		);
	}

	@Test
	void previousJoinWithNestedParenthesisAndCommasInOn() {
		assertEquals(
			" FROM A a LEFT JOIN C c ON (c.A_ID = a.A_ID AND (c.X IS NULL OR COALESCE(c.Y, ',') = ')')) LEFT JOIN B b ON (1=1) WHERE 1=1",
			JoinUtil.fixSqlFromClause("FROM A a LEFT JOIN C c ON (c.A_ID = a.A_ID AND (c.X IS NULL OR COALESCE(c.Y, ',') = ')')), B b WHERE 1=1")
		);
	}

	@Test
	void withoutAliasUsesTableNameAndKeepsNextClause() {
		assertEquals(
			" FROM A a LEFT JOIN B B ON (1=1) WHERE 1=1",
			JoinUtil.fixSqlFromClause("FROM A a, B WHERE 1=1")
		);
	}

	@Test
	void withoutCommaIsUnchanged() {
		String sql = "FROM A a INNER JOIN C c ON (c.A_ID = a.A_ID) WHERE a.X IN (1, 2)";
		assertEquals(sql, JoinUtil.fixSqlFromClause(sql));
	}

	@Test
	void notStartingWithFromIsUnchanged() {
		String sql = "SELECT * FROM A a, B b";
		assertEquals(sql, JoinUtil.fixSqlFromClause(sql));
	}

}
