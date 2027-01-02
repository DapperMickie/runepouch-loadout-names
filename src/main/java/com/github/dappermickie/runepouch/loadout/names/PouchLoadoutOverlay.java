package com.github.dappermickie.runepouch.loadout.names;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Point;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.RuneLiteConfig;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.runepouch.RunepouchPlugin;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.WidgetItemOverlay;
import net.runelite.client.ui.overlay.tooltip.Tooltip;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;

/** Shows which loadout is in a rune pouch: its name and icons on hover, and optionally an icon in the item slot. */
class PouchLoadoutOverlay extends WidgetItemOverlay
{
	static final int PLATE_SIZE = 24;
	private static final Color PLATE_BORDER = new Color(0x0E0E0C);
	private static final Color PLATE_EDGE = new Color(0x8A7B62);
	private static final Color PLATE_FILL = new Color(0x3E3529);

	private final Client client;
	private final RunepouchLoadoutNamesPlugin plugin;
	private final RunepouchLoadoutNamesConfig config;
	private final RuneLiteConfig runeLiteConfig;
	private final ConfigManager configManager;
	private final PluginManager pluginManager;
	private final ActiveLoadout active;
	private final SpriteManager sprites;
	private final TooltipManager tooltips;

	@Inject
	PouchLoadoutOverlay(Client client, RunepouchLoadoutNamesPlugin plugin, RunepouchLoadoutNamesConfig config,
		RuneLiteConfig runeLiteConfig, ConfigManager configManager, PluginManager pluginManager,
		ActiveLoadout active, SpriteManager sprites, TooltipManager tooltips)
	{
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		this.runeLiteConfig = runeLiteConfig;
		this.configManager = configManager;
		this.pluginManager = pluginManager;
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
		if (slot == 0)
		{
			return;
		}

		Rectangle bounds = item.getCanvasBounds();
		if (config.showPouchIcon() && !runesDrawnOnPouch())
		{
			drawInSlot(graphics, bounds, view, slot);
		}
		if (config.showPouchTooltip() && !client.isMenuOpen() && hovered(graphics.getClip(), bounds))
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

	/** RuneLite's own Rune Pouch plugin fills the slot with runes and amounts, which leaves no room for a readable icon. */
	private boolean runesDrawnOnPouch()
	{
		for (var other : pluginManager.getPlugins())
		{
			if (other instanceof RunepouchPlugin)
			{
				return pluginManager.isPluginActive(other)
					&& !"MOUSE_HOVER".equals(configManager.getConfiguration("runepouch", "runePouchOverlayMode"));
			}
		}
		return false;
	}

	void drawInSlot(Graphics2D graphics, Rectangle bounds, int view, int slot)
	{
		Rectangle plate = new Rectangle(bounds.x + bounds.width - PLATE_SIZE, bounds.y + bounds.height - PLATE_SIZE,
			PLATE_SIZE, PLATE_SIZE);
		drawPlate(graphics, plate);
		List<BufferedImage> icons = icons(view, slot);
		if (icons.isEmpty())
		{
			String number = String.valueOf(slot);
			graphics.setFont(FontManager.getRunescapeBoldFont());
			var metrics = graphics.getFontMetrics();
			int x = plate.x + (plate.width - metrics.stringWidth(number)) / 2;
			int y = plate.y + (plate.height + metrics.getAscent()) / 2 - 1;
			graphics.setColor(Color.BLACK);
			graphics.drawString(number, x + 1, y + 1);
			graphics.setColor(LoadoutTooltip.NAME_COLOR);
			graphics.drawString(number, x, y);
			return;
		}
		drawIcon(graphics, icons.get(0), plate);
	}

	static void drawPlate(Graphics2D graphics, Rectangle plate)
	{
		graphics.setColor(PLATE_BORDER);
		graphics.fillRect(plate.x, plate.y, plate.width, plate.height);
		graphics.setColor(PLATE_EDGE);
		graphics.fillRect(plate.x + 1, plate.y + 1, plate.width - 2, plate.height - 2);
		graphics.setColor(PLATE_FILL);
		graphics.fillRect(plate.x + 2, plate.y + 2, plate.width - 4, plate.height - 4);
	}

	/** Centres an icon on its plate, keeping its shape and only ever scaling it down. */
	static void drawIcon(Graphics2D graphics, BufferedImage icon, Rectangle plate)
	{
		int room = plate.width - 2;
		double scale = Math.min(1, (double) room / Math.max(icon.getWidth(), icon.getHeight()));
		int width = (int) Math.round(icon.getWidth() * scale);
		int height = (int) Math.round(icon.getHeight() * scale);
		Object old = graphics.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
		graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		graphics.drawImage(icon, plate.x + (plate.width - width) / 2, plate.y + (plate.height - height) / 2, width, height, null);
		graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
			old == null ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : old);
	}

	List<BufferedImage> icons(int view, int slot)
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
