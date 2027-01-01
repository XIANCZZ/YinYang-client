package zen.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientLoginConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.ServerList;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.WorldSavePath;

import java.nio.file.Path;

/** Extra buttons on Minecraft's own screens, and counting attacks. */
final class Hooks {
	private static ServerInfo lastServer;

	private Hooks() {
	}

	static void register() {
		ClientLoginConnectionEvents.INIT.register((handler, client) -> lastServer = client.getCurrentServerEntry());

		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> remember(client));

		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClient()) {
				Combo.attack(entity);
				Combat.attack(entity);
			}
			return ActionResult.PASS;
		});

		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			// Without a keyboard, the pause menu is the way into Zen.
			if (screen instanceof GameMenuScreen) {
				Screens.getButtons(screen).add(button("YinYang menu", 6, 6, 80, () -> client.setScreen(new ZenScreen())));
				if (ZenConfig.isOn(Feature.WAYPOINTS)) {
					Screens.getButtons(screen).add(button("Waypoints", 6, 29, 80, () -> client.setScreen(new WaypointScreen())));
				}
			}
			if (screen instanceof DisconnectedScreen && lastServer != null && ZenConfig.isOn(Feature.RECONNECT)) {
				ServerInfo server = lastServer;
				Screens.getButtons(screen).add(button("Reconnect to " + server.name, width / 2 - 100, height - 28, 200,
						() -> reconnect(client, server)));
			}
		});
	}

	/** Notes where you are, for the main menu's "Jump back in". */
	private static void remember(MinecraftClient client) {
		if (client.getServer() != null) {
			Path folder = client.getServer().getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize().getFileName();
			if (folder != null) {
				ZenConfig.rememberWorld(folder.toString(), client.getServer().getSaveProperties().getLevelName());
			}
			return;
		}
		ServerInfo server = client.getCurrentServerEntry();
		if (server != null && !server.isRealm()) ZenConfig.rememberServer(server.name, server.address);
	}

	/** Where "Jump back in" would go, or null when there is nowhere yet. */
	static String lastPlace() {
		if (ZenConfig.lastServer() != null) return ZenConfig.lastServerName();
		return ZenConfig.lastWorld() != null ? ZenConfig.lastWorldName() : null;
	}

	static void jumpBack(MinecraftClient client, Screen menu) {
		String address = ZenConfig.lastServer();
		if (address != null) {
			// The saved entry keeps its resource pack choice.
			ServerList list = new ServerList(client);
			list.loadFile();
			ServerInfo server = list.get(address);
			if (server == null) server = new ServerInfo(ZenConfig.lastServerName(), address, ServerInfo.ServerType.OTHER);
			ConnectScreen.connect(menu, client, ServerAddress.parse(address), server, false, null);
			return;
		}
		String world = ZenConfig.lastWorld();
		if (world == null) return;
		if (!client.getLevelStorage().levelExists(world)) {
			ZenConfig.forgetLast();
			client.setScreen(new SelectWorldScreen(menu));
			return;
		}
		client.createIntegratedServerLoader().start(world, () -> client.setScreen(menu));
	}

	private static ButtonWidget button(String label, int x, int y, int width, Runnable action) {
		return ButtonWidget.builder(Text.literal(label), pressed -> action.run()).dimensions(x, y, width, 20).build();
	}

	private static void reconnect(MinecraftClient client, ServerInfo server) {
		ConnectScreen.connect(new MultiplayerScreen(new TitleScreen()), client, ServerAddress.parse(server.address),
				server, false, null);
	}
}
