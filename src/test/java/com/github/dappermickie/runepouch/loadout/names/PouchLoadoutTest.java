package com.github.dappermickie.runepouch.loadout.names;

import com.google.inject.Guice;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Stroke;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Point;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.RuneLiteConfig;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.components.ComponentConstants;
import net.runelite.client.ui.overlay.tooltip.Tooltip;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;
import org.junit.Before;
import org.junit.Test;

import static com.github.dappermickie.runepouch.loadout.names.RunepouchLoadoutNamesConfig.RUNEPOUCH_LOADOUT_CONFIG_GROUP;
import static net.runelite.api.gameval.VarbitID.*;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.*;

public class PouchLoadoutTest
{
	private final Client client = mock(Client.class);
	private final ConfigManager config = mock(ConfigManager.class);
	private final SpriteManager sprites = mock(SpriteManager.class);
	private final OverlayManager overlays = mock(OverlayManager.class);
	private final RunepouchLoadoutNamesConfig settings = mock(RunepouchLoadoutNamesConfig.class, CALLS_REAL_METHODS);
	private final RunepouchLoadoutNamesPlugin plugin = new RunepouchLoadoutNamesPlugin();
	private final Map<String, Integer> saved = new HashMap<>();
	private final TooltipManager tooltips = new TooltipManager();
	private static final Rectangle SLOT = new Rectangle(6, 7, 36, 32);
	private Point mouse = new Point(0, 0);
	private ActiveLoadout active;
	private PouchLoadoutOverlay overlay;

	@Before
	public void setup() throws Exception
	{
		var injector = Guice.createInjector(b -> {
			b.bind(Client.class).toInstance(client);
			b.bind(ConfigManager.class).toInstance(config);
			b.bind(SpriteManager.class).toInstance(sprites);
			b.bind(OverlayManager.class).toInstance(overlays);
			b.bind(ClientThread.class).toInstance(mock(ClientThread.class));
			b.bind(ChatboxPanelManager.class).toInstance(mock(ChatboxPanelManager.class));
			b.bind(RunepouchLoadoutNamesConfig.class).toInstance(settings);
			b.bind(TooltipManager.class).toInstance(tooltips);
			b.bind(RuneLiteConfig.class).toInstance(mock(RuneLiteConfig.class, CALLS_REAL_METHODS));
			b.bind(RunepouchLoadoutNamesPlugin.class).toInstance(plugin);
		});
		active = injector.getInstance(ActiveLoadout.class);
		when(config.getRSProfileConfiguration(eq(RUNEPOUCH_LOADOUT_CONFIG_GROUP), anyString(), eq(Integer.class)))
			.thenAnswer(i -> saved.get(i.getArgument(1)));
		doAnswer(i -> saved.put(i.getArgument(1), i.getArgument(2)))
			.when(config).setRSProfileConfiguration(eq(RUNEPOUCH_LOADOUT_CONFIG_GROUP), anyString(), anyInt());
		doAnswer(i -> saved.remove(i.getArgument(1)))
			.when(config).unsetRSProfileConfiguration(eq(RUNEPOUCH_LOADOUT_CONFIG_GROUP), anyString());
		when(client.getMouseCanvasPosition()).thenAnswer(i -> mouse);
		plugin.startUp();
		var captor = org.mockito.ArgumentCaptor.forClass(PouchLoadoutOverlay.class);
		verify(overlays).add(captor.capture());
		overlay = captor.getValue();
		when(client.getVarbitValue(RUNE_POUCH_TYPE_1)).thenReturn(17);
		when(client.getVarbitValue(RUNE_POUCH_QUANTITY_1)).thenReturn(20);
		when(client.getVarbitValue(RUNE_POUCH_LOADOUT_B_RUNE1)).thenReturn(17);
	}

	private void click(int view, int widget)
	{
		when(client.getVarbitValue(BANK_VIEWCONTAINER)).thenReturn(view);
		MenuEntry entry = mock(MenuEntry.class);
		when(entry.getType()).thenReturn(MenuAction.CC_OP);
		when(entry.getIdentifier()).thenReturn(1);
		when(entry.getParam1()).thenReturn(widget);
		plugin.onMenuOptionClicked(new MenuOptionClicked(entry));
	}

	@Test
	public void duplicateRequiresExplicitLoadAndManualChangesInvalidateIt()
	{
		when(client.getVarbitValue(RUNE_POUCH_LOADOUT_A_RUNE1_BITSA)).thenReturn(1);
		when(client.getVarbitValue(RUNE_POUCH_LOADOUT_A_RUNE1_BITSB)).thenReturn(1);
		plugin.onGameTick(null);
		assertEquals(0, active.slot(3));
		click(3, InterfaceID.Bankside.RUNEPOUCH_LOAD_B);
		assertEquals(0, active.slot(3));
		plugin.onGameTick(null);
		assertEquals(2, active.slot(3));
		click(3, InterfaceID.Bankside.RUNEPOUCH_LOAD_A);
		plugin.onGameTick(null);
		assertEquals(1, active.slot(3));
		active.reset();
		when(client.getVarbitValue(RUNE_POUCH_QUANTITY_1)).thenReturn(1, 0, 20);
		plugin.onGameTick(null);
		assertEquals(1, active.slot(3));
		plugin.onGameTick(null);
		assertEquals(0, active.slot(3));
		plugin.onGameTick(null);
		assertEquals(0, active.slot(3));
	}

	@Test
	public void failedLoadExpiresAndProfileChangeDropsPendingClick()
	{
		when(client.getVarbitValue(RUNE_POUCH_LOADOUT_J_RUNE4)).thenReturn(17);
		when(client.getVarbitValue(RUNE_POUCH_LOADOUT_J_RUNE1)).thenReturn(2);
		click(4, InterfaceID.Bankside.RUNEPOUCH_LOAD_J);
		plugin.onGameTick(null);
		assertEquals(0, active.slot(4));
		ticks(ActiveLoadout.PENDING_TICKS);
		when(client.getVarbitValue(RUNE_POUCH_TYPE_4)).thenReturn(2);
		when(client.getVarbitValue(RUNE_POUCH_QUANTITY_4)).thenReturn(10);
		plugin.onGameTick(null);
		assertEquals(0, active.slot(4));
		click(4, InterfaceID.Bankside.RUNEPOUCH_LOAD_J);
		plugin.onRuneScapeProfileChanged(null);
		plugin.onGameTick(null);
		assertEquals(0, active.slot(4));
		click(4, InterfaceID.Bankside.RUNEPOUCH_LOAD_J);
		plugin.onGameTick(null);
		assertEquals(10, active.slot(4));
		when(client.getVarbitValue(RUNE_POUCH_LOADOUT_J_RUNE4)).thenReturn(3);
		plugin.onGameTick(null);
		assertEquals(0, active.slot(4));
	}

	@Test
	public void failedReplacementKeepsOnlyAStillValidPreviousLoad()
	{
		click(3, InterfaceID.Bankside.RUNEPOUCH_LOAD_B);
		plugin.onGameTick(null);
		click(3, InterfaceID.Bankside.RUNEPOUCH_LOAD_J);
		plugin.onGameTick(null);
		assertEquals(2, active.slot(3));
		when(client.getVarbitValue(RUNE_POUCH_TYPE_1)).thenReturn(5);
		plugin.onGameTick(null);
		assertEquals(0, active.slot(3));
	}

	private void ticks(int count)
	{
		for (int i = 0; i < count; i++)
		{
			plugin.onGameTick(null);
		}
	}

	private void runes(int type)
	{
		when(client.getVarbitValue(RUNE_POUCH_TYPE_1)).thenReturn(type);
	}

	/** B holds 17 (also the starting contents), C holds 5 and D is a duplicate of B. */
	private void loadedB()
	{
		when(client.getVarbitValue(RUNE_POUCH_LOADOUT_C_RUNE1)).thenReturn(5);
		when(client.getVarbitValue(RUNE_POUCH_LOADOUT_D_RUNE1)).thenReturn(17);
		click(3, InterfaceID.Bankside.RUNEPOUCH_LOAD_B);
		ticks(ActiveLoadout.PENDING_TICKS + 1);
		assertEquals(2, active.slot(3));
	}

	@Test
	public void lateAnswerStillShowsTheLoadedPreset()
	{
		loadedB();
		for (int late = 0; late < ActiveLoadout.PENDING_TICKS; late++)
		{
			click(3, InterfaceID.Bankside.RUNEPOUCH_LOAD_C);
			ticks(late);
			assertEquals(2, active.slot(3));
			runes(5);
			ticks(1);
			assertEquals(3, active.slot(3));
			ticks(ActiveLoadout.PENDING_TICKS + 1);
			assertEquals(3, active.slot(3));
			runes(17);
			click(3, InterfaceID.Bankside.RUNEPOUCH_LOAD_B);
			ticks(ActiveLoadout.PENDING_TICKS + 1);
			assertEquals(2, active.slot(3));
		}
	}

	@Test
	public void staleClickNeverChangesTheIcon()
	{
		loadedB();
		click(3, InterfaceID.Bankside.RUNEPOUCH_LOAD_C);
		ticks(ActiveLoadout.PENDING_TICKS);
		assertEquals(2, active.slot(3));
		// The same runes put in by hand are not a load.
		runes(5);
		ticks(1);
		assertEquals(0, active.slot(3));
	}

	@Test
	public void secondLoadWhileOneIsPendingFollowsEachAnswer()
	{
		loadedB();
		// The newest click already matches the old runes, before either load is answered.
		click(3, InterfaceID.Bankside.RUNEPOUCH_LOAD_C);
		click(3, InterfaceID.Bankside.RUNEPOUCH_LOAD_B);
		ticks(1);
		assertEquals(2, active.slot(3));
		runes(5);
		ticks(1);
		assertEquals(3, active.slot(3));
		runes(17);
		ticks(1);
		assertEquals(2, active.slot(3));
	}

	@Test
	public void firstLoadCountsWhenTheSecondNeverSucceeds()
	{
		loadedB();
		when(client.getVarbitValue(RUNE_POUCH_LOADOUT_J_RUNE1)).thenReturn(9);
		click(3, InterfaceID.Bankside.RUNEPOUCH_LOAD_C);
		click(3, InterfaceID.Bankside.RUNEPOUCH_LOAD_J);
		ticks(1);
		runes(5);
		ticks(ActiveLoadout.PENDING_TICKS + 1);
		assertEquals(3, active.slot(3));
	}

	@Test
	public void presetWithTheSameRunesTakesOverAndStays()
	{
		loadedB();
		click(3, InterfaceID.Bankside.RUNEPOUCH_LOAD_D);
		ticks(1);
		assertEquals(4, active.slot(3));
		ticks(ActiveLoadout.PENDING_TICKS + 1);
		assertEquals(4, active.slot(3));
	}

	@Test
	public void emptyingThePouchClearsTheIconForGood()
	{
		loadedB();
		click(3, InterfaceID.Bankside.RUNEPOUCH_LOAD_B);
		ticks(1);
		when(client.getVarbitValue(RUNE_POUCH_QUANTITY_1)).thenReturn(0);
		ticks(1);
		assertEquals(0, active.slot(3));
		ticks(ActiveLoadout.PENDING_TICKS);
		when(client.getVarbitValue(RUNE_POUCH_QUANTITY_1)).thenReturn(20);
		ticks(1);
		assertEquals(0, active.slot(3));
	}

	private void loaded(int view, String name, Integer icon, Integer second)
	{
		click(view, InterfaceID.Bankside.RUNEPOUCH_LOAD_B);
		ticks(1);
		when(config.getRSProfileConfiguration(RUNEPOUCH_LOADOUT_CONFIG_GROUP, "runepouch.loadout." + view + ".2")).thenReturn(name);
		saved.put("runepouch.loadout." + view + ".2.icon", icon);
		saved.put("runepouch.loadout." + view + ".2.icon_1", second);
		when(sprites.getSprite(101, 0)).thenReturn(sprite(Color.RED));
		when(sprites.getSprite(102, 0)).thenReturn(sprite(Color.BLUE));
	}

	@Test
	public void hoverShowsNameAndIconsOfTheLoadedPreset()
	{
		loaded(4, "Zulrah", 101, 102);
		mouse = new Point(20, 20);
		for (int item : new int[]{ItemID.DIVINE_RUNE_POUCH, ItemID.DIVINE_RUNE_POUCH_TROUVER})
		{
			tooltips.clear();
			render(item);
			LoadoutTooltip tooltip = (LoadoutTooltip) tooltips.getTooltips().get(0).getComponent();
			assertEquals("Zulrah", tooltip.getName());
			BufferedImage image = new BufferedImage(300, 60, BufferedImage.TYPE_INT_ARGB);
			Graphics2D graphics = image.createGraphics();
			tooltip.render(graphics);
			graphics.dispose();
			// Both icons are drawn at their own size.
			assertEquals(24 * 24, count(image, Color.RED));
			assertEquals(24 * 24, count(image, Color.BLUE));
		}
	}

	@Test
	public void hoverComesBeforeOtherTooltipsAndFallsBackToTheNumber()
	{
		loaded(3, "", null, null);
		mouse = new Point(20, 20);
		tooltips.add(new Tooltip("runes"));
		render(ItemID.BH_RUNE_POUCH);
		assertEquals(2, tooltips.getTooltips().size());
		assertEquals("Loadout 2", ((LoadoutTooltip) tooltips.getTooltips().get(0).getComponent()).getName());
	}

	@Test
	public void noHoverWithoutALoadoutOrOutsideTheVisiblePouch()
	{
		mouse = new Point(20, 20);
		render(ItemID.BH_RUNE_POUCH);
		loaded(3, "Ice", 101, null);
		render(ItemID.DIVINE_RUNE_POUCH);
		render(1);
		// Inside the item, but scrolled out of the bank's view.
		mouse = new Point(20, 9);
		render(ItemID.BH_RUNE_POUCH);
		mouse = new Point(3, 20);
		render(ItemID.BH_RUNE_POUCH);
		mouse = new Point(20, 20);
		when(client.isMenuOpen()).thenReturn(true);
		render(ItemID.BH_RUNE_POUCH);
		when(client.isMenuOpen()).thenReturn(false);
		when(settings.showPouchTooltip()).thenReturn(false);
		render(ItemID.BH_RUNE_POUCH);
		assertEquals(0, tooltips.getTooltips().size());
	}

	@Test
	public void nameAndIconsAreStackedWithoutAGapWhenThereAreNoIcons()
	{
		Dimension none = size("Ice", 0);
		Dimension one = size("Ice", 1);
		Dimension two = size("Ice", 2);
		assertTrue(one.height >= none.height + 24);
		assertEquals(one.height, two.height);
		assertTrue(two.width >= 2 * 24);
		// A long name makes the hover wider, not higher, and icons do not add to its width.
		String longName = "Zulrah mage switch with thralls and veng";
		assertEquals(none.height, size(longName, 0).height);
		assertEquals(size(longName, 0).width, size(longName, 2).width);
	}

	@Test
	public void renderingLeavesTheGraphicsUnchangedForTheNextTooltip()
	{
		BufferedImage broken = mock(BufferedImage.class);
		when(broken.getWidth()).thenThrow(new IllegalStateException("broken icon"));
		for (BufferedImage icon : new BufferedImage[]{sprite(Color.RED), broken})
		{
			Graphics2D graphics = new BufferedImage(200, 80, BufferedImage.TYPE_INT_ARGB).createGraphics();
			// RuneLite's default tooltip font is smaller than the one our name uses.
			graphics.setFont(FontManager.getRunescapeSmallFont());
			graphics.setColor(Color.PINK);
			graphics.setStroke(new BasicStroke(3));
			graphics.clipRect(0, 0, 150, 70);
			Font font = graphics.getFont();
			Stroke stroke = graphics.getStroke();
			LoadoutTooltip tooltip = new LoadoutTooltip("Ice", Collections.singletonList(icon), Color.BLACK);
			if (icon == broken)
			{
				assertThrows(IllegalStateException.class, () -> tooltip.render(graphics));
			}
			else
			{
				tooltip.render(graphics);
			}
			assertEquals(font, graphics.getFont());
			assertEquals(Color.PINK, graphics.getColor());
			assertEquals(stroke, graphics.getStroke());
			assertEquals(AlphaComposite.SrcOver, graphics.getComposite());
			assertEquals(new Rectangle(0, 0, 150, 70), graphics.getClipBounds());
			graphics.dispose();
		}
	}

	@Test
	public void boxIsDarkOverAnything()
	{
		Color runeLite = ComponentConstants.STANDARD_BACKGROUND_COLOR;
		Color onBlack = boxColor(Color.BLACK, runeLite);
		Color onWhite = boxColor(Color.WHITE, runeLite);
		// Hardly anything behind the box shows through, and it keeps RuneLite's brown tint.
		assertTrue(onWhite.getRed() - onBlack.getRed() <= 25);
		assertTrue(onWhite.getRed() < runeLite.getRed());
		assertTrue(onBlack.getRed() > onBlack.getGreen() && onBlack.getGreen() > onBlack.getBlue());
		// A more solid colour chosen in RuneLite is not made see-through.
		Color solid = new Color(runeLite.getRGB() & 0xFFFFFF);
		assertEquals(boxColor(Color.BLACK, solid), boxColor(Color.WHITE, solid));
	}

	private static Color boxColor(Color behind, Color background)
	{
		BufferedImage image = new BufferedImage(200, 80, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(behind);
		graphics.fillRect(0, 0, 200, 80);
		new LoadoutTooltip("Ice", Collections.emptyList(), background).render(graphics);
		graphics.dispose();
		// Just inside the border, clear of the name.
		return new Color(image.getRGB(2, 2));
	}

	@Test
	public void nameAndIconsAreCentred()
	{
		// A name narrower than the icons, one wider than them, and the longest one allowed.
		for (String name : new String[]{"Ice", "Blood barrage", "Zulrah mage switch with thralls and veng"})
		{
			for (int icons = 0; icons <= 2; icons++)
			{
				BufferedImage image = new BufferedImage(400, 80, BufferedImage.TYPE_INT_ARGB);
				Graphics2D graphics = image.createGraphics();
				LoadoutTooltip tooltip = new LoadoutTooltip(name, Collections.nCopies(icons, sprite(Color.RED)), Color.BLACK);
				tooltip.setPreferredLocation(new java.awt.Point(30, 5));
				tooltip.render(graphics);
				graphics.dispose();
				assertCentred(image, LoadoutTooltip.NAME_COLOR, tooltip.getBounds());
				if (icons > 0)
				{
					assertCentred(image, Color.RED, tooltip.getBounds());
				}
			}
		}
	}

	private static void assertCentred(BufferedImage image, Color color, Rectangle box)
	{
		int left = Integer.MAX_VALUE;
		int right = -1;
		for (int x = 0; x < image.getWidth(); x++)
		{
			for (int y = 0; y < image.getHeight(); y++)
			{
				if (image.getRGB(x, y) == color.getRGB())
				{
					left = Math.min(left, x);
					right = x + 1;
				}
			}
		}
		// Rounding and the blank column beside a letter can shift it slightly.
		assertEquals(box.getCenterX(), (left + right) / 2.0, 1.5);
	}

	private static Dimension size(String name, int icons)
	{
		Graphics2D graphics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		Dimension size = new LoadoutTooltip(name, Collections.nCopies(icons, sprite(Color.RED)), Color.BLACK).render(graphics);
		graphics.dispose();
		return size;
	}

	@Test
	public void nothingIsDrawnOnThePouchItself()
	{
		loaded(3, "Ice", 101, 102);
		mouse = new Point(20, 20);
		BufferedImage image = render(ItemID.BH_RUNE_POUCH);
		assertEquals(1, tooltips.getTooltips().size());
		assertTrue(Arrays.stream(image.getRGB(0, 0, 60, 60, null, 0, 60)).allMatch(pixel -> pixel == 0));
	}

	@Test
	public void shutDownRemovesTheOverlay() throws Exception
	{
		plugin.shutDown();
		verify(overlays).remove(overlay);
	}

	private BufferedImage render(int id)
	{
		BufferedImage image = new BufferedImage(60, 60, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		// The top four pixels of the item are scrolled out of view.
		graphics.clipRect(0, SLOT.y + 4, 60, 60);
		overlay.renderItemOverlay(graphics, id, new WidgetItem(id, 1, new Rectangle(SLOT), null, null));
		graphics.dispose();
		return image;
	}

	private static long count(BufferedImage image, Color color)
	{
		return Arrays.stream(image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth()))
			.filter(pixel -> pixel == color.getRGB()).count();
	}

	private static BufferedImage sprite(Color color)
	{
		BufferedImage image = new BufferedImage(24, 24, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(color);
		graphics.fillRect(0, 0, 24, 24);
		graphics.dispose();
		return image;
	}
}
