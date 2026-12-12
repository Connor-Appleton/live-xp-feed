package com.livexpfeed;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.inject.Provides;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.Skill;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.VarClientIntChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Streams your skill XP to an HTTP endpoint you choose, a few seconds after each XP drop.
 * Every update is a full snapshot of all skills, so a dropped request is harmless.
 */
@Slf4j
@PluginDescriptor(
	name = "Live XP Feed",
	description = "Sends your live skill XP to an HTTP endpoint you choose (e.g. a desk display)",
	tags = {"xp", "experience", "webhook", "display", "pixoo", "stream"}
)
public class LiveXpFeedPlugin extends Plugin
{
	private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
	/** Re-send an unchanged snapshot this often so the receiver knows we're still online. */
	private static final long HEARTBEAT_MS = 60_000;

	@Inject
	private Client client;

	@Inject
	private LiveXpFeedConfig config;

	@Inject
	private OkHttpClient okHttpClient;

	@Inject
	private Gson gson;

	@Inject
	private ItemManager itemManager;

	@Inject
	private ConfigManager configManager;

	/** Per-account (RS profile) keys holding the last bank value seen, since the bank is only sent when opened. */
	private static final String BANK_VALUE_KEY = "bankValue";
	private static final String BANK_CHECKED_KEY = "bankCheckedAt";

	private final AtomicBoolean inFlight = new AtomicBoolean();
	private boolean dirty;
	private boolean online;
	private long lastSentMs;
	private HttpUrl endpoint;
	/** Time played in minutes as last sent by the game (login/hop), and game ticks counted since. */
	private int playtimeBaseMinutes;
	private int ticksSincePlaytime;
	private static final int TICKS_PER_MINUTE = 100;

	@Override
	protected void startUp()
	{
		endpoint = parseEndpoint();
		dirty = true;
		online = client.getGameState() == GameState.LOGGED_IN;
	}

	@Override
	protected void shutDown()
	{
		if (online)
		{
			sendOffline();
		}
		online = false;
		dirty = false;
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged e)
	{
		if (LiveXpFeedConfig.GROUP.equals(e.getGroup()))
		{
			endpoint = parseEndpoint();
			dirty = true;
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged e)
	{
		dirty = true;
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged e)
	{
		if (!config.sendWealth())
		{
			return;
		}
		int id = e.getContainerId();
		if (id == InventoryID.BANK)
		{
			saveBankValue(valueOf(e.getItemContainer()));
			dirty = true;
		}
		else if (id == InventoryID.INV || id == InventoryID.WORN)
		{
			dirty = true;
		}
	}

	@Subscribe
	public void onVarClientIntChanged(VarClientIntChanged e)
	{
		if (e.getIndex() == VarClientID.ACCOUNT_SUMMARY_PLAYTIME)
		{
			playtimeBaseMinutes = client.getVarcIntValue(VarClientID.ACCOUNT_SUMMARY_PLAYTIME);
			ticksSincePlaytime = 0;
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged e)
	{
		GameState state = e.getGameState();
		if (state == GameState.LOGGED_IN)
		{
			online = true;
			dirty = true;
		}
		else if (state == GameState.LOGIN_SCREEN && online)
		{
			// HOPPING and LOADING are transient; only a real logout counts
			online = false;
			playtimeBaseMinutes = 0; // the next login may be a different account
			sendOffline();
		}
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		ticksSincePlaytime++;
		if (!online || endpoint == null || !config.enabled())
		{
			return;
		}
		long now = System.currentTimeMillis();
		boolean heartbeat = now - lastSentMs >= HEARTBEAT_MS;
		if ((!dirty && !heartbeat) || now - lastSentMs < config.minInterval() * 1000L || inFlight.get())
		{
			return;
		}
		JsonObject body = snapshot();
		if (body == null)
		{
			return; // stats or player name not loaded yet; try next tick
		}
		dirty = false;
		lastSentMs = now;
		post(body);
	}

	private JsonObject snapshot()
	{
		Player me = client.getLocalPlayer();
		if (me == null || me.getName() == null)
		{
			return null;
		}
		JsonObject skills = new JsonObject();
		long total = 0;
		for (Skill skill : Skill.values())
		{
			if ("Overall".equals(skill.getName()))
			{
				continue;
			}
			int xp = client.getSkillExperience(skill);
			skills.addProperty(skill.getName(), xp);
			total += xp;
		}
		if (total <= 0)
		{
			return null;
		}
		JsonObject body = new JsonObject();
		body.addProperty("rsn", me.getName());
		body.addProperty("online", true);
		body.addProperty("world", client.getWorld());
		body.add("skills", skills);
		if (config.sendWealth())
		{
			body.add("wealth", wealth());
		}
		if (config.sendTimePlayed())
		{
			if (playtimeBaseMinutes <= 0)
			{
				// plugin started mid-session: pick up the value the game already sent
				playtimeBaseMinutes = client.getVarcIntValue(VarClientID.ACCOUNT_SUMMARY_PLAYTIME);
				ticksSincePlaytime = 0;
			}
			body.addProperty("timePlayedMinutes",
				playtimeBaseMinutes > 0 ? playtimeBaseMinutes + ticksSincePlaytime / TICKS_PER_MINUTE : null);
		}
		return body;
	}

	/** GE value of bank (as of the last bank visit), inventory and equipment. Client thread only. */
	private JsonObject wealth()
	{
		long inventory = valueOf(client.getItemContainer(InventoryID.INV));
		long equipment = valueOf(client.getItemContainer(InventoryID.WORN));
		Long bank = parseLong(configManager.getRSProfileConfiguration(LiveXpFeedConfig.GROUP, BANK_VALUE_KEY));
		Long checkedAt = parseLong(configManager.getRSProfileConfiguration(LiveXpFeedConfig.GROUP, BANK_CHECKED_KEY));

		JsonObject w = new JsonObject();
		w.addProperty("bank", bank);
		w.addProperty("inventory", inventory);
		w.addProperty("equipment", equipment);
		w.addProperty("total", inventory + equipment + (bank == null ? 0 : bank));
		w.addProperty("bankCheckedAt", checkedAt);
		return w;
	}

	private long valueOf(ItemContainer container)
	{
		if (container == null)
		{
			return 0;
		}
		long total = 0;
		for (Item item : container.getItems())
		{
			if (item.getId() > 0 && item.getQuantity() > 0)
			{
				total += itemManager.getItemPrice(item.getId()) * (long) item.getQuantity();
			}
		}
		return total;
	}

	private void saveBankValue(long value)
	{
		configManager.setRSProfileConfiguration(LiveXpFeedConfig.GROUP, BANK_VALUE_KEY, value);
		configManager.setRSProfileConfiguration(LiveXpFeedConfig.GROUP, BANK_CHECKED_KEY, System.currentTimeMillis());
	}

	private static Long parseLong(String s)
	{
		if (s == null)
		{
			return null;
		}
		try
		{
			return Long.parseLong(s);
		}
		catch (NumberFormatException ex)
		{
			return null;
		}
	}

	private void sendOffline()
	{
		if (endpoint == null || !config.enabled())
		{
			return;
		}
		JsonObject body = new JsonObject();
		body.addProperty("online", false);
		post(body);
	}

	private void post(JsonObject body)
	{
		Request.Builder req = new Request.Builder()
			.url(endpoint)
			.post(RequestBody.create(JSON, gson.toJson(body)));
		String token = config.token();
		if (token != null && !token.trim().isEmpty())
		{
			req.header("Authorization", "Bearer " + token.trim());
		}
		inFlight.set(true);
		okHttpClient.newCall(req.build()).enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException ex)
			{
				inFlight.set(false);
				dirty = true; // try again on a later tick
				log.debug("Live XP Feed: send failed: {}", ex.getMessage());
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				inFlight.set(false);
				if (!response.isSuccessful())
				{
					log.debug("Live XP Feed: endpoint returned HTTP {}", response.code());
				}
				response.close();
			}
		});
	}

	private HttpUrl parseEndpoint()
	{
		String url = config.endpointUrl();
		if (url == null || url.trim().isEmpty())
		{
			return null;
		}
		HttpUrl parsed = HttpUrl.parse(url.trim());
		if (parsed == null)
		{
			log.debug("Live XP Feed: invalid endpoint URL");
		}
		return parsed;
	}

	@Provides
	LiveXpFeedConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(LiveXpFeedConfig.class);
	}
}
