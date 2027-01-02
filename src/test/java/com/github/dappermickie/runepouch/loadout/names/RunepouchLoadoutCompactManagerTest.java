package com.github.dappermickie.runepouch.loadout.names;

import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import org.junit.Test;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_MOCKS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class RunepouchLoadoutCompactManagerTest
{
	@Test
	public void preservesRebuiltLoadButtonFrameOnHover()
	{
		Client client = mock(Client.class);
		Widget container = mock(Widget.class);
		when(container.getWidth()).thenReturn(190);
		when(client.getWidget(InterfaceID.Bankside.RUNEPOUCH_LOADOUT_CONTAINER)).thenReturn(container);
		when(client.getWidget(InterfaceID.Bankside.RUNEPOUCH_LOADOUT_A)).thenReturn(mock(Widget.class, RETURNS_MOCKS));
		Widget button = mock(Widget.class);
		when(client.getWidget(InterfaceID.Bankside.RUNEPOUCH_LOAD_A)).thenReturn(button);

		// At rest the right edge uses absolute coordinates in the 30 x 32 button.
		Widget idleEdge = mock(Widget.class);
		when(idleEdge.getOriginalX()).thenReturn(21);
		when(idleEdge.getOriginalY()).thenReturn(9);
		when(idleEdge.getOriginalHeight()).thenReturn(14);
		when(button.getDynamicChildren()).thenReturn(new Widget[]{idleEdge});

		RunepouchLoadoutCompactManager manager = new RunepouchLoadoutCompactManager(
			client, mock(ConfigManager.class), mock(RunepouchLoadoutNamesConfig.class));
		manager.applyGrid(4);
		verify(button).setOriginalWidth(30);

		// Hover anchors the new edge to the right with zero offsets and height minus 18.
		Widget hoverEdge = mock(Widget.class);
		when(hoverEdge.getOriginalHeight()).thenReturn(18);
		when(button.getDynamicChildren()).thenReturn(new Widget[]{hoverEdge});
		manager.suppressVanillaInterference();
		manager.applyGrid(4);

		verify(hoverEdge, never()).setOriginalX(anyInt());
		verify(hoverEdge, never()).setOriginalY(anyInt());
		verify(hoverEdge, never()).setOriginalHeight(anyInt());
	}
}
