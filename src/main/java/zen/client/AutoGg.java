package zen.client;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Says "gg" once when the server announces that a match has ended. Only the server's own messages
 * count, and never ones that read like a player talking.
 */
final class AutoGg {
	private static final Pattern ENDED = Pattern.compile(
			"\\b(winners?|victory|game over|1st killer|(won|lost) the (game|duel|match|fight)|(game|duel|match) (has )?ended)\\b",
			Pattern.CASE_INSENSITIVE);
	private static final long REST = 30_000;
	private static long saidAt;
	private static int waiting;

	private AutoGg() {
	}

	static void register() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) heard(message.getString());
		});
	}

	private static void heard(String text) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!ZenConfig.isOn(Feature.AUTO_GG) || client.player == null || !ENDED.matcher(text).find() || talk(client, text)) return;
		long now = System.currentTimeMillis();
		if (now - saidAt < REST) return;
		saidAt = now;
		// A second later, as a person would.
		waiting = 20;
	}

	/** Some servers send chat as their own messages: "Name: words" or "<Name> words". */
	private static boolean talk(MinecraftClient client, String text) {
		if (text.startsWith("<")) return true;
		int colon = text.indexOf(':');
		if (colon < 0 || client.getNetworkHandler() == null) return false;
		String before = text.substring(0, colon).toLowerCase(Locale.ROOT).strip();
		for (PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
			String name = entry.getProfile().name().toLowerCase(Locale.ROOT);
			if (before.equals(name) || before.endsWith(" " + name)) return true;
		}
		return false;
	}

	static void tick(MinecraftClient client) {
		if (waiting <= 0 || --waiting > 0 || client.player == null) return;
		client.player.networkHandler.sendChatMessage("gg");
	}
}
