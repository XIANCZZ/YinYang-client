package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import net.minecraft.particle.ParticlesMode;

/** One tap settings for a laptop. They are the game's own options, so Video Settings can change them back. */
public final class Performance {
	static final String[] NAMES = {"Max FPS", "Balanced", "Pretty"};

	private Performance() {
	}

	public static void apply(int level) {
		MinecraftClient client = MinecraftClient.getInstance();
		GameOptions options = client.options;
		options.getViewDistance().setValue(level == 0 ? 6 : level == 1 ? 10 : 14);
		options.getSimulationDistance().setValue(level == 0 ? 5 : level == 1 ? 8 : 10);
		options.getParticles().setValue(level == 0 ? ParticlesMode.MINIMAL : level == 1 ? ParticlesMode.DECREASED : ParticlesMode.ALL);
		options.getCloudRenderMode().setValue(level == 0 ? CloudRenderMode.OFF : level == 1 ? CloudRenderMode.FAST : CloudRenderMode.FANCY);
		options.getEntityShadows().setValue(level != 0);
		options.getBiomeBlendRadius().setValue(level == 0 ? 0 : 2);
		options.getEntityDistanceScaling().setValue(level == 0 ? 0.75 : 1.0);
		if (level == 0) {
			options.getEnableVsync().setValue(false);
			options.getMaxFps().setValue(260);
		}
		ZenConfig.set(Feature.LIQUID_GLASS, level != 0);
		for (Feature saver : new Feature[]{Feature.MENU_FPS, Feature.BACKGROUND_FPS, Feature.FAR_CLUTTER, Feature.PARTICLE_LIMIT}) {
			ZenConfig.set(saver, level == 0);
		}
		if (level == 0) ZenConfig.set(Feature.MOTION_BLUR, false);
		ZenConfig.save();
		options.write();
		ZenHud.notice(NAMES[level] + " applied");
	}
}
