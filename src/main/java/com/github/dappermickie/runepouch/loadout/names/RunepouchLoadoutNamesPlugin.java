package com.github.dappermickie.runepouch.loadout.names;

import com.google.common.base.Strings;
import com.google.inject.Provides;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import javax.inject.Inject;

import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.FontID;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.ScriptEvent;
import net.runelite.api.events.CommandExecuted;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.PostClientTick;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetClosed;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.SpriteID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.WidgetPositionMode;
import net.runelite.api.widgets.WidgetTextAlignment;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.util.ColorUtil;
import net.runelite.client.util.Text;

@Slf4j
@PluginDescriptor(
	name = "Rune Pouch Loadouts"
)
public class RunepouchLoadoutNamesPlugin extends Plugin
{
	@Inject private Client client;
	@Inject private RunepouchLoadoutNamesConfig config;
	@Inject private ClientThread clientThread;
	@Inject private ConfigManager configManager;
	@Inject private ChatboxPanelManager chatboxPanelManager;
	@Inject private RunepouchLoadoutCompactManager compactManager;
	@Inject private OverlayManager overlayManager;
	@Inject private PouchLoadoutOverlay pouchOverlay;
	@Inject private ActiveLoadout activeLoadout;

	// Package-visible so RunepouchLoadoutCompactManager shares the same "unset" sentinel.
	static final int DEFAULT_LOADOUT_ICON = SpriteID.AccManIcons._6;
	private static final String LOADOUT_PROMPT_FORMAT = "%s<br>" +
		ColorUtil.prependColorTag("(Limit %s Characters)", new Color(0, 0, 170));
	private static final int RUNEPOUCH_LOADOUT_ICON_BG_SPRITE_ID_START = SpriteID.V2StoneButton.TOP_LEFT -1;
	private static final int RUNEPOUCH_LOADOUT_ICON_BG_SPRITE_ID_END = SpriteID.V2StoneButton.BOTTOM +1;

	private static final List<Integer> NAME_INTERFACE_IDS = List.of(
		InterfaceID.Bankside.RUNEPOUCH_NAME_A,
		InterfaceID.Bankside.RUNEPOUCH_NAME_B,
		InterfaceID.Bankside.RUNEPOUCH_NAME_C,
		InterfaceID.Bankside.RUNEPOUCH_NAME_D,
		InterfaceID.Bankside.RUNEPOUCH_NAME_E,
		InterfaceID.Bankside.RUNEPOUCH_NAME_F,
		InterfaceID.Bankside.RUNEPOUCH_NAME_G,
		InterfaceID.Bankside.RUNEPOUCH_NAME_H,
		InterfaceID.Bankside.RUNEPOUCH_NAME_I,
		InterfaceID.Bankside.RUNEPOUCH_NAME_J
	);

	private static final List<Integer> LOAD_INTERFACE_IDS = List.of(
		InterfaceID.Bankside.RUNEPOUCH_LOAD_A,
		InterfaceID.Bankside.RUNEPOUCH_LOAD_B,
		InterfaceID.Bankside.RUNEPOUCH_LOAD_C,
		InterfaceID.Bankside.RUNEPOUCH_LOAD_D,
		InterfaceID.Bankside.RUNEPOUCH_LOAD_E,
		InterfaceID.Bankside.RUNEPOUCH_LOAD_F,
		InterfaceID.Bankside.RUNEPOUCH_LOAD_G,
		InterfaceID.Bankside.RUNEPOUCH_LOAD_H,
		InterfaceID.Bankside.RUNEPOUCH_LOAD_I,
		InterfaceID.Bankside.RUNEPOUCH_LOAD_J
	);

	private int lastRunepouchVarbitValue = 0;

	// Gate compact layout updates while the panel is closed.
	private boolean runepouchPanelOpen;

	@Override
	protected void startUp() throws Exception
	{
		overlayManager.add(pouchOverlay);
		compactManager.setRenameRequestHandler(slotIndex -> renameLoadout(slotIndex + 1));
		compactManager.setIconChangeRequestHandler((slotIndex, layer) -> changeLoadoutIcon(slotIndex + 1, layer));

		clientThread.invokeLater(() -> {
			var runepouchWidget = client.getWidget(InterfaceID.Bankside.RUNEPOUCH_CONTAINER);
			if (runepouchWidget != null && !runepouchWidget.isHidden()) {
				runepouchPanelOpen = true;
				reloadRunepouchLoadout();
			}
		});
	}

	@Override
	protected void shutDown() throws Exception
	{
		overlayManager.remove(pouchOverlay);
		activeLoadout.reset();
		runepouchPanelOpen = false;
		clientThread.invokeLater(() -> {
			resetRunepouchWidget();
			compactManager.restoreNativeLayout();
		});
	}

	@Subscribe
	public void onPostClientTick(PostClientTick event)
	{
		if (!runepouchPanelOpen || !config.enableCompactLayout())
		{
			return;
		}

		compactManager.suppressVanillaInterference();
	}

	@Subscribe(priority = -1)
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		if (event.isConsumed() || event.getMenuAction() != MenuAction.CC_OP || event.getId() != 1)
		{
			return;
		}
		int index = LOAD_INTERFACE_IDS.indexOf(event.getParam1());
		if (index >= 0)
		{
			int view = client.getVarbitValue(VarbitID.BANK_VIEWCONTAINER);
			if (view == 3 || view == 4)
			{
				activeLoadout.load(view, index + 1);
			}
		}
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		activeLoadout.reset();
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			activeLoadout.reset();
		}
	}

	// Picks up rune edits made through vanilla's own rune picker.
	@Subscribe
	public void onGameTick(GameTick event)
	{
		activeLoadout.tick();
		if (!runepouchPanelOpen || !config.enableCompactLayout())
		{
			return;
		}

		compactManager.refreshRuneContents();
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed event)
	{
		if (event.getGroupId() == InterfaceID.BANKMAIN || event.getGroupId() == InterfaceID.BANKSIDE)
		{
			chatboxPanelManager.close();
		}
	}

	@Subscribe
	public void onMenuOpened(MenuOpened event)
	{
		MenuEntry[] actions = event.getMenuEntries();
		MenuEntry firstEntry = event.getFirstEntry();

		Widget widget = firstEntry.getWidget();
		if (widget == null) return;

		var widgetId = widget.getId();

		var loadoutIndex = LOAD_INTERFACE_IDS.indexOf(widgetId);
		if (loadoutIndex == -1) return;

		setLoadMenuActions(loadoutIndex + 1, actions);
	}

	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		var menuEntry = event.getMenuEntry();
		var widget = menuEntry.getWidget();
		if (widget == null) return;

		var widgetId = widget.getId();

		var loadoutIndex = LOAD_INTERFACE_IDS.indexOf(widgetId);
		if (loadoutIndex != -1) {
			setLoadMenuEntry(loadoutIndex + 1, menuEntry);
			return;
		}

		loadoutIndex = NAME_INTERFACE_IDS.indexOf(widgetId);
		if (loadoutIndex != -1) {
			setRenameMenuEntry(loadoutIndex + 1, menuEntry);
			return;
		}

		if (menuEntry.getIdentifier() == 1) {
			Widget original = compactManager.getRuneIconOriginal(widgetId);
			if (original != null) {
				menuEntry.setParam0(original.getIndex());
				menuEntry.setParam1(original.getId());
				menuEntry.setIdentifier(1);
				menuEntry.setType(MenuAction.CC_OP);
				menuEntry.setItemId(original.getItemId());
			}
		}
	}

	private void setLoadMenuActions(int loadoutId, MenuEntry[] actions)
	{
		var leftClickMenus = new ArrayList<>(actions.length + 1);
		leftClickMenus.add(client.getMenu().createMenuEntry(1)
			.setOption("Rename")
			.setTarget(getLoadoutName(loadoutId))
			.setType(MenuAction.RUNELITE)
			.onClick((MenuEntry e) -> renameLoadout(loadoutId)));

		if (config.enableRunePouchIcons()) {
			leftClickMenus.add(createIconMenu(loadoutId, 0));
			leftClickMenus.add(createIconMenu(loadoutId, 1));

			leftClickMenus.add(client.getMenu().createMenuEntry(1)
				.setOption("Reset")
				.setTarget("Icons")
				.setType(MenuAction.RUNELITE)
				.onClick((MenuEntry e) -> {
					resetLoadoutIcon(loadoutId, 0);
					resetLoadoutIcon(loadoutId, 1);
				}));
		}
	}

	private MenuEntry createIconMenu(int loadoutId, int layer) {
		var iconMenuEntry = client.getMenu().createMenuEntry(1)
			.setOption("Change")
			.setTarget("Icon " + (layer + 1))
			.setType(MenuAction.RUNELITE)
			.onClick((MenuEntry e) -> changeLoadoutIcon(loadoutId, layer));

		var iconSubMenu = iconMenuEntry.createSubMenu();

		iconSubMenu.createMenuEntry(-1)
			.setOption("Remove")
			.setType(MenuAction.RUNELITE)
			.onClick((MenuEntry e) -> resetLoadoutIcon(loadoutId, layer));
			
		iconSubMenu.createMenuEntry(-1)
			.setOption("Change")
			.setType(MenuAction.RUNELITE)
			.onClick((MenuEntry e) -> changeLoadoutIcon(loadoutId, layer));

		return iconMenuEntry;
	}

	private void setLoadMenuEntry(int loadoutId, MenuEntry menuEntry)
	{
		menuEntry
			.setOption("Load")
			.setTarget(getLoadoutName(loadoutId));
	}

	private void setRenameMenuEntry(int loadoutId, MenuEntry menuEntry)
	{
		menuEntry
			.setOption("Rename")
			.setTarget(getLoadoutName(loadoutId));
	}

	private String getLoadoutName(int id)
	{
		String loadoutName = configManager.getRSProfileConfiguration(RunepouchLoadoutNamesConfig.RUNEPOUCH_LOADOUT_CONFIG_GROUP, "runepouch.loadout." + lastRunepouchVarbitValue + "." + id);

		if (loadoutName == null || loadoutName.isEmpty())
		{
			loadoutName = "Loadout " + id;
			configManager.setRSProfileConfiguration(RunepouchLoadoutNamesConfig.RUNEPOUCH_LOADOUT_CONFIG_GROUP, "runepouch.loadout." + lastRunepouchVarbitValue + "." + id, loadoutName);
		}

		return loadoutName;
	}

	/** The name for display, without saving a default one. */
	String getLoadoutName(int view, int id)
	{
		String name = configManager.getRSProfileConfiguration(RunepouchLoadoutNamesConfig.RUNEPOUCH_LOADOUT_CONFIG_GROUP, "runepouch.loadout." + view + "." + id);
		return Strings.isNullOrEmpty(name) ? "Loadout " + id : name;
	}

	private void renameLoadout(int id)
	{
		String oldLoadoutName = getLoadoutName(id);
		chatboxPanelManager.openTextInput(String.format(LOADOUT_PROMPT_FORMAT, "Loadout: ", 40))
			.value(Strings.nullToEmpty(oldLoadoutName))
			.onDone((newLoadoutName) ->
			{
				if (newLoadoutName == null) {
					return;
				}

				newLoadoutName = Text.removeTags(newLoadoutName).trim();
				configManager.setRSProfileConfiguration(RunepouchLoadoutNamesConfig.RUNEPOUCH_LOADOUT_CONFIG_GROUP, "runepouch.loadout." + lastRunepouchVarbitValue + "." + id, newLoadoutName);
				clientThread.invokeLater(this::reloadRunepouchLoadout);
			}).build();
	}

	private int getLoadoutIcon(int id, int layer)
	{
		return getLoadoutIcon(lastRunepouchVarbitValue, id, layer);
	}

	int getLoadoutIcon(int view, int id, int layer)
	{
		if (!config.enableRunePouchIcons())
		{
			return DEFAULT_LOADOUT_ICON;
		}

		var iconStr = layer == 0 ? ".icon" : ".icon_" + layer;
		Integer icon = configManager.getRSProfileConfiguration(RunepouchLoadoutNamesConfig.RUNEPOUCH_LOADOUT_CONFIG_GROUP,
			"runepouch.loadout." + view + "." + id + iconStr, Integer.class);
		return icon == null ? DEFAULT_LOADOUT_ICON : icon;
	}

	private void setLoadoutIcon(int id, int icon, int layer)
	{
		var iconStr = layer == 0 ? ".icon" : ".icon_" + layer;

		if (icon >= 0) {
			configManager.setRSProfileConfiguration(RunepouchLoadoutNamesConfig.RUNEPOUCH_LOADOUT_CONFIG_GROUP, "runepouch.loadout." + lastRunepouchVarbitValue + "." + id + iconStr, String.valueOf(icon));
		} else {
			configManager.unsetRSProfileConfiguration(RunepouchLoadoutNamesConfig.RUNEPOUCH_LOADOUT_CONFIG_GROUP, "runepouch.loadout." + lastRunepouchVarbitValue + "." + id + iconStr);
		}
		clientThread.invokeLater(this::reloadRunepouchLoadout);
	}

	private void resetLoadoutIcon(int id, int layer)
	{
		chatboxPanelManager.close();

		if (layer == 0) {
			setLoadoutIcon(id, DEFAULT_LOADOUT_ICON, 0);
		} else if (layer == 1) {
			setLoadoutIcon(id, -1, 1);
		}
	}

	private void changeLoadoutIcon(int id, int layer)
	{
		new RunepouchLoadoutIconChatbox(chatboxPanelManager, clientThread, client)
			.currentSpriteID(getLoadoutIcon(id, layer))
			.onDone((spriteId) -> {
				setLoadoutIcon(id, spriteId, layer);
			})
			.build();
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (event.getVarbitId() == VarbitID.BANK_VIEWCONTAINER)
		{
			final int varbitValue = event.getValue();
			if (varbitValue == 3 || varbitValue == 4)
			{
				if (!runepouchPanelOpen)
				{
					// Fresh open (was closed) — cached widget references are now stale.
					compactManager.resetTrackedState();
				}
				lastRunepouchVarbitValue = varbitValue;
				runepouchPanelOpen = true;
				clientThread.invokeLater(this::reloadRunepouchLoadout);
			} else if (varbitValue == 0) {
				// 0 = bank container closed, so hide the icon chatbox
				chatboxPanelManager.close();
				runepouchPanelOpen = false;
				clientThread.invokeLater(compactManager::restoreNativeLayout);
			}
		} else if (event.getVarbitId() == VarbitID.SETTINGS_RUNEPOUCH_LOADOUT_NAMES_DISABLED) {
			var disableLoadoutNames = event.getValue() == 1 ? "true" : "false";
			configManager.setRSProfileConfiguration(RunepouchLoadoutNamesConfig.RUNEPOUCH_LOADOUT_CONFIG_GROUP, "hideRunePouchNames", disableLoadoutNames);
			
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!event.getGroup().equals(RunepouchLoadoutNamesConfig.RUNEPOUCH_LOADOUT_CONFIG_GROUP)) return;
		if (event.getKey().startsWith(ActiveLoadout.KEY)) return;

		if (event.getKey().equals("hideRunePouchNames")) {
			var disableLoadoutNames = event.getNewValue().equals("true") ? 1 : 0;
			clientThread.invoke(() ->client.setVarbit(VarbitID.SETTINGS_RUNEPOUCH_LOADOUT_NAMES_DISABLED, disableLoadoutNames));
		}
		
		clientThread.invokeLater(this::reloadRunepouchLoadout);
	}

	private void resetRunepouchWidget()
	{
    // TODO: Implement
		// Closing the bank resets this anyway, so this would be a niece QoL for people toggling this plugin with the rune pouch open
	}

	private void reloadRunepouchLoadout()
	{
		if (config.enableCompactLayout())
		{
			// The classic layout's icon overlay (child 9/10) isn't cleared by applyGrid() — hide it explicitly.
			for (int loadWidgetID : LOAD_INTERFACE_IDS)
			{
				var loadButton = client.getWidget(loadWidgetID);
				if (loadButton == null)
				{
					continue;
				}

				var oldIcon = loadButton.getChild(9);
				if (oldIcon != null)
				{
					oldIcon.setHidden(true);
				}

				var oldLayerIcon = loadButton.getChild(10);
				if (oldLayerIcon != null)
				{
					oldLayerIcon.setHidden(true);
				}
			}

			compactManager.applyGrid(lastRunepouchVarbitValue);
			return;
		}

		// Idempotent — reverts compact mode's widget geometry/hides.
		compactManager.restoreNativeLayout();
		reloadRunepouchLoadoutSimple();
	}

	private void reloadRunepouchLoadoutSimple()
	{
		if (config.enableRunePouchNames()) {
			for (int i = 0; i < NAME_INTERFACE_IDS.size(); i++) {
				final int nameWidgetIndex = i + 1;
				var nameWidgetID = NAME_INTERFACE_IDS.get(i);
				var nameWidget = client.getWidget(nameWidgetID);

				if (nameWidget == null) continue;

				nameWidget.setHidden(false);
				nameWidget.setType(WidgetType.TEXT);
				nameWidget.setFontId(FontID.PLAIN_12);
				nameWidget.setTextColor(0xFF981F);
				nameWidget.setTextShadowed(true);
				nameWidget.setText(getLoadoutName(nameWidgetIndex));
				nameWidget.setYPositionMode(WidgetPositionMode.ABSOLUTE_TOP);
				nameWidget.setOriginalY(0);
				nameWidget.setYTextAlignment(WidgetTextAlignment.TOP);
				nameWidget.setXPositionMode(WidgetPositionMode.ABSOLUTE_LEFT);
				nameWidget.setHidden(false);
				nameWidget.setHasListener(true);
				nameWidget.clearActions();
				nameWidget.setAction(0, "Rename");
				nameWidget.setTargetVerb(getLoadoutName(nameWidgetIndex));
				nameWidget.setOnOpListener((JavaScriptCallback) (ScriptEvent event) -> {
					if (event.getOp() != 1) return;
					renameLoadout(nameWidgetIndex);
				});
				nameWidget.revalidate();
			}
		}

		for (int i = 0; i < LOAD_INTERFACE_IDS.size(); i++) {
			final int loadWidgetIndex = i + 1;
			final int loadWidgetID = LOAD_INTERFACE_IDS.get(i);

			Widget loadButton = client.getWidget(loadWidgetID);
			if (loadButton != null) {
				var loadoutIcon = getLoadoutIcon(loadWidgetIndex, 0);
				var loadoutIconLayer = getLoadoutIcon(loadWidgetIndex, 1);
				var isCustomLoadoutIcon = loadoutIcon != DEFAULT_LOADOUT_ICON;
				var isCustomLoadoutIconLayer = loadoutIconLayer != DEFAULT_LOADOUT_ICON;

				var iconSprite = loadButton.createChild(9, WidgetType.GRAPHIC);
				iconSprite.setSpriteId(loadoutIcon);
				iconSprite.setOriginalWidth(RunepouchLoadoutConst.CUSTOM_ICON_LAYER_SIZE);
				iconSprite.setOriginalHeight(RunepouchLoadoutConst.CUSTOM_ICON_LAYER_SIZE);
				iconSprite.setXPositionMode(WidgetPositionMode.ABSOLUTE_LEFT);
				iconSprite.setYPositionMode(WidgetPositionMode.ABSOLUTE_TOP);
				iconSprite.setOriginalX(-1);
				iconSprite.setOriginalY(-1);
				iconSprite.setOpacity(isCustomLoadoutIcon ? 0 : 50);

				if (!isCustomLoadoutIconLayer) {
					iconSprite.setXPositionMode(WidgetPositionMode.ABSOLUTE_CENTER);
					iconSprite.setYPositionMode(WidgetPositionMode.ABSOLUTE_CENTER);
					iconSprite.setOriginalX(0);
					iconSprite.setOriginalY(0);
					if (isCustomLoadoutIcon) {
						iconSprite.setOriginalWidth(RunepouchLoadoutConst.CUSTOM_ICON_SIZE);
						iconSprite.setOriginalHeight(RunepouchLoadoutConst.CUSTOM_ICON_SIZE);
					}
				}
				iconSprite.revalidate();

				var layerSprite = loadButton.createChild(10, WidgetType.GRAPHIC);
				layerSprite.setSpriteId(loadoutIconLayer);
				layerSprite.setOriginalWidth(RunepouchLoadoutConst.CUSTOM_ICON_LAYER_SIZE);
				layerSprite.setOriginalHeight(RunepouchLoadoutConst.CUSTOM_ICON_LAYER_SIZE);
				layerSprite.setXPositionMode(WidgetPositionMode.ABSOLUTE_RIGHT);
				layerSprite.setYPositionMode(WidgetPositionMode.ABSOLUTE_BOTTOM);
				layerSprite.setOriginalX(-1);
				layerSprite.setOriginalY(-1);
				layerSprite.setOpacity(isCustomLoadoutIconLayer ? 0 : 50);
				layerSprite.setHidden(!isCustomLoadoutIconLayer);
				layerSprite.revalidate();

				// All of this is to handle the icon changing when hovering
				var buttonElementOffset = 8;
		
				loadButton.setOnMouseLeaveListener((JavaScriptCallback) (ScriptEvent event) -> {
					if (iconSprite != null) {
						iconSprite.setSpriteId(loadoutIcon);
						iconSprite.setOpacity(isCustomLoadoutIcon ? 0 : 50);
						iconSprite.revalidate();
					}

					if (layerSprite != null) {
						layerSprite.setSpriteId(loadoutIconLayer);
						layerSprite.setOpacity(isCustomLoadoutIconLayer ? 0 : 50);
						layerSprite.revalidate();
					}

					var buttonElements = event.getSource().getDynamicChildren();
					for (var buttonElement : buttonElements) {
						if (buttonElement.getType() != WidgetType.GRAPHIC) continue;
						if (buttonElement.getSpriteId() >= (RUNEPOUCH_LOADOUT_ICON_BG_SPRITE_ID_START + buttonElementOffset) && buttonElement.getSpriteId() < (RUNEPOUCH_LOADOUT_ICON_BG_SPRITE_ID_END + buttonElementOffset)) {
							buttonElement.setSpriteId(buttonElement.getSpriteId() - buttonElementOffset);
							buttonElement.setOpacity(0);
							buttonElement.revalidate();
						}
					}
				});
				
				loadButton.setOnMouseRepeatListener((JavaScriptCallback) (ScriptEvent event) -> {
					if (iconSprite != null) {
						iconSprite.setSpriteId(loadoutIcon);
						iconSprite.setOpacity(0);
						iconSprite.revalidate();
					}

					if (layerSprite != null) {
						layerSprite.setSpriteId(loadoutIconLayer);
						layerSprite.setOpacity(0);
						layerSprite.revalidate();
					}

					var buttonElements = event.getSource().getDynamicChildren();
					for (var buttonElement : buttonElements) {
						if (buttonElement.getType() != WidgetType.GRAPHIC) continue;
						if (buttonElement.getSpriteId() >= RUNEPOUCH_LOADOUT_ICON_BG_SPRITE_ID_START && buttonElement.getSpriteId() < RUNEPOUCH_LOADOUT_ICON_BG_SPRITE_ID_END) {
							buttonElement.setSpriteId(buttonElement.getSpriteId() + buttonElementOffset);
							buttonElement.setOpacity(50);
							buttonElement.revalidate();
						}
					}
				});
			}
		}
	}

	@Provides
	RunepouchLoadoutNamesConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(RunepouchLoadoutNamesConfig.class);
	}

	@Subscribe
	public void onCommandExecuted(CommandExecuted event) {
		if (event.getCommand().equals("resetrunepouchloadout")) {
			clientThread.invoke(this::resetRunepouchWidget);
		} else if (event.getCommand().equals("reloadrunepouchloadout")) {
			clientThread.invoke(this::reloadRunepouchLoadout);
		}
	}
}
