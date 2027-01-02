package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * The little noises the menu and the HUD editor make. The recordings are Velo Client's
 * (MIT, see assets/zen/licenses/velo-client.txt).
 */
final class UiSounds {
	private static final Map<String, SoundEvent> EVENTS = new HashMap<>();
	private static long lastSlider;

	private UiSounds() {
	}

	static void click() {
		play("click");
	}

	static void toggle(boolean on) {
		play(on ? "toggle_on" : "toggle_off");
	}

	static void tab() {
		play("tab");
	}

	static void back() {
		play("back");
	}

	/** A panel or page coming out. */
	static void expand() {
		play("expand");
	}

	static void collapse() {
		play("collapse");
	}

	static void menuOpen() {
		play("menu_open");
	}

	static void pickUp() {
		play("drag");
	}

	static void drop() {
		play("drop");
	}

	/** A tick while a slider moves, never faster than it can be heard. */
	static void slider() {
		long now = System.currentTimeMillis();
		if (now - lastSlider < 60) return;
		lastSlider = now;
		play("slider");
	}

	private static void play(String name) {
		double volume = ZenConfig.uiVolume();
		if (!ZenConfig.isOn(Feature.UI_SOUNDS) || volume <= 0.001) return;
		SoundEvent event = EVENTS.computeIfAbsent(name, key -> SoundEvent.of(Identifier.of("zen", "ui." + key)));
		MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(event, 1.0F, (float) (volume * 0.4)));
	}
}
