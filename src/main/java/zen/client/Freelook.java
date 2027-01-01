package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;

/** Look around without turning your character: from behind, from the front or through your eyes. */
public final class Freelook {
	private static boolean active;
	private static boolean latched;
	private static boolean firstPerson;
	private static float yaw;
	private static float pitch;
	private static Perspective previous;

	private Freelook() {
	}

	public static boolean active() {
		return active;
	}

	public static boolean firstPerson() {
		return firstPerson;
	}

	public static float yaw() {
		return yaw;
	}

	public static float pitch() {
		return pitch;
	}

	public static void turn(double cursorDeltaX, double cursorDeltaY) {
		yaw += (float) cursorDeltaX * 0.15F;
		pitch = Math.clamp(pitch + (float) cursorDeltaY * 0.15F, -90.0F, 90.0F);
	}

	static void tick(MinecraftClient client, boolean keyHeld, boolean keyPressed) {
		boolean usable = ZenConfig.isOn(Feature.FREELOOK) && client.player != null;
		if (!usable) latched = false;
		else if (keyPressed) latched = !latched;
		boolean asked = ZenConfig.freelookToggle() ? latched : keyHeld;
		boolean wanted = asked && usable && client.currentScreen == null;
		if (wanted == active) return;

		if (wanted) {
			previous = client.options.getPerspective();
			int camera = ZenConfig.freelookCamera();
			firstPerson = camera == 2;
			// The front view is the normal third person camera, swung half way round.
			yaw = client.player.getYaw() + (camera == 1 ? 180.0F : 0.0F);
			pitch = client.player.getPitch();
			client.options.setPerspective(firstPerson ? Perspective.FIRST_PERSON : Perspective.THIRD_PERSON_BACK);
		} else {
			client.options.setPerspective(previous);
		}
		active = wanted;
	}
}
