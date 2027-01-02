package com.github.dappermickie.runepouch.loadout.names;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.client.config.ConfigManager;

import static com.github.dappermickie.runepouch.loadout.names.RunepouchLoadoutNamesConfig.RUNEPOUCH_LOADOUT_CONFIG_GROUP;
import static net.runelite.api.gameval.VarbitID.*;

@Singleton
class ActiveLoadout
{
	static final String KEY = "activeLoadout";
	// The server can answer a Load after one or more game ticks have passed.
	static final int PENDING_TICKS = 5;
	private static final int[] TYPES = {RUNE_POUCH_TYPE_1, RUNE_POUCH_TYPE_2, RUNE_POUCH_TYPE_3, RUNE_POUCH_TYPE_4};
	private static final int[] QUANTITIES = {RUNE_POUCH_QUANTITY_1, RUNE_POUCH_QUANTITY_2, RUNE_POUCH_QUANTITY_3, RUNE_POUCH_QUANTITY_4};
	// A, E and I store the high bits for their first two runes separately.
	private static final int[][] PRESETS = {
		{RUNE_POUCH_LOADOUT_A_RUNE1_BITSA, RUNE_POUCH_LOADOUT_A_RUNE2_BITSA, RUNE_POUCH_LOADOUT_A_RUNE3, RUNE_POUCH_LOADOUT_A_RUNE4, RUNE_POUCH_LOADOUT_A_RUNE1_BITSB, RUNE_POUCH_LOADOUT_A_RUNE2_BITSB},
		{RUNE_POUCH_LOADOUT_B_RUNE1, RUNE_POUCH_LOADOUT_B_RUNE2, RUNE_POUCH_LOADOUT_B_RUNE3, RUNE_POUCH_LOADOUT_B_RUNE4},
		{RUNE_POUCH_LOADOUT_C_RUNE1, RUNE_POUCH_LOADOUT_C_RUNE2, RUNE_POUCH_LOADOUT_C_RUNE3, RUNE_POUCH_LOADOUT_C_RUNE4},
		{RUNE_POUCH_LOADOUT_D_RUNE1, RUNE_POUCH_LOADOUT_D_RUNE2, RUNE_POUCH_LOADOUT_D_RUNE3, RUNE_POUCH_LOADOUT_D_RUNE4},
		{RUNE_POUCH_LOADOUT_E_RUNE1_BITSA, RUNE_POUCH_LOADOUT_E_RUNE2_BITSA, RUNE_POUCH_LOADOUT_E_RUNE3, RUNE_POUCH_LOADOUT_E_RUNE4, RUNE_POUCH_LOADOUT_E_RUNE1_BITSB, RUNE_POUCH_LOADOUT_E_RUNE2_BITSB},
		{RUNE_POUCH_LOADOUT_F_RUNE1, RUNE_POUCH_LOADOUT_F_RUNE2, RUNE_POUCH_LOADOUT_F_RUNE3, RUNE_POUCH_LOADOUT_F_RUNE4},
		{RUNE_POUCH_LOADOUT_G_RUNE1, RUNE_POUCH_LOADOUT_G_RUNE2, RUNE_POUCH_LOADOUT_G_RUNE3, RUNE_POUCH_LOADOUT_G_RUNE4},
		{RUNE_POUCH_LOADOUT_H_RUNE1, RUNE_POUCH_LOADOUT_H_RUNE2, RUNE_POUCH_LOADOUT_H_RUNE3, RUNE_POUCH_LOADOUT_H_RUNE4},
		{RUNE_POUCH_LOADOUT_I_RUNE1_BITSA, RUNE_POUCH_LOADOUT_I_RUNE2_BITSA, RUNE_POUCH_LOADOUT_I_RUNE3, RUNE_POUCH_LOADOUT_I_RUNE4, RUNE_POUCH_LOADOUT_I_RUNE1_BITSB, RUNE_POUCH_LOADOUT_I_RUNE2_BITSB},
		{RUNE_POUCH_LOADOUT_J_RUNE1, RUNE_POUCH_LOADOUT_J_RUNE2, RUNE_POUCH_LOADOUT_J_RUNE3, RUNE_POUCH_LOADOUT_J_RUNE4}
	};

	private final Client client;
	private final ConfigManager config;
	private final int[] active = new int[5];
	// Recent Load clicks, newest first.
	private final Deque<PendingLoad> pending = new ArrayDeque<>();

	@Inject
	ActiveLoadout(Client client, ConfigManager config)
	{
		this.client = client;
		this.config = config;
	}

	void reset()
	{
		pending.clear();
		Arrays.fill(active, 0);
	}

	void load(int view, int slot)
	{
		pending.addFirst(new PendingLoad(view, slot));
	}

	int slot(int view)
	{
		return active[view];
	}

	void tick()
	{
		for (int view = 3; view <= 4; view++)
		{
			Integer saved = config.getRSProfileConfiguration(RUNEPOUCH_LOADOUT_CONFIG_GROUP, KEY + view, Integer.class);
			int slot = saved == null ? 0 : saved;
			int loaded = pendingMatch(view);
			if (loaded != 0)
			{
				slot = loaded;
				if (saved == null || slot != saved)
				{
					config.setRSProfileConfiguration(RUNEPOUCH_LOADOUT_CONFIG_GROUP, KEY + view, slot);
				}
			}
			else if (slot != 0 && !matches(view, slot))
			{
				config.unsetRSProfileConfiguration(RUNEPOUCH_LOADOUT_CONFIG_GROUP, KEY + view);
				slot = 0;
			}
			active[view] = slot;
		}
		// Keep matched clicks too: the runes may have matched before the server answered.
		pending.removeIf(load -> --load.ticksLeft == 0);
	}

	private int pendingMatch(int view)
	{
		for (PendingLoad load : pending)
		{
			if (load.view == view && matches(view, load.slot))
			{
				return load.slot;
			}
		}
		return 0;
	}

	private boolean matches(int view, int slot)
	{
		if (slot < 1 || slot > PRESETS.length ||
			client.getVarbitValue(RUNE_POUCH_QUANTITY_5) > 0 || client.getVarbitValue(RUNE_POUCH_QUANTITY_6) > 0)
		{
			return false;
		}

		int[] preset = PRESETS[slot - 1];
		int[] expected = new int[4];
		int[] actual = new int[4];
		for (int i = 0; i < 4; i++)
		{
			if (client.getVarbitValue(QUANTITIES[i]) > 0)
			{
				actual[i] = client.getVarbitValue(TYPES[i]);
			}
			if (i < view)
			{
				expected[i] = client.getVarbitValue(preset[i]);
				if (i < 2 && preset.length > 4)
				{
					expected[i] |= client.getVarbitValue(preset[i + 4]) << 4;
				}
			}
		}

		// Slots can shift as stacks run out. Never associate an empty pouch.
		Arrays.sort(actual);
		Arrays.sort(expected);
		return actual[3] != 0 && Arrays.equals(actual, expected);
	}

	private static class PendingLoad
	{
		private final int view;
		private final int slot;
		private int ticksLeft = PENDING_TICKS;

		private PendingLoad(int view, int slot)
		{
			this.view = view;
			this.slot = slot;
		}
	}
}
