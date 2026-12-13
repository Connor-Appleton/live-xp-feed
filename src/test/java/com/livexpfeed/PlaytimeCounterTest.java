package com.livexpfeed;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class PlaytimeCounterTest
{
	private static void ticks(PlaytimeCounter c, int n)
	{
		for (int i = 0; i < n; i++)
		{
			c.tick();
		}
	}

	@Test
	public void unknownUntilSyncedOrRestored()
	{
		PlaytimeCounter c = new PlaytimeCounter();
		assertFalse(c.isKnown());
		assertEquals(-1, c.getSeconds());
		assertFalse(c.tick()); // ticks don't count before a value is known
		assertFalse(c.sync(0)); // the game's "not loaded" value is ignored
		assertFalse(c.isKnown());
	}

	@Test
	public void hundredTicksMakeAMinuteAndLeftoverCarries()
	{
		PlaytimeCounter c = new PlaytimeCounter();
		c.sync(1000);
		ticks(c, 99);
		assertEquals(1000, c.getMinutes());
		assertEquals(99, c.getTicks());
		assertTrue(c.tick());
		assertEquals(1001, c.getMinutes());
		assertEquals(0, c.getTicks());
		ticks(c, 150);
		assertEquals(1002, c.getMinutes());
		assertEquals(50, c.getTicks());
	}

	@Test
	public void secondsIncludeThePartialMinute()
	{
		PlaytimeCounter c = new PlaytimeCounter();
		c.sync(10);
		ticks(c, 50); // 50 ticks = 30 s
		assertEquals(10 * 60 + 30, c.getSeconds());
	}

	@Test
	public void syncSameMinuteKeepsPartialProgress()
	{
		PlaytimeCounter c = new PlaytimeCounter();
		c.sync(500);
		ticks(c, 80);
		assertFalse(c.sync(500));
		assertEquals(80, c.getTicks());
	}

	@Test
	public void syncSlightlyBehindNeverGoesBackwards()
	{
		PlaytimeCounter c = new PlaytimeCounter();
		c.sync(500);
		ticks(c, 130); // we're at 501m 30t; the game may still say 500
		assertFalse(c.sync(500));
		assertEquals(501, c.getMinutes());
		assertEquals(30, c.getTicks());
	}

	@Test
	public void syncAheadIsAccepted()
	{
		PlaytimeCounter c = new PlaytimeCounter();
		c.sync(500);
		ticks(c, 40);
		assertTrue(c.sync(502));
		assertEquals(502, c.getMinutes());
		assertEquals(0, c.getTicks());
	}

	@Test
	public void bigDriftBehindTrustsTheGame()
	{
		PlaytimeCounter c = new PlaytimeCounter();
		c.restore(900, 10);
		assertTrue(c.sync(850));
		assertEquals(850, c.getMinutes());
		assertEquals(0, c.getTicks());
	}

	@Test
	public void restoreClampsTicksAndIgnoresInvalid()
	{
		PlaytimeCounter c = new PlaytimeCounter();
		c.restore(-1, 5);
		assertFalse(c.isKnown());
		c.restore(42, 250);
		assertEquals(42, c.getMinutes());
		assertEquals(99, c.getTicks());
	}
}
