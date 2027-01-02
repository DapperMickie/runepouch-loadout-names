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

/** A loadout's name with its icons at full size underneath, both centred. */
class LoadoutTooltip implements LayoutableRenderableEntity
{
	static final Color NAME_COLOR = new Color(0xFF981F);
	/** Dark and solid enough to read the name over bank buttons and chat. */
	private static final float SHADE = 0.6f;
	private static final int MIN_ALPHA = 235;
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
	public Dimension render(Graphics2D shared)
	{
		// RuneLite draws its other tooltips with the same graphics, so draw on a copy to keep their font and colours.
		Graphics2D graphics = (Graphics2D) shared.create();
		try
		{
			return draw(graphics);
		}
		finally
		{
			graphics.dispose();
		}
	}

	private Dimension draw(Graphics2D graphics)
	{
		graphics.setFont(FontManager.getRunescapeFont());
		FontMetrics metrics = graphics.getFontMetrics();
		int nameWidth = metrics.stringWidth(name);
		int nameHeight = metrics.getHeight();
		int iconsWidth = 0;
		int iconsHeight = 0;
		for (BufferedImage icon : icons)
		{
			iconsWidth += icon.getWidth() + (iconsWidth == 0 ? 0 : GAP);
			iconsHeight = Math.max(iconsHeight, icon.getHeight());
		}
		int gap = icons.isEmpty() ? 0 : GAP;
		bounds.setSize(Math.max(nameWidth, iconsWidth) + 2 * PADDING,
			nameHeight + gap + iconsHeight + 2 * PADDING);
		graphics.setColor(new Color((int) (background.getRed() * SHADE), (int) (background.getGreen() * SHADE),
			(int) (background.getBlue() * SHADE), Math.max(background.getAlpha(), MIN_ALPHA)));
		graphics.fill(bounds);
		new BackgroundComponent(background, bounds, false).render(graphics);

		int top = bounds.y + PADDING;
		int nameX = bounds.x + (bounds.width - nameWidth) / 2;
		int baseline = top + metrics.getAscent();
		graphics.setColor(Color.BLACK);
		graphics.drawString(name, nameX + 1, baseline + 1);
		graphics.setColor(NAME_COLOR);
		graphics.drawString(name, nameX, baseline);

		int x = bounds.x + (bounds.width - iconsWidth) / 2;
		int iconsTop = top + nameHeight + gap;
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
