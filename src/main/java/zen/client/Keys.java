package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Changing Zen's keys from inside the menu, and your own key for any module. */
final class Keys {
	record Own(String label, KeyBinding binding) {
	}

	/** Module keys that were already down last tick, so holding one switches only once. */
	private static final Set<Feature> held = new HashSet<>();

	private Keys() {
	}

	/** The keys Zen registers with the game, which also show in its Controls screen. */
	static List<Own> own() {
		return List.of(new Own("Open YinYang menu", ZenClient.menuKey), new Own("Zoom", ZenClient.zoomKey),
				new Own("Freelook", ZenClient.freelookKey), new Own("Toggle sprint", ZenClient.sprintToggleKey),
				new Own("Toggle sneak", ZenClient.sneakToggleKey), new Own("Waypoints", ZenClient.waypointKey),
				new Own("Emotes", ZenClient.emoteKey),
				new Own("Hide YinYang HUD", ZenClient.hudKey),
				new Own("Copy coords", ZenClient.copyKey));
	}

	/** The game key that belongs to a module, or null. */
	static KeyBinding of(Feature feature) {
		return switch (feature) {
			case ZOOM -> ZenClient.zoomKey;
			case FREELOOK -> ZenClient.freelookKey;
			case TOGGLE_SPRINT -> ZenClient.sprintToggleKey;
			case TOGGLE_SNEAK -> ZenClient.sneakToggleKey;
			case WAYPOINTS -> ZenClient.waypointKey;
			case EMOTES -> ZenClient.emoteKey;
			case COPY_COORDS -> ZenClient.copyKey;
			default -> null;
		};
	}

	static String name(KeyBinding binding) {
		return binding.isUnbound() ? "None" : binding.getBoundKeyLocalizedText().getString();
	}

	static String name(int code) {
		return code < 0 ? "None" : InputUtil.Type.KEYSYM.createFromCode(code).getLocalizedText().getString();
	}

	/** Short name of the key that works this module, or null when it has none. */
	static String label(Feature feature) {
		KeyBinding binding = of(feature);
		if (binding != null) return binding.isUnbound() ? null : name(binding);
		int code = ZenConfig.bind(feature);
		return code < 0 ? null : name(code);
	}

	/** Gives a game key a new key; -1 clears it. */
	static void set(KeyBinding binding, int code) {
		binding.setBoundKey(code < 0 ? InputUtil.UNKNOWN_KEY : InputUtil.Type.KEYSYM.createFromCode(code));
		KeyBinding.updateKeysByCode();
		MinecraftClient.getInstance().options.write();
	}

	/** Switches modules whose own key was just pressed, while no screen is open. */
	static void tick(MinecraftClient client) {
		for (Feature feature : Feature.values()) {
			int code = ZenConfig.bind(feature);
			if (code < 0 || !InputUtil.isKeyPressed(client.getWindow(), code)) {
				held.remove(feature);
				continue;
			}
			if (!held.add(feature) || client.currentScreen != null || client.player == null || of(feature) != null) continue;
			ZenConfig.toggle(feature);
			ZenHud.notice(feature.label + (ZenConfig.isOn(feature) ? " on" : " off"));
		}
	}
}
