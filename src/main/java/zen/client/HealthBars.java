package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Health over the heads of nearby mobs and players that you can actually see. */
final class HealthBars {
	private static final double RANGE = 24.0;
	private static final int MOST = 16;
	private static final Identifier EMPTY = Identifier.ofVanilla("hud/heart/container");
	private static final Identifier FULL = Identifier.ofVanilla("hud/heart/full");
	private static final Identifier HALF = Identifier.ofVanilla("hud/heart/half");
	private static final Identifier GOLD = Identifier.ofVanilla("hud/heart/absorbing_full");
	/** Half the length of the bar. */
	private static final double HALF_BAR = 24;

	/** What a bar is showing, which trails a moment behind the real health. */
	private static final class Shown {
		double health = -1;
		double trail;
		long hurtAt;
		long seenAt;
	}

	private static final Map<Integer, Shown> shown = new HashMap<>();
	private static long lastFrame;

	private HealthBars() {
	}

	static void render(DrawContext context, float tickProgress) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!ZenConfig.isOn(Feature.HEALTH_BARS) || client.world == null || client.player == null) return;
		PlayerEntity player = client.player;

		List<LivingEntity> near = new ArrayList<>();
		for (Entity entity : client.world.getEntities()) {
			if (!(entity instanceof LivingEntity living) || entity == player || !living.isAlive()) continue;
			if (entity.isInvisible() || entity.isSpectator() || entity instanceof ArmorStandEntity) continue;
			if (ZenConfig.healthTargets() == 0 && !(entity instanceof PlayerEntity)) continue;
			if (ZenConfig.healthOnlyHurt() && living.getHealth() >= living.getMaxHealth()) continue;
			if (entity.squaredDistanceTo(player) > RANGE * RANGE) continue;
			near.add(living);
		}
		near.sort(Comparator.comparingDouble((LivingEntity living) -> living.squaredDistanceTo(player)));

		long now = System.currentTimeMillis();
		double seconds = Math.min(0.1, (now - lastFrame) / 1000.0);
		lastFrame = now;
		shown.values().removeIf(state -> now - state.seenAt > 4000);

		Projection view = Projection.of(context);
		int drawn = 0;
		// Walls hide health the same way they hide the mob. Only those you can see take a place.
		List<LivingEntity> seen = new ArrayList<>();
		for (LivingEntity living : near) {
			if (seen.size() >= MOST) break;
			if (player.canSee(living) || player.canSee(living, RaycastContext.ShapeType.VISUAL,
					RaycastContext.FluidHandling.NONE, living.getBodyY(0.5))) seen.add(living);
		}
		// Nearest last, so it ends up on top.
		for (int i = seen.size() - 1; i >= 0; i--) {
			LivingEntity living = seen.get(i);
			Vec3d at = living.getLerpedPos(tickProgress);
			boolean named = living instanceof PlayerEntity || living.hasCustomName();
			double above = living.getHeight() + (named ? 0.75 : 0.3);
			Projection.Point point = view.project(at.x, at.y + above, at.z);
			if (point == null || ZenHud.overSelf(point.x(), point.y(), view.width(), view.height())) continue;

			Shown state = shown.computeIfAbsent(living.getId(), id -> new Shown());
			double health = living.getHealth() + living.getAbsorptionAmount();
			if (state.health < 0) {
				state.health = health;
				state.trail = health;
			}
			if (health < state.health - 0.01) state.hurtAt = now;
			state.health = health;
			// The pale part waits a moment, then drains down to the real value.
			if (state.trail < health) state.trail = health;
			else if (now - state.hurtAt > 350) state.trail = Math.max(health, state.trail - seconds * Math.max(6, (state.trail - health) * 4));
			state.seenAt = now;

			float scale = (float) (Math.clamp(7.0 / point.depth(), 0.5, 1.0) * ZenConfig.healthSize());
			Matrix3x2fStack matrices = context.getMatrices();
			matrices.pushMatrix();
			matrices.translate((float) point.x(), (float) point.y());
			matrices.scale(scale, scale);
			String name = named && ZenConfig.healthName() ? living.getName().getString() : null;
			double top = draw(context, living.getHealth(), living.getAbsorptionAmount(), living.getMaxHealth(), state.trail, name);
			int popped = Combat.pops(living);
			if (popped > 0) {
				String text = "-" + popped + " totem" + (popped == 1 ? "" : "s");
				double width = Ui.width(text, true, 0.8F) + 10;
				Ui.rrect(context, -width / 2, top - 12, width, 11, 5.5, Ui.withAlpha(0x3A2A06, 0.85F));
				Ui.drawCentered(context, text, 0, top - 10, Ui.WARN, true, 0.8F);
			}
			matrices.popMatrix();
			drawn++;
		}
		if (drawn > 0 && !announced) {
			announced = true;
			System.out.println("[Zen] Health bars drawing");
		}
	}

	private static boolean announced;

	/** A made up fighter for the menu, losing health and healing again. */
	static void preview(DrawContext context, double centerX, double bottom, float scale) {
		double cycle = System.currentTimeMillis() % 4800 / 4800.0;
		float[] steps = {20, 13.5F, 7, 3.5F};
		int step = (int) (cycle * steps.length);
		double since = cycle * steps.length - step;
		float health = steps[step];
		float before = step == 0 ? health : steps[step - 1];
		double trail = since < 0.3 ? before : Math.max(health, before - (since - 0.3) * 3 * (before - health));

		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate((float) centerX, (float) bottom);
		matrices.scale(scale, scale);
		draw(context, health, step == 0 ? 4 : 0, 20, step == 0 ? 24 : trail, ZenConfig.healthName() ? "Steve" : null);
		matrices.popMatrix();
	}

	/** Draws centred on 0, growing upward from it. Returns where its top is. */
	private static double draw(DrawContext context, float health, float absorption, float max, double trail, String name) {
		int style = ZenConfig.healthStyle();
		float total = health + absorption;
		int hearts = (int) Math.ceil(Math.max(max, total) / 2.0F);
		// Big health pools would fill the screen with hearts, so they use the bar.
		if (style == 1 && hearts > 20) style = 0;

		double top;
		if (style == 1) {
			top = hearts(context, health, absorption, max);
		} else if (style == 2) {
			top = number(context, total, absorption);
		} else {
			top = bar(context, health, absorption, max, trail);
		}
		if (name != null) {
			double width = Ui.width(name, true, 0.8F) + 10;
			Ui.rrect(context, -width / 2, top - 11.5, width, 10.5, 5, Ui.withAlpha(0x0A0D18, 0.62F));
			Ui.drawCentered(context, name, 0, top - 9.6, Ui.TEXT, true, 0.8F);
			top -= 12;
		}
		return top;
	}

	/** Green when well, then amber, then a pulsing red. */
	private static int[] shades(double share) {
		if (share > 0.55) return new int[]{0xFF6CF5B0, 0xFF22B873};
		if (share > 0.3) return new int[]{0xFFFFDC6B, 0xFFF0962A};
		float pulse = (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 140.0));
		return new int[]{Ui.mix(0xFFFF7A86, 0xFFFFB3BA, pulse * 0.6F), 0xFFD92B43};
	}

	private static double bar(DrawContext context, float health, float absorption, float max, double trail) {
		String text = String.valueOf((int) Math.ceil(health + absorption));
		double textWidth = Ui.width(text, true, 0.9F);
		double width = HALF_BAR * 2 + textWidth + 13;
		double left = -width / 2;
		Ui.rrect(context, left, -11, width, 11, 4, Ui.withAlpha(0x070A12, 0.78F));
		Ui.ring(context, left, -11, width, 11, 4, 1, Ui.withAlpha(0xFFFFFF, 0.16F));

		double length = HALF_BAR * 2;
		double x = left + 3;
		// Extra golden health makes the whole bar stand for more.
		double full = Math.max(max, health + absorption);
		Ui.rrect(context, x, -8, length, 5, 2, 0x66000000);
		if (trail > health + absorption) {
			Ui.rrect(context, x, -8, length * Math.min(1, trail / full), 5, 2, 0xD8FFFFFF, 0xD8C9D2E6);
		}
		int[] shades = shades(health / (double) max);
		double filled = length * health / full;
		if (health > 0) Ui.rrect(context, x, -8, Math.max(2, filled), 5, 2, shades[0], shades[1]);
		if (absorption > 0) Ui.rrect(context, x + filled, -8, length * absorption / full, 5, 2, 0xFFFFE066, 0xFFE0A21C);
		// Marks every five hearts make the amount easy to read at a glance.
		for (int mark = 10; mark < full && full <= 100; mark += 10) {
			Ui.rrect(context, x + length * mark / full - 0.4, -8, 0.8, 5, 0, 0x66000000);
		}
		Ui.draw(context, text, x + length + 4, -9.6, absorption > 0 ? 0xFFFFE066 : Ui.TEXT, true, 0.9F, true);
		return -11;
	}

	private static double number(DrawContext context, float total, float absorption) {
		String text = String.valueOf((int) Math.ceil(total));
		double width = Ui.width(text, true, 1.0F) + 20;
		Ui.rrect(context, -width / 2, -13, width, 13, 6.5, Ui.withAlpha(0x070A12, 0.78F));
		Ui.ring(context, -width / 2, -13, width, 13, 6.5, 1, Ui.withAlpha(0xFFFFFF, 0.16F));
		context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, absorption > 0 ? GOLD : FULL, (int) (-width / 2) + 4, -11, 9, 9);
		Ui.draw(context, text, -width / 2 + 15, -10.4, Ui.TEXT, true, 1.0F);
		return -13;
	}

	private static double hearts(DrawContext context, float health, float absorption, float max) {
		int normal = (int) Math.ceil(max / 2.0F);
		int gold = (int) Math.ceil(absorption / 2.0F);
		int hearts = Math.min(30, normal + gold);
		int rows = (hearts + 9) / 10;
		int filled = (int) Math.ceil(health);
		int widest = Math.min(10, hearts) * 8 + 1;
		double top = -9 - (rows - 1) * 9 - 2;
		Ui.rrect(context, -widest / 2.0 - 3, top, widest + 6, -top, 4, Ui.withAlpha(0x070A12, 0.66F));
		for (int i = 0; i < hearts; i++) {
			int row = i / 10;
			int inRow = Math.min(10, hearts - row * 10);
			int x = -(inRow * 8 + 1) / 2 + (i % 10) * 8;
			int y = -10 - (rows - 1 - row) * 9;
			context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, EMPTY, x, y, 9, 9);
			if (i >= normal) {
				context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, GOLD, x, y, 9, 9);
			} else if (i * 2 + 1 < filled) {
				context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, FULL, x, y, 9, 9);
			} else if (i * 2 + 1 == filled) {
				context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, HALF, x, y, 9, 9);
			}
		}
		return top;
	}
}
