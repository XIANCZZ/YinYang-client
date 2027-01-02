package zen.client;

import com.mojang.blaze3d.buffers.GpuBuffer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.util.ObjectAllocator;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/**
 * Smears each pixel along the way it moved since the last frame, worked out from how the camera
 * moved and how far away the pixel is. Runs before the hand and HUD, so both stay sharp.
 */
public final class CameraBlur {
	private static final Matrix4f now = new Matrix4f();
	private static final Matrix4f before = new Matrix4f();
	private static Vec3d eyeNow = Vec3d.ZERO;
	private static Vec3d eyeBefore = Vec3d.ZERO;
	private static GpuBuffer buffer;
	private static long lastFrame;
	private static boolean ready;
	private static boolean failed;
	private static boolean drawn;

	private CameraBlur() {
	}

	/** False once the graphics driver has refused it, so the trail style can take over. */
	public static boolean usable() {
		return !failed;
	}

	public static boolean drawn() {
		return drawn;
	}

	/** Turns a spot on screen back into a direction in the world, for this frame. */
	static Matrix4f inverse() {
		return new Matrix4f(now).invert();
	}

	/** Notes where the camera is this frame. */
	public static void capture(Matrix4fc view, Matrix4fc projection, Vec3d eye) {
		long time = System.nanoTime();
		// After a pause or a menu the last frame is too old to blur from.
		ready = time - lastFrame < 250_000_000L;
		lastFrame = time;
		before.set(now);
		eyeBefore = eyeNow;
		now.set(projection).mul(view);
		eyeNow = eye;
	}

	/** Called once the world is drawn. */
	public static void render(ObjectAllocator allocator) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (failed || !ready || client.world == null || !ZenConfig.isOn(Feature.MOTION_BLUR) || ZenConfig.blurStyle() != 0) return;
		Vec3d moved = eyeNow.subtract(eyeBefore);
		if (moved.lengthSquared() > 64) return; // a teleport
		try {
			PostEffectProcessor blur = client.getShaderLoader().loadPostEffect(
					Identifier.of("zen", "camera_blur"), DefaultFramebufferSet.MAIN_ONLY);
			if (blur == null) return;
			// From a pixel on screen now to where that spot was on screen last frame.
			Matrix4f reproject = new Matrix4f(before)
					.translate((float) moved.x, (float) moved.y, (float) moved.z)
					.mul(new Matrix4f(now).invert());
			buffer = Uniforms.write(blur, "CameraBlur", buffer, reproject, (ZenConfig.blurStrength() + 1) * 0.25F, 0);
			blur.render(client.getFramebuffer(), allocator);
			drawn = true;
		} catch (RuntimeException e) {
			failed = true;
			System.out.println("[Zen] Camera blur not supported here: " + e);
		}
	}
}
