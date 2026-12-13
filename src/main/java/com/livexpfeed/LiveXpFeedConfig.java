package com.livexpfeed;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(LiveXpFeedConfig.GROUP)
public interface LiveXpFeedConfig extends Config
{
	String GROUP = "live-xp-feed";

	@ConfigItem(
		keyName = "enabled",
		name = "Send XP updates",
		description = "Send your skill XP to the address below while you play",
		warning = "This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers",
		position = 0
	)
	default boolean enabled()
	{
		return false;
	}

	@ConfigItem(
		keyName = "endpointUrl",
		name = "Endpoint URL",
		description = "Where to POST updates, e.g. http://192.168.1.20:8080/api/osrs/live",
		position = 1
	)
	default String endpointUrl()
	{
		return "";
	}

	@ConfigItem(
		keyName = "token",
		name = "Token",
		description = "Optional shared secret, sent as 'Authorization: Bearer <token>'",
		secret = true,
		position = 2
	)
	default String token()
	{
		return "";
	}

	@ConfigItem(
		keyName = "sendWealth",
		name = "Include net worth",
		description = "Also send the GE value of your bank, inventory and equipment."
			+ " Bank value updates when you open your bank and is remembered between sessions.",
		position = 3
	)
	default boolean sendWealth()
	{
		return false;
	}

	@ConfigItem(
		keyName = "sendTimePlayed",
		name = "Include time played",
		description = "Also send your account's total time played (the same figure as the Character Summary tab)."
			+ " Open the Character Summary once per account to start; after that it's tracked across logouts and restarts.",
		position = 4
	)
	default boolean sendTimePlayed()
	{
		return false;
	}

	@Range(min = 1, max = 60)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "minInterval",
		name = "Minimum interval",
		description = "At most one update per this many seconds; XP drops in between are batched",
		position = 5
	)
	default int minInterval()
	{
		return 2;
	}
}
