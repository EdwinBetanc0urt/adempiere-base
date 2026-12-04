package org.spin.service.grpc.util.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/**
 * Count query must keep the `FROM` of the main query, never one inside a sub-select
 * (ticket #25834: display column of M_InOutLine with a sub-select over M_InOutLine)
 */
class CountUtilTest {

	/** Count query with the whitespace normalized (the util keeps the space of the original FROM) */
	private static String count(String sql, String tableName, String alias) {
		String query = CountUtil.getCountQuery(sql, tableName, alias);
		return query == null ? null : query.replaceAll("\\s+", " ");
	}

	@Test
	void nestedSubSelectOverSameTableInSelectListIsSkipped() {
		String sql = "SELECT M_InOutLine.*, "
			+ "(SELECT NVL((SELECT COUNT(*) FROM M_InOutLine WHERE M_RMALine.M_InOutLine_ID=M_InOutLine.M_InOutLine_ID),'') "
			+ "FROM M_RMALine WHERE M_InOutLine.M_RMALine_ID=M_RMALine.M_RMALine_ID) AS \"DisplayColumn_M_RMALine_ID\", "
			+ "(SELECT NVL(M_Shipper.Name,'') FROM M_Shipper WHERE M_InOutLine.M_Shipper_ID=M_Shipper.M_Shipper_ID) AS \"DisplayColumn_M_Shipper_ID\" "
			+ "FROM M_InOutLine AS M_InOutLine "
			+ "LEFT JOIN AD_Org AS AD_OrgTrx_ID_AD_Org ON(AD_OrgTrx_ID_AD_Org.AD_Org_ID = M_InOutLine.AD_OrgTrx_ID) "
			+ "WHERE M_InOutLine.IsActive = 'Y' "
			+ "AND EXISTS(SELECT 1 FROM M_InOutLine il LEFT JOIN C_OrderLine ol ON (ol.Ref_InOutLine_ID = il.M_InOutLine_ID) WHERE il.M_InOut_ID = M_InOutLine.M_InOut_ID) "
			+ "ORDER BY M_InOutLine.Line";
		assertEquals(
			"SELECT COUNT(*) FROM M_InOutLine AS M_InOutLine "
				+ "LEFT JOIN AD_Org AS AD_OrgTrx_ID_AD_Org ON(AD_OrgTrx_ID_AD_Org.AD_Org_ID = M_InOutLine.AD_OrgTrx_ID) "
				+ "WHERE M_InOutLine.IsActive = 'Y' "
				+ "AND EXISTS(SELECT 1 FROM M_InOutLine il LEFT JOIN C_OrderLine ol ON (ol.Ref_InOutLine_ID = il.M_InOutLine_ID) WHERE il.M_InOut_ID = M_InOutLine.M_InOut_ID)",
			count(sql, "M_InOutLine", null)
		);
	}

	@Test
	void simpleQueryIsUnchanged() {
		assertEquals(
			"SELECT COUNT(*) FROM C_Invoice AS i WHERE i.IsActive = 'Y'",
			count("SELECT i.* FROM C_Invoice AS i WHERE i.IsActive = 'Y' ORDER BY i.DocumentNo", "C_Invoice", "i")
		);
	}

	@Test
	void subSelectWithAliasInWhereIsNotTheMainFrom() {
		String sql = "SELECT o.* FROM C_Order o WHERE EXISTS(SELECT 1 FROM C_Order WHERE C_Order.Ref_Order_ID = o.C_Order_ID)";
		assertEquals(
			"SELECT COUNT(*) FROM C_Order o WHERE EXISTS(SELECT 1 FROM C_Order WHERE C_Order.Ref_Order_ID = o.C_Order_ID)",
			count(sql, "C_Order", "o")
		);
	}

	@Test
	void mainFromWithoutWhereNorJoinSkipsNestedOne() {
		String sql = "SELECT T.*, (SELECT COUNT(*) FROM T WHERE T.Parent_ID = T.T_ID) AS Children FROM T";
		assertEquals("SELECT COUNT(*) FROM T", count(sql, "T", null));
	}

	@Test
	void parenthesisInsideLiteralsDoNotUnbalanceDepth() {
		String sql = "SELECT '(' || T.Name || ' - ' AS Label, "
			+ "(SELECT COUNT(*) FROM T WHERE T.Parent_ID = T.T_ID) AS Children "
			+ "FROM T WHERE T.Name <> ')' ORDER BY T.Name";
		assertEquals("SELECT COUNT(*) FROM T WHERE T.Name <> ')'", count(sql, "T", null));
	}

	@Test
	void queryWrappedAsDerivedTableKeepsPreviousBehavior() {
		String sql = "SELECT * FROM (SELECT T.* FROM T WHERE T.IsActive = 'Y') x";
		assertEquals(
			"SELECT COUNT(*) FROM T WHERE T.IsActive = 'Y') x",
			count(sql, "T", null)
		);
	}

	@Test
	void commentsAndLineBreaksAreCleaned() {
		String sql = "SELECT T.*\n/* comment (with paren */\nFROM T\nWHERE T.IsActive = 'Y'\nORDER BY T.Name";
		assertEquals("SELECT COUNT(*) FROM T WHERE T.IsActive = 'Y'", count(sql, "T", null));
	}

	@Test
	void withoutFromOfTheTableReturnsNull() {
		assertNull(CountUtil.getCountQuery("SELECT 1 FROM Other", "T", null));
	}

}
