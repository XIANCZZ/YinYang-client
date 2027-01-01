package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.client.render.Frustum;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

/**
 * Combat hitboxes and chunk borders, drawn in the world. Both are hidden by walls like anything
 * else. The boxes can be drawn larger, which changes only the picture.
 */
public final class Outlines {
	private static final double VIEW_DISTANCE = 48.0;
	private static final int IN_REACH = 0xFFFF9F2E;
	private static final int ON_TARGET = 0xFFFF3347;

	/** The box colours to pick from. The second stands for the accent colour. */
	public static final int[] COLORS = {0xFFFFFFFF, 0, 0xFF5EEAA8, 0xFFFFE066, 0xFF4FE3FF, 0xFFFF7AC8, 0xFF111111};
	private static final int EYE_LINE = 0xFFFF2A2A;
	private static final int LOOK_RAY = 0xFF2F5BFF;
	private static final int HURT = 0xFFB04DFF;

	private static boolean announced;

	private Outlines() {
	}

	/** Called once a frame while the game collects its own debug shapes. */
	public static void render(Frustum frustum, float tickProgress) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || client.player == null || client.options.hudHidden) return;
		boolean hitboxes = ZenConfig.isOn(Feature.HITBOXES);
		boolean borders = ZenConfig.isOn(Feature.CHUNK_BORDERS);
		if (!hitboxes && !borders && !Cosmetics.anyWorn() && !Effects.active() && !ZenConfig.isOn(Feature.LOOT_BEAMS)) return;
		// Hand the shapes to the world renderer, so they are drawn in this same frame.
		try (var scope = client.worldRenderer.startDrawingGizmos()) {
			if (hitboxes) hitboxes(client, frustum, tickProgress);
			if (borders) chunkBorders(client.player);
			Cosmetics.render(client, tickProgress);
			LootBeams.render(client, tickProgress, (a, b, c, d, color) -> {
				GizmoDrawing.quad(a, b, c, d, DrawStyle.filled(color));
				GizmoDrawing.quad(d, c, b, a, DrawStyle.filled(color));
			});
		}
	}

	/** {@link #COLORS} with the accent filled in. */
	public static int[] colors() {
		int[] colors = COLORS.clone();
		colors[1] = Ui.accent();
		return colors;
	}

	private static void hitboxes(MinecraftClient client, Frustum frustum, float tickProgress) {
		PlayerEntity player = client.player;
		int targets = ZenConfig.hitboxTargets();
		float width = (float) ZenConfig.hitboxWidth();
		int normal = colors()[ZenConfig.hitboxColor()];
		double grow = ZenConfig.hitboxSize() - 1.0;
		double reach = player.getEntityInteractionRange();
		Vec3d eye = player.getEyePos();

		for (Entity entity : client.world.getEntities()) {
			// Never your own box, and nothing the game is hiding from you.
			if (entity == player || entity.isInvisible() || entity.isSpectator()) continue;
			if (targets == 0 && !(entity instanceof PlayerEntity)) continue;
			if (targets == 1 && !(entity instanceof LivingEntity)) continue;
			if (entity.squaredDistanceTo(player) > VIEW_DISTANCE * VIEW_DISTANCE) continue;

			// Follow the model between ticks, so the box does not stutter.
			Vec3d smooth = entity.getLerpedPos(tickProgress);
			Box box = entity.getBoundingBox()
					.offset(smooth.x - entity.getX(), smooth.y - entity.getY(), smooth.z - entity.getZ());
			if (!frustum.isVisible(box)) continue;

			// The size setting only changes the picture: reach and hits use the game's own box.
			Box drawn = grow > 0.001
					? box.expand(box.getLengthX() * grow / 2, box.getLengthY() * grow / 2, box.getLengthZ() * grow / 2)
					: box;

			int color = normal;
			if (entity instanceof LivingEntity living) {
				if (ZenConfig.isOn(Feature.HITBOX_HURT) && living.hurtTime > 0) {
					color = HURT;
				} else if (ZenConfig.isOn(Feature.HITBOX_TARGET)
						&& entity.getBoundingBox().squaredMagnitude(eye) <= reach * reach) {
					color = entity == client.targetedEntity ? ON_TARGET : IN_REACH;
				}
				double eyeHeight = box.minY + entity.getStandingEyeHeight();
				if (ZenConfig.isOn(Feature.HITBOX_EYE)) {
					GizmoDrawing.box(new Box(drawn.minX, eyeHeight - 0.01, drawn.minZ, drawn.maxX, eyeHeight + 0.01, drawn.maxZ),
							DrawStyle.stroked(EYE_LINE, width));
				}
				if (ZenConfig.isOn(Feature.HITBOX_LOOK)) {
					Vec3d from = new Vec3d(smooth.x, eyeHeight, smooth.z);
					GizmoDrawing.arrow(from, from.add(entity.getRotationVec(tickProgress).multiply(2.0)), LOOK_RAY, width);
				}
			}
			GizmoDrawing.box(drawn, DrawStyle.stroked(color, width));
			if (!announced) {
				announced = true;
				System.out.println("[Zen] Hitboxes drawing");
			}
		}
	}

	private static void chunkBorders(PlayerEntity player) {
		int left = player.getBlockX() >> 4 << 4;
		int top = player.getBlockZ() >> 4 << 4;
		int base = (player.getBlockY() >> 3 << 3) - 16;

		for (int step = 0; step <= 16; step += 4) {
			int color = step == 0 || step == 16 ? 0xFFFF5566 : 0xB0FFE066;
			upright(left + step, top, base, color);
			upright(left + 16 - step, top + 16, base, color);
			upright(left, top + 16 - step, base, color);
			upright(left + 16, top + step, base, color);
		}
		for (int y = base; y <= base + 40; y += 8) {
			level(left, top, left + 16, top, y);
			level(left + 16, top, left + 16, top + 16, y);
			level(left + 16, top + 16, left, top + 16, y);
			level(left, top + 16, left, top, y);
		}
	}

	private static void upright(double x, double z, double base, int color) {
		GizmoDrawing.line(new Vec3d(x, base, z), new Vec3d(x, base + 40, z), color, 2.0F);
	}

	private static void level(double x1, double z1, double x2, double z2, double y) {
		GizmoDrawing.line(new Vec3d(x1, y, z1), new Vec3d(x2, y, z2), 0x90FFE066, 1.5F);
	}
}
