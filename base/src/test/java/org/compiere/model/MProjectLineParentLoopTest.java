package org.compiere.model;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MProjectLineParentLoopTest
{
	private static final int A = 100;
	private static final int B = 200;
	private static final int C = 300;

	/**	Saved parent by line	*/
	private final Map<Integer, Integer> savedParents = new HashMap<>();

	private int findLoop(int lineId, int parentId)
	{
		return MProjectLine.findParentLoop(lineId, parentId, id -> savedParents.getOrDefault(id, 0));
	}

	@Test
	void lineAsItsOwnParent()
	{
		assertEquals(A, findLoop(A, A));
	}

	@Test
	void parentIsChildOfTheLine()
	{
		savedParents.put(B, A);
		assertEquals(A, findLoop(A, B));
	}

	@Test
	void parentIsGrandchildOfTheLine()
	{
		savedParents.put(B, A);
		savedParents.put(C, B);
		assertEquals(A, findLoop(A, C));
	}

	@Test
	void parentIsAlreadyItsOwnParent()
	{
		savedParents.put(A, A);
		assertEquals(A, findLoop(B, A));
		assertEquals(A, findLoop(0, A));
	}

	@Test
	void loopBetweenAncestors()
	{
		savedParents.put(A, B);
		savedParents.put(B, A);
		assertEquals(A, findLoop(C, A));
	}

	@Test
	void damagedLineIsFixedByClearingTheParent()
	{
		savedParents.put(A, A);
		assertEquals(0, findLoop(A, 0));
	}

	@Test
	void validHierarchies()
	{
		assertEquals(0, findLoop(A, 0));
		assertEquals(0, findLoop(B, A));
		assertEquals(0, findLoop(0, A));
		savedParents.put(B, A);
		assertEquals(0, findLoop(C, B));
		//	Parent without saved row
		assertEquals(0, MProjectLine.findParentLoop(B, A, id -> -1));
	}
}
