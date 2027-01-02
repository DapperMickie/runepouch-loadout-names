package com.github.dappermickie.runepouch.loadout.names;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Point;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.config.RuneLiteConfig;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.ui.overlay.WidgetItemOverlay;
import net.runelite.client.ui.overlay.tooltip.Tooltip;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;

/** Shows which loadout is in a rune pouch: its name and icons on hover. */
class PouchLoadoutOverlay extends WidgetItemOverlay
{
	private final Client client;
	private final RunepouchLoadoutNamesPlugin plugin;
	private final RunepouchLoadoutNamesConfig config;
	private final RuneLiteConfig runeLiteConfig;
	private final ActiveLoadout active;
	private final SpriteManager sprites;
	private final TooltipManager tooltips;

	@Inject
	PouchLoadoutOverlay(Client client, RunepouchLoadoutNamesPlugin plugin, RunepouchLoadoutNamesConfig config,
		RuneLiteConfig runeLiteConfig, ActiveLoadout active, SpriteManager sprites,
		TooltipManager tooltips)
	{
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		this.runeLiteConfig = runeLiteConfig;
		this.active = active;
		this.sprites = sprites;
		this.tooltips = tooltips;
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
		if (slot != 0 && config.showPouchTooltip() && !client.isMenuOpen() && hovered(graphics.getClip(), item.getCanvasBounds()))
		{
			// Above the list of runes that RuneLite can add for the same pouch.
			tooltips.addFront(new Tooltip(new LoadoutTooltip(plugin.getLoadoutName(view, slot), icons(view, slot),
				runeLiteConfig.overlayBackgroundColor())));
		}
	}

	private boolean hovered(Shape clip, Rectangle bounds)
	{
		Point mouse = client.getMouseCanvasPosition();
		return bounds.contains(mouse.getX(), mouse.getY()) && (clip == null || clip.contains(mouse.getX(), mouse.getY()));
	}

	private List<BufferedImage> icons(int view, int slot)
	{
		List<BufferedImage> icons = new ArrayList<>(2);
		for (int layer = 0; layer < 2; layer++)
		{
			int id = plugin.getLoadoutIcon(view, slot, layer);
			BufferedImage icon = id < 0 || id == RunepouchLoadoutNamesPlugin.DEFAULT_LOADOUT_ICON ? null : sprites.getSprite(id, 0);
			if (icon != null)
			{
				icons.add(icon);
			}
		}
		return icons;
	}
}
