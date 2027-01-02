package com.github.dappermickie.runepouch.loadout.names;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.components.BackgroundComponent;
import net.runelite.client.ui.overlay.components.LayoutableRenderableEntity;

/** A loadout's icons at full size, next to its name and where it comes from. */
class LoadoutTooltip implements LayoutableRenderableEntity
{
	static final Color NAME_COLOR = new Color(0xFF981F);
	private static final Color SOURCE_COLOR = new Color(0xC8C8C8);
	static final String SOURCE = "Rune pouch loadout";
	private static final int PADDING = 5;
	private static final int GAP = 4;

	private final String name;
	private final List<BufferedImage> icons;
	private final Color background;
	private final Rectangle bounds = new Rectangle();

	LoadoutTooltip(String name, List<BufferedImage> icons, Color background)
	{
		this.name = name;
		this.icons = icons;
		this.background = background;
	}

	String getName()
	{
		return name;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		graphics.setFont(FontManager.getRunescapeFont());
		FontMetrics metrics = graphics.getFontMetrics();
		int line = metrics.getHeight();
		int height = 2 * line;
		int iconsWidth = 0;
		for (BufferedImage icon : icons)
		{
			iconsWidth += icon.getWidth() + GAP;
			height = Math.max(height, icon.getHeight());
		}
		int textWidth = Math.max(metrics.stringWidth(name), metrics.stringWidth(SOURCE));
		bounds.setSize(iconsWidth + textWidth + 2 * PADDING, height + 2 * PADDING);
		new BackgroundComponent(background, bounds, true).render(graphics);

		int x = bounds.x + PADDING;
		int top = bounds.y + PADDING;
		for (BufferedImage icon : icons)
		{
			graphics.drawImage(icon, x, top + (height - icon.getHeight()) / 2, null);
			x += icon.getWidth() + GAP;
		}
		int y = top + (height - 2 * line) / 2 + metrics.getAscent();
		drawText(graphics, name, x, y, NAME_COLOR);
		drawText(graphics, SOURCE, x, y + line, SOURCE_COLOR);
		return bounds.getSize();
	}

	private static void drawText(Graphics2D graphics, String text, int x, int y, Color color)
	{
		graphics.setColor(Color.BLACK);
		graphics.drawString(text, x + 1, y + 1);
		graphics.setColor(color);
		graphics.drawString(text, x, y);
	}

	@Override
	public Rectangle getBounds()
	{
		return bounds;
	}

	@Override
	public void setPreferredLocation(Point position)
	{
		bounds.setLocation(position);
	}

	@Override
	public void setPreferredSize(Dimension dimension)
	{
		// The size follows from the name and icons.
	}
}
