package zen.client;

import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Holds back a message with your own position in it. Sending the same one again lets it through. */
final class CoordsGuard {
	private static final Pattern NUMBER = Pattern.compile("(?<![A-Za-z0-9_])-?\\d{1,8}(?:\\.\\d+)?(?![A-Za-z0-9_])");
	/** Commands that carry chat to other people. */
	private static final Pattern TALK = Pattern.compile("(?i)^(msg|tell|w|whisper|r|reply|me|say|tm|teammsg|pc|gc) .*");
	private static final double NEAR = 100;

	private static String held;
	private static long heldAt;

	private CoordsGuard() {
	}

	static void register() {
		ClientSendMessageEvents.ALLOW_CHAT.register(CoordsGuard::allow);
		ClientSendMessageEvents.ALLOW_COMMAND.register(command -> !TALK.matcher(command).matches() || allow(command));
	}

	private static boolean allow(String message) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!ZenConfig.isOn(Feature.COORD_GUARD) || client.player == null
				|| !givesAway(message, client.player.getX(), client.player.getZ())) return true;
		long now = System.currentTimeMillis();
		if (message.equals(held) && now - heldAt < 15_000) {
			held = null;
			return true;
		}
		held = message;
		heldAt = now;
		ZenHud.notice("Held: has your coords. Send again to allow");
		return false;
	}

	/** True when the text holds your x and, later on, your z, to within {@value #NEAR} blocks. */
	private static boolean givesAway(String message, double x, double z) {
		// Close to the middle of the world every small number would match.
		if (Math.abs(x) < NEAR && Math.abs(z) < NEAR) return false;
		List<Double> numbers = new ArrayList<>();
		Matcher found = NUMBER.matcher(message);
		while (found.find()) numbers.add(Double.parseDouble(found.group()));
		for (int i = 0; i < numbers.size(); i++) {
			if (Math.abs(numbers.get(i) - x) > NEAR) continue;
			for (int j = i + 1; j < numbers.size(); j++) {
				if (Math.abs(numbers.get(j) - z) <= NEAR) return true;
			}
		}
		return false;
	}
}
