package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.util.ObjectAllocator;
import net.minecraft.util.Identifier;

/** Blends each frame of the world with the one before it. The HUD stays sharp. */
public final class MotionBlur {
	private static boolean announced;
	private static boolean failed;

	private MotionBlur() {
	}

	/** Called after the world and hand are drawn, before the HUD. */
	public static void render(ObjectAllocator allocator) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (failed || !ZenConfig.isOn(Feature.MOTION_BLUR) || client.world == null) return;
		// The camera style is drawn earlier, by CameraBlur.
		if (ZenConfig.blurStyle() == 0 && CameraBlur.usable()) return;
		try {
			// One file per strength, so nothing has to be changed while the game runs.
			PostEffectProcessor blur = client.getShaderLoader().loadPostEffect(
					Identifier.of("zen", "motion_blur_" + ZenConfig.blurStrength()), DefaultFramebufferSet.MAIN_ONLY);
			if (blur == null) return;
			blur.render(client.getFramebuffer(), allocator);
			if (!announced) {
				announced = true;
				System.out.println("[Zen] Motion blur drawing");
			}
		} catch (RuntimeException e) {
			// Some phone graphics drivers cannot run it; better no blur than a crash.
			failed = true;
			System.out.println("[Zen] Motion blur not supported here: " + e);
		}
	}
}
