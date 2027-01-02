package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Puts your cosmetics on your own player as part of the model, so the world's light falls on them,
 * walls hide them and the cape is a sharp picture.
 */
final class CosmeticsLayer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
	/** The player model is drawn this much under full size, around a point this high. */
	private static final double MODEL_SCALE = 0.9375;
	private static final double MODEL_TOP = 1.501;
	private static final Identifier WHITE = Identifier.of("zen", "cosmetics/white");
	private static boolean whiteReady;

	/** One four cornered piece in model space. */
	private record Quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, float u0, float v0, float u1, float v1, int color) {
	}

	CosmeticsLayer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
		super(context);
	}

	private static Identifier white() {
		if (!whiteReady) {
			NativeImage image = new NativeImage(2, 2, false);
			for (int i = 0; i < 4; i++) image.setColorArgb(i % 2, i / 2, 0xFFFFFFFF);
			NativeImageBackedTexture texture = new NativeImageBackedTexture(() -> "zen white", image);
			MinecraftClient.getInstance().getTextureManager().registerTexture(WHITE, texture);
			texture.upload();
			whiteReady = true;
		}
		return WHITE;
	}

	@Override
	public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state,
					   float limbAngle, float limbDistance) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientPlayerEntity player = client.player;
		if (player == null || state.id != player.getId() || !Cosmetics.anyWorn() || player.isInvisible()
				|| player.isSpectator()) return;
		if (state.pose != EntityPose.STANDING && state.pose != EntityPose.CROUCHING) return;

		float tick = client.getRenderTickCounter().getTickProgress(false);
		boolean sneaking = state.pose == EntityPose.CROUCHING;
		Vec3d feet = player.getLerpedPos(tick);
		double bodyYaw = Math.toRadians(MathHelper.lerpAngleDegrees(tick, player.lastBodyYaw, player.bodyYaw));
		// The model itself is already drawn a little lower while you sneak.
		Vec3d origin = feet.add(0, sneaking ? -0.125 : 0, 0);
		Vec3d right = new Vec3d(-Math.cos(bodyYaw), 0, -Math.sin(bodyYaw));
		Vec3d behind = new Vec3d(Math.sin(bodyYaw), 0, -Math.cos(bodyYaw));

		List<Quad> solid = new ArrayList<>();
		List<Quad> sheer = new ArrayList<>();
		List<Quad> glow = new ArrayList<>();
		List<Quad> cape = new ArrayList<>();
		Cosmetics.Surface lit = (a, b, c, d, color) -> {
			Quad quad = new Quad(model(a, origin, right, behind), model(b, origin, right, behind),
					model(c, origin, right, behind), model(d, origin, right, behind), 0, 0, 1, 1, Cosmetics.shade(a, b, c, d, color));
			((color >>> 24) < 250 ? sheer : solid).add(quad);
		};
		Cosmetics.Surface bright = (a, b, c, d, color) -> glow.add(new Quad(model(a, origin, right, behind),
				model(b, origin, right, behind), model(c, origin, right, behind), model(d, origin, right, behind), 0, 0, 1, 1, color));
		Cosmetics.CapeMesh cloth = (a, b, c, d, u0, v0, u1, v1, shade) -> cape.add(new Quad(model(a, origin, right, behind),
				model(b, origin, right, behind), model(c, origin, right, behind), model(d, origin, right, behind),
				u0, v0, u1, v1, shade));

		Cosmetics.Frame body = new Cosmetics.Frame(feet.add(0, sneaking ? -0.22 : 0, 0), bodyYaw, 0, 0);
		Cosmetics.Frame head = new Cosmetics.Frame(feet.add(0, sneaking ? -0.30 : 0, 0),
				bodyYaw + Math.toRadians(state.relativeHeadYaw), Math.toRadians(state.pitch), 1.42);

		boolean elytra = player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
		double back = player.getEquippedStack(EquipmentSlot.CHEST).isEmpty() ? 0.16 : 0.22;
		if (!elytra) {
			if (ZenConfig.isOn(Feature.CAPE)) Cosmetics.cape(cloth, body, sneaking, back, ZenClient.speed, Cosmetics.now(), false, 0);
			if (ZenConfig.isOn(Feature.WINGS)) {
				int style = ZenConfig.wingStyle();
				Cosmetics.wings(Cosmetics.wingGlows(style) ? bright : lit, body, style, ZenClient.speed, Cosmetics.now());
			}
		}
		if (ZenConfig.isOn(Feature.HAT)) Cosmetics.hat(lit, head, ZenConfig.hatStyle());
		if (ZenConfig.isOn(Feature.HALO)) Cosmetics.halo(bright, head, ZenConfig.haloStyle(), Cosmetics.haloHeight());
		if (ZenConfig.isOn(Feature.FACE)) Cosmetics.face(lit, head, ZenConfig.faceStyle());
		if (ZenConfig.isOn(Feature.PET)) Cosmetics.pet(lit, body, ZenConfig.petStyle());

		// The game lights the back of a piece as if it faced the other way, which would turn half of them dark. Solid
		// pieces are therefore drawn both ways round on a layer that only shows fronts.
		submit(matrices, queue, RenderLayers.entityCutout(white()), solid, light, false);
		submit(matrices, queue, RenderLayers.entityTranslucent(white()), sheer, light, true);
		submit(matrices, queue, RenderLayers.entityTranslucent(white()), glow, LightmapTextureManager.MAX_LIGHT_COORDINATE, true);
		if (!cape.isEmpty()) {
			submit(matrices, queue, RenderLayers.entityCutout(CapeArt.worn(ZenConfig.capeStyle())), cape, light, false);
		}
	}

	/** A place in the world as the player model measures it. */
	private static Vector3f model(Vec3d point, Vec3d origin, Vec3d right, Vec3d behind) {
		Vec3d from = point.subtract(origin);
		return new Vector3f((float) (-from.dotProduct(right) / MODEL_SCALE), (float) (MODEL_TOP - from.y / MODEL_SCALE),
				(float) (from.dotProduct(behind) / MODEL_SCALE));
	}

	/** {@code turn} draws each piece once, facing the camera; otherwise both ways round. */
	private static void submit(MatrixStack matrices, OrderedRenderCommandQueue queue, RenderLayer layer, List<Quad> quads,
							   int light, boolean turn) {
		if (quads.isEmpty()) return;
		queue.submitCustom(matrices, layer, (entry, consumer) -> {
			for (Quad quad : quads) {
				if (!turn || facesCamera(entry, quad)) {
					vertex(consumer, entry, quad.a(), quad.u0(), quad.v0(), quad.color(), light);
					vertex(consumer, entry, quad.b(), quad.u1(), quad.v0(), quad.color(), light);
					vertex(consumer, entry, quad.c(), quad.u1(), quad.v1(), quad.color(), light);
					vertex(consumer, entry, quad.d(), quad.u0(), quad.v1(), quad.color(), light);
				}
				if (!turn || !facesCamera(entry, quad)) {
					vertex(consumer, entry, quad.d(), quad.u0(), quad.v1(), quad.color(), light);
					vertex(consumer, entry, quad.c(), quad.u1(), quad.v1(), quad.color(), light);
					vertex(consumer, entry, quad.b(), quad.u1(), quad.v0(), quad.color(), light);
					vertex(consumer, entry, quad.a(), quad.u0(), quad.v0(), quad.color(), light);
				}
			}
		});
	}

	/** Positions here are measured from the camera, so the way a piece winds shows which side it turns to us. */
	private static boolean facesCamera(MatrixStack.Entry entry, Quad quad) {
		Vector3f a = entry.getPositionMatrix().transformPosition(quad.a(), new Vector3f());
		Vector3f b = entry.getPositionMatrix().transformPosition(quad.b(), new Vector3f());
		Vector3f c = entry.getPositionMatrix().transformPosition(quad.c(), new Vector3f());
		Vector3f d = entry.getPositionMatrix().transformPosition(quad.d(), new Vector3f());
		return new Vector3f(c).sub(a).cross(new Vector3f(d).sub(b)).dot(a) < 0;
	}

	private static void vertex(VertexConsumer consumer, MatrixStack.Entry entry, Vector3f at, float u, float v, int color,
							   int light) {
		// Facing up for the game's own shading; each piece's shade is already in its colour.
		consumer.vertex(entry, at.x, at.y, at.z).color(color).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(light)
				.normal(entry, 0.0F, -1.0F, 0.0F);
	}
}
