package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Rarity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A soft beam of light over each dropped item, with its name. Walls hide both, like the item itself. */
final class LootBeams {
	private static final double RANGE = 32.0;
	private static final double NAME_RANGE = 16.0;
	private static final int MOST = 32;
	private static final int PLAIN = 0xFFE8ECF8;
	private static final int BLUE = 0xFF4FD8FF;
	private static final int GOLD = 0xFFFFB32E;
	private static final int PURPLE = 0xFFC77CFF;
	private static final int YELLOW = 0xFFFFE066;

	private static boolean announced;

	private LootBeams() {
	}

	/** The colour that says how good an item is in a fight. */
	static int worth(ItemStack stack) {
		String id = Registries.ITEM.getId(stack.getItem()).getPath();
		if (stack.isOf(Items.TOTEM_OF_UNDYING) || stack.isOf(Items.ENCHANTED_GOLDEN_APPLE) || stack.isOf(Items.ELYTRA)
				|| id.startsWith("netherite_") || id.equals("ancient_debris")) return GOLD;
		if (id.startsWith("diamond") || stack.isOf(Items.GOLDEN_APPLE) || stack.isOf(Items.ENDER_PEARL)
				|| stack.isOf(Items.END_CRYSTAL) || stack.isOf(Items.EXPERIENCE_BOTTLE) || id.endsWith("potion")) return BLUE;
		if (id.endsWith("shulker_box") || stack.getRarity() == Rarity.EPIC || stack.hasEnchantments()) return PURPLE;
		if (stack.getRarity() != Rarity.COMMON) return YELLOW;
		return PLAIN;
	}

	private static int color(ItemStack stack) {
		return ZenConfig.lootAccent() ? Ui.accent() : worth(stack);
	}

	/** The nearest dropped items that pass the filter. */
	private static List<ItemEntity> near(MinecraftClient client, double range, int most) {
		List<ItemEntity> list = new ArrayList<>();
		for (Entity entity : client.world.getEntities()) {
			if (!(entity instanceof ItemEntity item) || entity.isInvisible()) continue;
			if (entity.squaredDistanceTo(client.player) > range * range) continue;
			if (ZenConfig.lootGoodOnly() && worth(item.getStack()) == PLAIN) continue;
			list.add(item);
		}
		list.sort(Comparator.comparingDouble((ItemEntity item) -> item.squaredDistanceTo(client.player)));
		return list.size() > most ? list.subList(0, most) : list;
	}

	static void render(MinecraftClient client, float tickProgress, Cosmetics.Surface surface) {
		if (!ZenConfig.isOn(Feature.LOOT_BEAMS)) return;
		Vec3d camera = ((zen.client.mixin.CameraAccessor) client.gameRenderer.getCamera()).zen$pos();
		double time = Cosmetics.now();
		double height = ZenConfig.lootHeight();

		for (ItemEntity item : near(client, RANGE, MOST)) {
			Vec3d at = item.getLerpedPos(tickProgress);
			int color = color(item.getStack());
			// Turned to face you, so it always looks as wide.
			Vec3d toward = new Vec3d(camera.x - at.x, 0, camera.z - at.z);
			toward = toward.lengthSquared() < 1.0e-6 ? new Vec3d(0, 0, 1) : toward.normalize();
			Vec3d right = new Vec3d(-toward.z, 0, toward.x);
			double breathe = 1.0 + 0.12 * Math.sin(time * 3 + item.getId());

			int slices = 10;
			for (int i = 0; i < slices; i++) {
				double low = height * i / slices;
				double high = height * (i + 1) / slices;
				float fade = (float) Math.pow(1.0 - (i + 0.5) / slices, 0.9);
				strip(surface, at.add(0, 0.1, 0), right, 0.17 * breathe, low, high, Ui.withAlpha(color, 0.55F * fade));
				strip(surface, at.add(toward.multiply(0.004)).add(0, 0.1, 0), right, 0.05, low, high,
						Ui.withAlpha(Ui.mix(color, 0xFFFFFFFF, 0.35F), fade));
			}
			// A ring of light on the ground around it.
			ring(surface, at.add(0, 0.03, 0), 0.34 * breathe, 0.07, Ui.withAlpha(color, 0.9F));
			ring(surface, at.add(0, 0.028, 0), 0.19 * breathe, 0.19 * breathe, Ui.withAlpha(color, 0.16F));
			if (!announced) {
				announced = true;
				System.out.println("[Zen] Loot beams drawing");
			}
		}
	}

	private static void strip(Cosmetics.Surface surface, Vec3d base, Vec3d right, double half, double low, double high, int color) {
		Vec3d side = right.multiply(half);
		surface.quad(base.add(0, high, 0).subtract(side), base.add(0, high, 0).add(side),
				base.add(0, low, 0).add(side), base.add(0, low, 0).subtract(side), color);
	}

	private static void ring(Cosmetics.Surface surface, Vec3d centre, double radius, double thickness, int color) {
		int sides = 16;
		double inner = radius - thickness;
		for (int i = 0; i < sides; i++) {
			double a = i * Math.PI * 2 / sides;
			double b = (i + 1) * Math.PI * 2 / sides;
			surface.quad(centre.add(Math.cos(a) * radius, 0, Math.sin(a) * radius),
					centre.add(Math.cos(b) * radius, 0, Math.sin(b) * radius),
					centre.add(Math.cos(b) * inner, 0, Math.sin(b) * inner),
					centre.add(Math.cos(a) * inner, 0, Math.sin(a) * inner), color);
		}
	}

	/** The names, on the HUD. */
	static void names(DrawContext context, float tickProgress) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!ZenConfig.isOn(Feature.LOOT_BEAMS) || !ZenConfig.lootNames() || client.world == null || client.player == null) return;
		Projection view = Projection.of(context);
		List<double[]> taken = new ArrayList<>();
		for (ItemEntity item : near(client, NAME_RANGE, 10)) {
			if (!client.player.canSee(item)) continue;
			Vec3d at = item.getLerpedPos(tickProgress);
			Projection.Point point = view.project(at.x, at.y + 0.85, at.z);
			if (point == null || ZenHud.overSelf(point.x(), point.y(), view.width(), view.height())) continue;

			ItemStack stack = item.getStack();
			String label = stack.getName().getString() + (stack.getCount() > 1 ? " \u00D7" + stack.getCount() : "");
			float scale = (float) Math.clamp(6.0 / point.depth(), 0.65, 1.0);
			double wide = (Ui.width(label, true, 0.75F) + 10) * scale;
			double y = point.y();
			// Items in a pile would write over each other, so later names move up.
			for (int tries = 0; tries < 6; tries++) {
				boolean clash = false;
				for (double[] other : taken) {
					if (Math.abs(other[0] - point.x()) < (other[2] + wide) / 2 && Math.abs(other[1] - y) < 12) clash = true;
				}
				if (!clash) break;
				y -= 12;
			}
			taken.add(new double[]{point.x(), y, wide});

			Matrix3x2fStack matrices = context.getMatrices();
			matrices.pushMatrix();
			matrices.translate((float) point.x(), (float) y);
			matrices.scale(scale, scale);
			double width = Ui.width(label, true, 0.75F) + 10;
			Ui.rrect(context, -width / 2, -11, width, 11, 5.5, 0xB0090C16);
			Ui.drawCentered(context, label, 0, -8.6, color(stack), true, 0.75F);
			matrices.popMatrix();
		}
	}
}
