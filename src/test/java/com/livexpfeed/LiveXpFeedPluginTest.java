package com.livexpfeed;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class LiveXpFeedPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(LiveXpFeedPlugin.class);
		RuneLite.main(args);
	}
}
