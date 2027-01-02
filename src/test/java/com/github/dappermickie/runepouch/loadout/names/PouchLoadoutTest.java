package com.github.dappermickie.runepouch.loadout.names;

import com.google.inject.Guice;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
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
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.runepouch.RunepouchPlugin;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.tooltip.Tooltip;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;
import org.junit.Before;
import org.junit.Test;

import static com.github.dappermickie.runepouch.loadout.names.RunepouchLoadoutNamesConfig.RUNEPOUCH_LOADOUT_CONFIG_GROUP;
import static net.runelite.api.gameval.VarbitID.*;
import static org.junit.Assert.assertEquals;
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
	private final PluginManager plugins = mock(PluginManager.class);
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
			b.bind(PluginManager.class).toInstance(plugins);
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
	public void iconStaysInsideTheSlot()
	{
		loaded(3, "Ice", 101, 102);
		BufferedImage image = render(ItemID.BH_RUNE_POUCH_TROUVER);
		assertEquals(22 * 22, count(image, Color.RED));
		assertEquals(0, count(image, Color.BLUE));
		saved.remove("runepouch.loadout.3.2.icon");
		saved.remove("runepouch.loadout.3.2.icon_1");
		BufferedImage number = render(ItemID.BH_RUNE_POUCH);
		assertTrue(count(number, LoadoutTooltip.NAME_COLOR) > 0);
		for (BufferedImage drawn : new BufferedImage[]{image, number})
		{
			for (int y = 0; y < drawn.getHeight(); y++)
			{
				for (int x = 0; x < drawn.getWidth(); x++)
				{
					if (!SLOT.contains(x, y))
					{
						assertEquals(0, drawn.getRGB(x, y));
					}
				}
			}
		}
	}

	@Test
	public void iconGivesWayToTheBuiltInRunes()
	{
		loaded(3, "Ice", 101, null);
		RunepouchPlugin builtIn = mock(RunepouchPlugin.class);
		when(plugins.getPlugins()).thenReturn(List.of(builtIn));
		assertTrue(count(render(ItemID.BH_RUNE_POUCH), Color.RED) > 0);
		when(plugins.isPluginActive(builtIn)).thenReturn(true);
		for (String mode : new String[]{null, "BOTH", "INVENTORY"})
		{
			when(config.getConfiguration("runepouch", "runePouchOverlayMode")).thenReturn(mode);
			assertEquals(0, count(render(ItemID.BH_RUNE_POUCH), Color.RED));
		}
		when(config.getConfiguration("runepouch", "runePouchOverlayMode")).thenReturn("MOUSE_HOVER");
		assertTrue(count(render(ItemID.BH_RUNE_POUCH), Color.RED) > 0);
		when(settings.showPouchIcon()).thenReturn(false);
		assertEquals(0, count(render(ItemID.BH_RUNE_POUCH), Color.RED));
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
