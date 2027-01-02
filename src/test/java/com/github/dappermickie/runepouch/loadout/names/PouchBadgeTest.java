package com.github.dappermickie.runepouch.loadout.names;

import com.google.inject.Guice;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Before;
import org.junit.Test;

import static com.github.dappermickie.runepouch.loadout.names.RunepouchLoadoutNamesConfig.RUNEPOUCH_LOADOUT_CONFIG_GROUP;
import static net.runelite.api.gameval.VarbitID.*;
import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.*;

public class PouchBadgeTest
{
	private final Client client = mock(Client.class);
	private final ConfigManager config = mock(ConfigManager.class);
	private final SpriteManager sprites = mock(SpriteManager.class);
	private final OverlayManager overlays = mock(OverlayManager.class);
	private final RunepouchLoadoutNamesConfig settings = mock(RunepouchLoadoutNamesConfig.class, CALLS_REAL_METHODS);
	private final RunepouchLoadoutNamesPlugin plugin = new RunepouchLoadoutNamesPlugin();
	private final Map<String, Integer> saved = new HashMap<>();
	private ActiveLoadout active;
	private PouchBadgeOverlay overlay;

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
			b.bind(RunepouchLoadoutNamesPlugin.class).toInstance(plugin);
		});
		active = injector.getInstance(ActiveLoadout.class);
		when(config.getRSProfileConfiguration(eq(RUNEPOUCH_LOADOUT_CONFIG_GROUP), anyString(), eq(Integer.class)))
			.thenAnswer(i -> saved.get(i.getArgument(1)));
		doAnswer(i -> saved.put(i.getArgument(1), i.getArgument(2)))
			.when(config).setRSProfileConfiguration(eq(RUNEPOUCH_LOADOUT_CONFIG_GROUP), anyString(), anyInt());
		doAnswer(i -> saved.remove(i.getArgument(1)))
			.when(config).unsetRSProfileConfiguration(eq(RUNEPOUCH_LOADOUT_CONFIG_GROUP), anyString());
		plugin.startUp();
		var captor = org.mockito.ArgumentCaptor.forClass(PouchBadgeOverlay.class);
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

	@Test
	public void badgeClearsTheBuiltInQuantityLabel()
	{
		click(3, InterfaceID.Bankside.RUNEPOUCH_LOAD_B);
		plugin.onGameTick(null);
		when(sprites.getSprite(101, 0)).thenReturn(sprite(Color.RED));
		saved.put("runepouch.loadout.3.2.icon", 101);
		saved.put("runepouch.loadout.3.2.icon_1", 101);
		for (int width : new int[]{32, 36})
		{
			BufferedImage image = new BufferedImage(width, 40, BufferedImage.TYPE_INT_ARGB);
			Graphics2D graphics = image.createGraphics();
			int id = ItemID.BH_RUNE_POUCH;
			overlay.renderItemOverlay(graphics, id, new WidgetItem(id, 1, new Rectangle(0, 8, width, 32), null, null));
			graphics.setFont(net.runelite.client.ui.FontManager.getRunescapeSmallFont());
			graphics.setColor(Color.YELLOW);
			graphics.drawString("16K", 11, 8 + 12);
			graphics.dispose();
			long pixels = java.util.Arrays.stream(image.getRGB(0, 0, width, 40, null, 0, width))
				.filter(pixel -> pixel == Color.RED.getRGB()).count();
			assertEquals(2 * 8 * 8, pixels);
		}
	}

	@Test
	public void fullDivineBadgeClearsTheBuiltInRuneGrid()
	{
		when(client.getVarbitValue(RUNE_POUCH_LOADOUT_B_RUNE2)).thenReturn(2);
		when(client.getVarbitValue(RUNE_POUCH_LOADOUT_B_RUNE3)).thenReturn(3);
		when(client.getVarbitValue(RUNE_POUCH_LOADOUT_B_RUNE4)).thenReturn(4);
		when(client.getVarbitValue(RUNE_POUCH_TYPE_2)).thenReturn(2);
		when(client.getVarbitValue(RUNE_POUCH_TYPE_3)).thenReturn(3);
		when(client.getVarbitValue(RUNE_POUCH_TYPE_4)).thenReturn(4);
		when(client.getVarbitValue(RUNE_POUCH_QUANTITY_2)).thenReturn(1);
		when(client.getVarbitValue(RUNE_POUCH_QUANTITY_3)).thenReturn(1);
		when(client.getVarbitValue(RUNE_POUCH_QUANTITY_4)).thenReturn(1);
		click(4, InterfaceID.Bankside.RUNEPOUCH_LOAD_B);
		plugin.onGameTick(null);
		when(sprites.getSprite(101, 0)).thenReturn(sprite(Color.RED));
		when(sprites.getSprite(102, 0)).thenReturn(sprite(Color.BLUE));
		saved.put("runepouch.loadout.4.2.icon", 101);
		saved.put("runepouch.loadout.4.2.icon_1", 102);
		for (int width : new int[]{32, 36})
		{
			BufferedImage image = new BufferedImage(width, 32, BufferedImage.TYPE_INT_ARGB);
			Graphics2D graphics = image.createGraphics();
			int id = ItemID.DIVINE_RUNE_POUCH;
			overlay.renderItemOverlay(graphics, id, new WidgetItem(id, 1, new Rectangle(0, 0, width, 32), null, null));
			// RuneLite draws its top row and quantity bars starting at y + 5.
			graphics.setColor(Color.GREEN);
			graphics.fillRect(17, 5, 13, 11);
			graphics.dispose();
			assertEquals(Color.RED.getRGB(), image.getRGB(width - 12, 1));
			assertEquals(Color.BLUE.getRGB(), image.getRGB(width - 4, 1));
			assertEquals(0, image.getRGB(width - 1, 5));
		}
	}

	@Test
	public void drawsOnlyConfiguredLayersOnMatchingPouches() throws Exception
	{
		when(sprites.getSprite(101, 0)).thenReturn(sprite(Color.RED));
		when(sprites.getSprite(102, 0)).thenReturn(sprite(Color.BLUE));
		click(3, InterfaceID.Bankside.RUNEPOUCH_LOAD_B);
		plugin.onGameTick(null);
		assertEquals(0, render(ItemID.BH_RUNE_POUCH).getRGB(31, 6));
		saved.put("runepouch.loadout.3.2.icon", 101);
		assertEquals(Color.RED.getRGB(), render(ItemID.BH_RUNE_POUCH_TROUVER).getRGB(37, 9));
		assertEquals(0, render(ItemID.BH_RUNE_POUCH).getRGB(31, 5));
		assertEquals(0, render(ItemID.DIVINE_RUNE_POUCH).getRGB(31, 6));
		assertEquals(0, render(1).getRGB(31, 6));
		click(4, InterfaceID.Bankside.RUNEPOUCH_LOAD_B);
		plugin.onGameTick(null);
		saved.put("runepouch.loadout.4.2.icon", 102);
		saved.put("runepouch.loadout.4.2.icon_1", 101);
		for (int item : new int[]{ItemID.DIVINE_RUNE_POUCH, ItemID.DIVINE_RUNE_POUCH_TROUVER})
		{
			BufferedImage image = render(item);
			assertEquals(Color.BLUE.getRGB(), image.getRGB(25, 6));
			assertEquals(Color.RED.getRGB(), image.getRGB(32, 8));
			assertEquals(0, image.getRGB(21, 6));
		}
		when(settings.showPouchBadge()).thenReturn(false);
		assertEquals(0, render(ItemID.DIVINE_RUNE_POUCH).getRGB(31, 6));
		plugin.shutDown();
		verify(overlays).remove(overlay);
	}

	private BufferedImage render(int id)
	{
		BufferedImage image = new BufferedImage(46, 42, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graphics.clipRect(0, 6, 46, 36);
		overlay.renderItemOverlay(graphics, id, new WidgetItem(id, 1, new Rectangle(6, 9, 32, 32), null, null));
		graphics.dispose();
		return image;
	}

	private static BufferedImage sprite(Color color)
	{
		BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		image.setRGB(0, 0, color.getRGB());
		return image;
	}
}
