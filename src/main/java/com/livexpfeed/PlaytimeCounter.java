package com.livexpfeed;

/**
 * Keeps an account's time played between the game's own updates.
 *
 * The game reports time played in whole minutes (rounded down), and only when the
 * Character Summary panel is drawn. In between, we count game ticks (100 ticks = 1 minute).
 * A game value is only accepted when it's ahead of our count or more than a minute
 * behind it, so a resync never throws away the partial minute we've counted.
 */
final class PlaytimeCounter
{
	static final int TICKS_PER_MINUTE = 100;

	private int minutes = -1; // -1 = unknown
	private int ticks;

	boolean isKnown()
	{
		return minutes >= 0;
	}

	int getMinutes()
	{
		return minutes;
	}

	int getTicks()
	{
		return ticks;
	}

	/** Total seconds played (one tick is 0.6 s), or -1 if unknown. */
	long getSeconds()
	{
		return isKnown() ? minutes * 60L + ticks * 3 / 5 : -1;
	}

	void reset()
	{
		minutes = -1;
		ticks = 0;
	}

	/** Restores a saved value; ignores invalid input. */
	void restore(int savedMinutes, int savedTicks)
	{
		if (savedMinutes < 0)
		{
			return;
		}
		minutes = savedMinutes;
		ticks = Math.max(0, Math.min(savedTicks, TICKS_PER_MINUTE - 1));
	}

	/** Counts one game tick. Returns true when a minute rolls over. */
	boolean tick()
	{
		if (!isKnown())
		{
			return false;
		}
		if (++ticks >= TICKS_PER_MINUTE)
		{
			ticks = 0;
			minutes++;
			return true;
		}
		return false;
	}

	/**
	 * Applies the game's value. Accepted if we don't have one yet, if the game is ahead,
	 * or if we've drifted more than a minute ahead of it. Returns true if accepted.
	 */
	boolean sync(int gameMinutes)
	{
		if (gameMinutes <= 0)
		{
			return false;
		}
		if (!isKnown() || gameMinutes > minutes || minutes - gameMinutes > 1)
		{
			minutes = gameMinutes;
			ticks = 0;
			return true;
		}
		return false;
	}
}
