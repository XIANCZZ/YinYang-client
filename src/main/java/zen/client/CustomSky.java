package zen.client;

import com.mojang.blaze3d.buffers.GpuBuffer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/** Paints a sky of our own over the game's, before any land is drawn on top of it. */
public final class CustomSky {
	static final String[] NAMES = {"Galaxy", "Aurora", "Sunset", "Candy", "Yin Yang"};
	private static GpuBuffer buffer;
	private static boolean failed;
	private static boolean drawn;

	private CustomSky() {
	}

	public static boolean drawn() {
		return drawn && !failed;
	}

	/** Adds the sky to this frame's drawing, straight after the game's own. Overworld only. */
	public static void add(FrameGraphBuilder builder, Camera camera, DefaultFramebufferSet targets) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (failed || !ZenConfig.isOn(Feature.CUSTOM_SKY) || client.world == null
				|| client.world.getRegistryKey() != World.OVERWORLD
				|| camera.getSubmersionType() != CameraSubmersionType.NONE) return;
		try {
			PostEffectProcessor sky = client.getShaderLoader().loadPostEffect(
					Identifier.of("zen", "custom_sky"), DefaultFramebufferSet.MAIN_ONLY);
			if (sky == null) return;
			float time = System.currentTimeMillis() % 1_000_000L / 1000.0F;
			buffer = Uniforms.write(sky, "CustomSky", buffer, CameraBlur.inverse(), time, ZenConfig.skyStyle());
			Framebuffer main = client.getFramebuffer();
			sky.render(builder, main.textureWidth, main.textureHeight, targets);
			drawn = true;
		} catch (RuntimeException e) {
			failed = true;
			System.out.println("[Zen] Custom sky not supported here: " + e);
		}
	}
}
