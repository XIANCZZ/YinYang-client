package zen.client;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Zen's animated menu background. A screen asks for it while it draws, and it is painted straight
 * onto the screen just before the interface, so the glass panels can bend and blur it.
 */
public final class Backdrop {
	public static final String[] NAMES = {"Aurora", "Sunset", "Vanilla", "Colour", "None", "Nebula", "Waves", "Synthwave", "Sakura", "Scenery", "Yin Yang"};
	static final int SCENERY = 9;
	private static final int SIZE = 80; // five vec4
	private static final int SCENE_SIZE = 48; // three vec4
	private static final int PLAIN = 0xFF0A0B0F;

	private static RenderPipeline pipeline;
	private static GpuBuffer uniforms;
	private static RenderPipeline scenePipeline;
	private static GpuBuffer sceneUniforms;
	private static GpuSampler sampler;
	private static Boolean supported;
	private static final long STARTED = System.nanoTime();

	private static boolean wanted;
	private static float logoHeight;
	private static float logoRadius;
	private static float mouseX;
	private static float mouseY;

	private Backdrop() {
	}

	/** True when Zen's background is chosen and the graphics driver can draw it. */
	public static boolean ready() {
		if (ZenConfig.background() == 2) return false;
		if (supported == null) supported = build();
		return supported;
	}

	private static boolean build() {
		try {
			pipeline = RenderPipeline.builder()
					.withLocation(Identifier.of("zen", "pipeline/backdrop"))
					.withVertexShader(Identifier.of("zen", "core/glass_screen"))
					.withFragmentShader(Identifier.of("zen", "core/backdrop"))
					.withUniform("ZenBackdrop", UniformType.UNIFORM_BUFFER)
					.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
					.withDepthWrite(false)
					.withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
					.build();
			GpuDevice device = RenderSystem.getDevice();
			boolean ok = device.precompilePipeline(pipeline).isValid();
			// Usage bits: 8 copy target, 128 uniform block.
			uniforms = device.createBuffer(() -> "zen backdrop", 8 | 128, SIZE);
			scenePipeline = RenderPipeline.builder()
					.withLocation(Identifier.of("zen", "pipeline/scene"))
					.withVertexShader(Identifier.of("zen", "core/glass_screen"))
					.withFragmentShader(Identifier.of("zen", "core/scene"))
					.withUniform("ZenScene", UniformType.UNIFORM_BUFFER)
					.withSampler("SceneA")
					.withSampler("SceneB")
					.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
					.withDepthWrite(false)
					.withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
					.build();
			ok &= device.precompilePipeline(scenePipeline).isValid();
			sceneUniforms = device.createBuffer(() -> "zen scene", 8 | 128, SCENE_SIZE);
			sampler = device.createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
					FilterMode.LINEAR, FilterMode.LINEAR, 1, OptionalDouble.empty());
			System.out.println("[Zen] Menu background " + (ok ? "ready" : "not supported here, using the panorama"));
			return ok;
		} catch (RuntimeException e) {
			System.out.println("[Zen] Menu background not supported here, using the panorama: " + e);
			return false;
		}
	}

	/**
	 * Asks for the background this frame. Returns false when the normal panorama should be drawn.
	 * The logo circle is centred horizontally; its position and size are in GUI pixels, 0 hides it.
	 */
	public static boolean request(double logoCenterY, double logoSize, int mouseAtX, int mouseAtY) {
		if (!ready()) return false;
		MinecraftClient client = MinecraftClient.getInstance();
		int width = Math.max(1, client.getWindow().getScaledWidth());
		int height = Math.max(1, client.getWindow().getScaledHeight());
		wanted = true;

		logoHeight = (float) (1.0 - logoCenterY / height);
		logoRadius = (float) (logoSize * client.getWindow().getScaleFactor());
		mouseX = Math.clamp(mouseAtX * 2.0F / width - 1.0F, -1.0F, 1.0F);
		mouseY = Math.clamp(1.0F - mouseAtY * 2.0F / height, -1.0F, 1.0F);
		return true;
	}

	/**
	 * Puts the chosen background on screen. Returns false when the normal panorama should be drawn.
	 */
	public static boolean draw(DrawContext context, double logoCenterY, double logoSize, int mouseAtX, int mouseAtY) {
		if (request(logoCenterY, logoSize, mouseAtX, mouseAtY)) return true;
		if (ZenConfig.background() < 3) return false;
		// Drivers without the shader still get the flat colour.
		context.fill(0, 0, context.getScaledWindowWidth(), context.getScaledWindowHeight(), flat());
		return true;
	}

	private static int flat() {
		return ZenConfig.background() == 3 ? ZenConfig.BACKGROUND_COLORS[ZenConfig.backgroundColorIndex()] : PLAIN;
	}

	/** Called right before the interface is drawn. */
	static void paint() {
		if (!wanted) return;
		wanted = false;
		Framebuffer frame = MinecraftClient.getInstance().getFramebuffer();
		if (ZenConfig.background() == SCENERY && paintScene(frame)) return;

		ByteBuffer data = ByteBuffer.allocateDirect(SIZE).order(ByteOrder.nativeOrder());
		data.putFloat(frame.textureWidth).putFloat(frame.textureHeight)
				.putFloat((System.nanoTime() - STARTED) / 1.0e9F).putFloat(ZenConfig.background());
		data.putFloat(mouseX).putFloat(mouseY).putFloat(logoHeight).putFloat(logoRadius);
		put(data, Ui.accent());
		put(data, Ui.accentDeep());
		put(data, flat());
		data.flip();

		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		encoder.writeToBuffer(uniforms.slice(0, SIZE), data);
		try (RenderPass pass = encoder.createRenderPass(() -> "zen backdrop", frame.getColorAttachmentView(), OptionalInt.empty())) {
			pass.setPipeline(pipeline);
			pass.setUniform("ZenBackdrop", uniforms);
			pass.draw(0, 3);
		}
	}

	private static boolean paintScene(Framebuffer frame) {
		Scenery.Frame scene = Scenery.current();
		if (scene == null) return false;
		ByteBuffer data = ByteBuffer.allocateDirect(SCENE_SIZE).order(ByteOrder.nativeOrder());
		data.putFloat(frame.textureWidth).putFloat(frame.textureHeight).putFloat(scene.fade()).putFloat(0);
		data.putFloat(mouseX).putFloat(mouseY).putFloat(scene.zoomFrom()).putFloat(scene.zoomTo());
		data.putFloat(scene.from().aspect()).putFloat(scene.to().aspect()).putFloat(0).putFloat(0);
		data.flip();

		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		encoder.writeToBuffer(sceneUniforms.slice(0, SCENE_SIZE), data);
		try (RenderPass pass = encoder.createRenderPass(() -> "zen scene", frame.getColorAttachmentView(), OptionalInt.empty())) {
			pass.setPipeline(scenePipeline);
			pass.setUniform("ZenScene", sceneUniforms);
			pass.bindTexture("SceneA", scene.from().view(), sampler);
			pass.bindTexture("SceneB", scene.to().view(), sampler);
			pass.draw(0, 3);
		}
		return true;
	}

	private static void put(ByteBuffer data, int color) {
		data.putFloat((color >> 16 & 0xFF) / 255.0F).putFloat((color >> 8 & 0xFF) / 255.0F)
				.putFloat((color & 0xFF) / 255.0F).putFloat(1.0F);
	}
}
