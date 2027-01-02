package com.github.dappermickie.runepouch.loadout.names;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.ui.overlay.WidgetItemOverlay;

class PouchBadgeOverlay extends WidgetItemOverlay
{
	private final RunepouchLoadoutNamesPlugin plugin;
	private final RunepouchLoadoutNamesConfig config;
	private final ActiveLoadout active;
	private final SpriteManager sprites;

	@Inject
	PouchBadgeOverlay(RunepouchLoadoutNamesPlugin plugin, RunepouchLoadoutNamesConfig config,
		ActiveLoadout active, SpriteManager sprites)
	{
		this.plugin = plugin;
		this.config = config;
		this.active = active;
		this.sprites = sprites;
		// Keep RuneLite's rune counts and grid legible when both overlays are enabled.
		setPriority(PRIORITY_LOW);
		showOnInventory();
		showOnBank();
	}

	@Override
	public void renderItemOverlay(Graphics2D graphics, int itemId, WidgetItem item)
	{
		int view;
		switch (itemId)
		{
			case ItemID.BH_RUNE_POUCH:
			case ItemID.BH_RUNE_POUCH_TROUVER:
				view = 3;
				break;
			case ItemID.DIVINE_RUNE_POUCH:
			case ItemID.DIVINE_RUNE_POUCH_TROUVER:
				view = 4;
				break;
			default:
				return;
		}

		int slot = active.slot(view);
		if (slot == 0 || !config.showPouchBadge())
		{
			return;
		}

		BufferedImage first = icon(view, slot, 0);
		BufferedImage second = icon(view, slot, 1);
		Rectangle bounds = item.getCanvasBounds();
		int right = bounds.x + bounds.width;
		// Use the space above RuneLite's rune grid and first quantity label.
		int y = bounds.y - 6;
		if (first != null)
		{
			graphics.drawImage(first, right - (second == null ? 8 : 16), y, 8, 8, null);
		}
		if (second != null)
		{
			graphics.drawImage(second, right - 8, y, 8, 8, null);
		}
	}

	private BufferedImage icon(int view, int slot, int layer)
	{
		int id = plugin.getLoadoutIcon(view, slot, layer);
		return id < 0 || id == RunepouchLoadoutNamesPlugin.DEFAULT_LOADOUT_ICON ? null : sprites.getSprite(id, 0);
	}
}
