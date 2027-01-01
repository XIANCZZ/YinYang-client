package zen.client;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;

import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Real liquid glass. Just before the interface is drawn, the world behind it is copied and blurred;
 * each panel then samples that copy through a shader that frosts and bends it.
 *
 * <p>If the graphics driver cannot run the shaders, {@link #ready()} returns false and the flat
 * panels are used instead.
 */
public final class Glass {
	private static final int LEVELS = 3;

	private static RenderPipeline panelPipeline;
	private static RenderPipeline downPipeline;
	private static RenderPipeline upPipeline;
	private static Boolean supported;

	private static GpuSampler sampler;
	private static GpuTexture sharp;
	private static GpuTextureView sharpView;
	private static final GpuTexture[] blurred = new GpuTexture[LEVELS];
	private static final GpuTextureView[] blurredViews = new GpuTextureView[LEVELS];
	private static int width;
	private static int height;
	private static boolean wanted;

	private Glass() {
	}

	public static boolean ready() {
		if (!ZenConfig.isOn(Feature.LIQUID_GLASS)) return false;
		if (supported == null) supported = build();
		return supported;
	}

	private static boolean build() {
		try {
			panelPipeline = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
					.withLocation(Identifier.of("zen", "pipeline/liquid_glass"))
					.withVertexShader(Identifier.of("zen", "core/liquid_glass"))
					.withFragmentShader(Identifier.of("zen", "core/liquid_glass"))
					.withSampler("Sampler0")
					.withSampler("Sampler1")
					.withBlend(BlendFunction.TRANSLUCENT)
					.withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
					.build();
			downPipeline = screenPass("glass_down");
			upPipeline = screenPass("glass_up");

			GpuDevice device = RenderSystem.getDevice();
			boolean ok = device.precompilePipeline(panelPipeline).isValid()
					&& device.precompilePipeline(downPipeline).isValid()
					&& device.precompilePipeline(upPipeline).isValid();
			sampler = device.createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
					FilterMode.LINEAR, FilterMode.LINEAR, 1, OptionalDouble.empty());
			System.out.println("[Zen] Liquid glass " + (ok ? "ready" : "not supported here, using flat panels"));
			return ok;
		} catch (RuntimeException e) {
			System.out.println("[Zen] Liquid glass not supported here, using flat panels: " + e);
			return false;
		}
	}

	private static RenderPipeline screenPass(String fragment) {
		return RenderPipeline.builder()
				.withLocation(Identifier.of("zen", "pipeline/" + fragment))
				.withVertexShader(Identifier.of("zen", "core/glass_screen"))
				.withFragmentShader(Identifier.of("zen", "core/" + fragment))
				.withSampler("Sampler0")
				.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
				.withDepthWrite(false)
				.withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
				.build();
	}

	/** Queues one glass panel. The position is in the current drawing units, sizes in device pixels. */
	static void draw(DrawContext context, int px, int py, int pw, int ph, int radius, float devicePixels,
					 int tint, float alpha) {
		if (!allocate()) return;
		wanted = true;

		Matrix3x2f pose = new Matrix3x2f(context.getMatrices());
		// Room around the pane for its shadow.
		int margin = Math.max(6, Math.round(Math.min(ph * 0.35F, 14 * MinecraftClient.getInstance().getWindow().getScaleFactor() / devicePixels)));
		ScreenRect bounds = new ScreenRect(px - margin, py - margin, pw + 2 * margin, ph + 2 * margin).transformEachVertex(pose);
		context.state.addSimpleElement(new Panel(panelPipeline,
				TextureSetup.of(blurredViews[0], sampler, sharpView, sampler),
				pose, px - margin, py - margin, px + pw + margin, py + ph + margin,
				Math.round(pw * devicePixels / 2), Math.round(ph * devicePixels / 2),
				Math.round(radius * devicePixels), Math.round(margin * devicePixels), tint, alpha, null, bounds));
	}

	/** (Re)creates the backdrop textures when the window size changes. */
	private static boolean allocate() {
		Framebuffer frame = MinecraftClient.getInstance().getFramebuffer();
		int w = frame.textureWidth;
		int h = frame.textureHeight;
		if (w < 16 || h < 16) return false;
		if (sharp != null && w == width && h == height) return true;

		GpuDevice device = RenderSystem.getDevice();
		if (sharp != null) {
			sharpView.close();
			sharp.close();
			for (int i = 0; i < LEVELS; i++) {
				blurredViews[i].close();
				blurred[i].close();
			}
		}
		width = w;
		height = h;
		// Usage bits: 1 copy target, 4 readable by shaders, 8 render target.
		sharp = device.createTexture("zen glass backdrop", 1 | 4, TextureFormat.RGBA8, w, h, 1, 1);
		sharpView = device.createTextureView(sharp);
		for (int i = 0; i < LEVELS; i++) {
			blurred[i] = device.createTexture("zen glass blur " + i, 4 | 8, TextureFormat.RGBA8,
					w >> (i + 1), h >> (i + 1), 1, 1);
			blurredViews[i] = device.createTextureView(blurred[i]);
		}
		return true;
	}

	/** Called right before the interface is drawn, while the screen still holds only the world. */
	public static void capture() {
		Backdrop.paint();
		if (!wanted) return;
		wanted = false;
		Framebuffer frame = MinecraftClient.getInstance().getFramebuffer();
		if (frame.textureWidth != width || frame.textureHeight != height) return;

		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		encoder.copyTextureToTexture(frame.getColorAttachment(), sharp, 0, 0, 0, 0, 0, width, height);

		// Shrink three times, then grow back: a wide, smooth blur for very little work.
		pass(encoder, downPipeline, sharpView, blurredViews[0]);
		for (int i = 1; i < LEVELS; i++) pass(encoder, downPipeline, blurredViews[i - 1], blurredViews[i]);
		for (int i = LEVELS - 1; i > 0; i--) pass(encoder, upPipeline, blurredViews[i], blurredViews[i - 1]);
	}

	private static void pass(CommandEncoder encoder, RenderPipeline pipeline, GpuTextureView from, GpuTextureView to) {
		try (RenderPass pass = encoder.createRenderPass(() -> "zen glass blur", to, OptionalInt.empty())) {
			pass.setPipeline(pipeline);
			pass.bindTexture("Sampler0", from, sampler);
			pass.draw(0, 3);
		}
	}

	private record Panel(RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2f pose,
						 int x0, int y0, int x1, int y1, int halfWidth, int halfHeight, int radius, int margin,
						 int tint, float alpha, ScreenRect scissorArea, ScreenRect bounds)
			implements SimpleGuiElementRenderState {
		@Override
		public void setupVertices(VertexConsumer vertices) {
			int u = halfWidth + margin;
			int v = halfHeight + margin;
			corner(vertices, x0, y0, -u, -v);
			corner(vertices, x0, y1, -u, v);
			corner(vertices, x1, y1, u, v);
			corner(vertices, x1, y0, u, -v);
		}

		private void corner(VertexConsumer vertices, int x, int y, int u, int v) {
			vertices.vertex(pose, x, y).color(tint).texture(u, v)
					.overlay(halfWidth, halfHeight).light(radius, margin).normal(alpha, 0.0F, 0.0F);
		}
	}
}
