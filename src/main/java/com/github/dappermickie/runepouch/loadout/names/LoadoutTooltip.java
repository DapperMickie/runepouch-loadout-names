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

/** A loadout's name and its icons at full size, stacked. */
class LoadoutTooltip implements LayoutableRenderableEntity
{
	static final Color NAME_COLOR = new Color(0xFF981F);
	/** False puts the icons above the name. */
	private static final boolean NAME_ON_TOP = true;
	private static final int PADDING = 4;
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
		int nameHeight = metrics.getHeight();
		int iconsWidth = 0;
		int iconsHeight = 0;
		for (BufferedImage icon : icons)
		{
			iconsWidth += icon.getWidth() + (iconsWidth == 0 ? 0 : GAP);
			iconsHeight = Math.max(iconsHeight, icon.getHeight());
		}
		int gap = icons.isEmpty() ? 0 : GAP;
		bounds.setSize(Math.max(metrics.stringWidth(name), iconsWidth) + 2 * PADDING,
			nameHeight + gap + iconsHeight + 2 * PADDING);
		new BackgroundComponent(background, bounds, true).render(graphics);

		int left = bounds.x + PADDING;
		int top = bounds.y + PADDING;
		int nameTop = NAME_ON_TOP ? top : top + iconsHeight + gap;
		int iconsTop = NAME_ON_TOP ? top + nameHeight + gap : top;

		int baseline = nameTop + metrics.getAscent();
		graphics.setColor(Color.BLACK);
		graphics.drawString(name, left + 1, baseline + 1);
		graphics.setColor(NAME_COLOR);
		graphics.drawString(name, left, baseline);

		int x = left;
		for (BufferedImage icon : icons)
		{
			graphics.drawImage(icon, x, iconsTop + (iconsHeight - icon.getHeight()) / 2, null);
			x += icon.getWidth() + GAP;
		}
		return bounds.getSize();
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
