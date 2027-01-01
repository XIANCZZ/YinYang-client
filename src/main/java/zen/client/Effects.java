package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Trails and hit bursts, drawn as Zen's own shapes. The same shapes are used in the world and in
 * the menu's previews, so what you pick is what you get. Only you see them.
 */
final class Effects {
	private enum Shape {
		SPARK, STAR, HEART, NOTE, FLAKE, PETAL, FLAME, ORB, RING, CRIT, SMOKE
	}

	/** How one design behaves: rise is blocks a second, pull is how fast that changes. */
	private record Look(Shape shape, int color, double size, double rise, double pull, double spin) {
	}

	private static Look trailLook(int style) {
		return switch (style) {
			case 1 -> new Look(Shape.FLAME, 0xFFFF8A1F, 0.12, 0.45, 0.0, 0.0);
			case 2 -> new Look(Shape.HEART, 0xFFFF5C8A, 0.09, 0.30, 0.0, 0.0);
			case 3 -> new Look(Shape.NOTE, 0, 0.11, 0.35, 0.0, 0.0);
			case 4 -> new Look(Shape.FLAKE, 0xFFEAF8FF, 0.09, -0.30, 0.0, 1.5);
			case 5 -> new Look(Shape.PETAL, 0xFFFF9EC4, 0.10, -0.28, 0.0, 3.0);
			case 6 -> new Look(Shape.FLAME, 0xFF35E0E8, 0.11, 0.45, 0.0, 0.0);
			case 7 -> new Look(Shape.ORB, 0xFFB45CF0, 0.09, 0.15, 0.0, 0.0);
			default -> new Look(Shape.SPARK, 0xFFFFF3B0, 0.11, 0.10, 0.0, 1.2);
		};
	}

	private static Look hitLook(int style) {
		return switch (style) {
			case 1 -> new Look(Shape.SPARK, 0xFF5CF0FF, 0.15, 0.4, -1.5, 2.0);
			case 2 -> new Look(Shape.HEART, 0xFFFF4D6D, 0.11, 1.2, -1.5, 0.0);
			case 3 -> new Look(Shape.FLAME, 0xFFFF7A1A, 0.14, 0.9, 0.5, 0.0);
			case 4 -> new Look(Shape.FLAME, 0xFF35E0E8, 0.13, 1.0, 0.5, 0.0);
			case 5 -> new Look(Shape.NOTE, 0, 0.12, 1.3, -2.0, 0.0);
			case 6 -> new Look(Shape.SMOKE, 0xFF9AA0AE, 0.16, 0.5, 0.3, 0.0);
			default -> new Look(Shape.CRIT, 0xFFFFD83D, 0.14, 1.2, -5.0, 0.0);
		};
	}

	/** A piece flying in the world. */
	private record Bit(Vec3d start, Vec3d speed, long born, double life, Look look, int color, double turn) {
	}

	private static final List<Bit> live = new ArrayList<>();
	private static final Random random = new Random();

	private Effects() {
	}

	static boolean active() {
		return !live.isEmpty();
	}

	// ------------------------------------------------------------ in the world

	/** Leaves a trail behind your heels while you move. */
	static void tick(MinecraftClient client) {
		ClientPlayerEntity player = client.player;
		if (player == null || client.world == null) {
			live.clear();
			return;
		}
		if (!ZenConfig.isOn(Feature.TRAIL) || ZenClient.speed < 1.0 || player.isInvisible() || player.isSpectator()) return;
		Look look = bigger(trailLook(ZenConfig.trailStyle()), 1.3);
		double yaw = Math.toRadians(player.bodyYaw);
		double side = (random.nextDouble() - 0.5) * 0.6;
		Vec3d start = new Vec3d(player.getX() + Math.sin(yaw) * 0.45 + Math.cos(yaw) * side,
				player.getY() + 0.1 + random.nextDouble() * 0.7,
				player.getZ() - Math.cos(yaw) * 0.45 + Math.sin(yaw) * side);
		add(new Bit(start, new Vec3d(0, look.rise(), 0), System.currentTimeMillis(), 1.1, look, color(look, random.nextDouble()),
				random.nextDouble() * 6.3));
	}

	/** A burst on whoever your hit just landed on. */
	static void hit(MinecraftClient client, Entity target) {
		if (!ZenConfig.isOn(Feature.HIT_EFFECT) || client.player == null) return;
		Look look = hitLook(ZenConfig.hitStyle());
		Vec3d middle = new Vec3d(target.getX(), target.getBodyY(0.6), target.getZ());
		// Just in front of them, so their own body does not hide it.
		Vec3d toYou = client.player.getEyePos().subtract(middle).normalize();
		middle = middle.add(toYou.multiply(target.getWidth() * 0.6 + 0.1));
		long now = System.currentTimeMillis();
		add(new Bit(middle, Vec3d.ZERO, now, 0.35, new Look(Shape.RING, look.color(), 0.2, 0, 0, 0),
				color(look, 0.3), 0));
		for (int i = 0; i < 14; i++) {
			double angle = random.nextDouble() * Math.PI * 2;
			double out = 0.6 + random.nextDouble() * 1.4;
			Vec3d speed = new Vec3d(Math.cos(angle) * out, (random.nextDouble() - 0.3) * 1.6 + look.rise(), Math.sin(angle) * out);
			add(new Bit(middle, speed, now, 0.55 + random.nextDouble() * 0.35, look, color(look, random.nextDouble()),
					random.nextDouble() * 6.3));
		}
	}

	private static void add(Bit bit) {
		if (live.size() >= 160) live.removeFirst();
		live.add(bit);
	}

	/** Draws what is flying, turned to face the camera. */
	static void render(Cosmetics.Surface surface, float yaw, float pitch) {
		if (live.isEmpty()) return;
		double y = Math.toRadians(yaw);
		double p = Math.toRadians(pitch);
		Vec3d right = new Vec3d(-Math.cos(y), 0, -Math.sin(y));
		Vec3d up = new Vec3d(-Math.sin(y) * Math.sin(p), Math.cos(p), Math.cos(y) * Math.sin(p));
		long now = System.currentTimeMillis();
		for (Iterator<Bit> bits = live.iterator(); bits.hasNext(); ) {
			Bit bit = bits.next();
			double age = (now - bit.born()) / 1000.0;
			if (age >= bit.life()) {
				bits.remove();
				continue;
			}
			// Sideways speed dies away, so bursts open quickly and then hang.
			double travel = (1 - Math.exp(-3 * age)) / 3;
			Vec3d at = bit.start().add(bit.speed().x * travel, bit.speed().y * age + 0.5 * bit.look().pull() * age * age,
					bit.speed().z * travel);
			draw(surface, at, right, up, bit.look(), bit.color(), age / bit.life(), bit.turn() + bit.look().spin() * age);
		}
	}

	// ------------------------------------------------------------ aura

	/** Two strands of lights climbing round the body, worked out from the time alone. */
	static void aura(Cosmetics.Surface surface, Vec3d feet, Vec3d right, double time, int style, double zoom) {
		// The aura borrows the shapes of the trails.
		int[] trails = {0, 1, 2, 4, 6, 5};
		Look look = bigger(trailLook(trails[style]), zoom * 0.8);
		Vec3d up = new Vec3d(0, 1, 0);
		int count = 10;
		for (int i = 0; i < count; i++) {
			double phase = frac(time / 3.0 + i / (double) count);
			double angle = time * 1.8 + i * Math.PI * 2 / count + (i % 2) * Math.PI;
			Vec3d at = feet.add(Math.cos(angle) * 0.62, 0.1 + phase * 1.8, Math.sin(angle) * 0.62);
			draw(surface, at, right, up, look, color(look, i / (double) count), phase * 0.9 + 0.05, time + i);
		}
	}

	// ------------------------------------------------------------ previews

	/** A trail streaming from {@code from} along {@code away}, worked out from the time alone. */
	static void previewTrail(Cosmetics.Surface surface, Vec3d from, Vec3d away, Vec3d right, double time, int style, double zoom) {
		Look look = bigger(trailLook(style), zoom);
		Vec3d up = new Vec3d(0, 1, 0);
		int count = 13;
		double life = 1.3;
		for (int i = 0; i < count; i++) {
			double phase = frac(time / life + i / (double) count);
			long cycle = (long) Math.floor(time / life + i / (double) count);
			double side = hash(i, cycle, 1) - 0.5;
			Vec3d at = from.add(away.multiply(0.2 + phase * 1.15)).add(right.multiply(side * 0.16))
					.add(0, hash(i, cycle, 2) * 0.75 + look.rise() * phase * life, 0);
			draw(surface, at, right, up, look, color(look, hash(i, cycle, 3)), phase, hash(i, cycle, 4) * 6.3 + look.spin() * phase);
		}
	}

	/** Seconds between the blows in the hit preview. */
	static final double PREVIEW_BEAT = 1.1;

	/** A burst at {@code middle} that repeats every beat. */
	static void previewHit(Cosmetics.Surface surface, Vec3d middle, Vec3d right, double time, int style, double zoom) {
		Look look = bigger(hitLook(style), zoom);
		Vec3d up = new Vec3d(0, 1, 0);
		long beat = (long) Math.floor(time / PREVIEW_BEAT);
		double since = time - beat * PREVIEW_BEAT;
		if (since < 0.35) {
			draw(surface, middle, right, up, new Look(Shape.RING, look.color(), 0.2 * zoom, 0, 0, 0), color(look, 0.3), since / 0.35, 0);
		}
		for (int i = 0; i < 14; i++) {
			double life = 0.55 + hash(i, beat, 1) * 0.35;
			if (since >= life) continue;
			double angle = hash(i, beat, 2) * Math.PI * 2;
			double out = 0.6 + hash(i, beat, 3) * 1.4;
			double travel = (1 - Math.exp(-3 * since)) / 3;
			double rise = ((hash(i, beat, 4) - 0.3) * 1.6 + look.rise()) * since + 0.5 * look.pull() * since * since;
			Vec3d at = middle.add(right.multiply(Math.cos(angle) * out * travel)).add(0, rise + Math.sin(angle) * out * travel * 0.6, 0);
			draw(surface, at, right, up, look, color(look, hash(i, beat, 5)), since / life,
					hash(i, beat, 6) * 6.3 + look.spin() * since);
		}
	}

	private static Look bigger(Look look, double zoom) {
		return new Look(look.shape(), look.color(), look.size() * zoom, look.rise(), look.pull(), look.spin());
	}

	private static double frac(double value) {
		return value - Math.floor(value);
	}

	/** A steady made up number from 0 to 1. */
	private static double hash(int i, long cycle, int salt) {
		long mixed = (i * 73856093L) ^ (cycle * 19349663L) ^ (salt * 83492791L);
		mixed ^= mixed >>> 13;
		mixed *= 0x5DEECE66DL;
		mixed ^= mixed >>> 17;
		return (mixed & 0xFFFF) / 65535.0;
	}

	/** A design with no colour of its own takes one from the rainbow. */
	private static int color(Look look, double pick) {
		if (look.color() == 0) return 0xFF000000 | MathHelper.hsvToRgb((float) Math.min(0.999, pick), 0.6F, 1.0F);
		// A little variety between pieces.
		return Ui.mix(look.color(), 0xFFFFFFFF, (float) (pick * 0.3));
	}

	// ------------------------------------------------------------ shapes

	/** A shape's own flat space: one unit is its size. */
	private record Pen(Cosmetics.Surface surface, Vec3d centre, Vec3d right, Vec3d up, double size, double cos, double sin) {
		Vec3d at(double x, double y) {
			return centre.add(right.multiply((x * cos - y * sin) * size)).add(up.multiply((x * sin + y * cos) * size));
		}

		void quad(double ax, double ay, double bx, double by, double cx, double cy, double dx, double dy, int color) {
			surface.quad(at(ax, ay), at(bx, by), at(cx, cy), at(dx, dy), color);
		}

		/** The same pen, a hair nearer the viewer, for details on top. */
		Pen above(double scale) {
			return new Pen(surface, centre.add(right.crossProduct(up).multiply(0.004)), right, up, size * scale, cos, sin);
		}

		Pen turned(double more) {
			double angle = Math.atan2(sin, cos) + more;
			return new Pen(surface, centre, right, up, size, Math.cos(angle), Math.sin(angle));
		}
	}

	private static void disc(Pen pen, int sides, int color) {
		for (int i = 0; i < sides; i++) {
			double a = i * Math.PI * 2 / sides;
			double b = (i + 1) * Math.PI * 2 / sides;
			pen.quad(0, 0, Math.cos(a), Math.sin(a), Math.cos(b), Math.sin(b), 0, 0, color);
		}
	}

	private static int alpha(int color, double value) {
		return Ui.withAlpha(color, (float) (value * ((color >>> 24) / 255.0)));
	}

	private static void draw(Cosmetics.Surface surface, Vec3d at, Vec3d right, Vec3d up, Look look, int color, double age,
							 double turn) {
		double fade = age < 0.12 ? age / 0.12 : 1 - Math.max(0, (age - 0.5) / 0.5);
		if (fade <= 0.02) return;
		Shape shape = look.shape();
		double size = look.size() * (shape == Shape.RING ? 0.4 + age * 2.6 : shape == Shape.SMOKE ? 0.6 + age : 1 - 0.35 * age);
		Pen pen = new Pen(surface, at, right, up, size, Math.cos(turn), Math.sin(turn));
		int main = alpha(color, fade);
		int light = alpha(Ui.mix(color, 0xFFFFFFFF, 0.65F), fade);
		switch (shape) {
			case SPARK -> {
				pen.quad(0, 1.2, 0.2, 0, 0, -1.2, -0.2, 0, main);
				pen.quad(1.2, 0, 0, 0.2, -1.2, 0, 0, -0.2, main);
				disc(pen.above(0.3), 8, light);
			}
			case STAR, CRIT -> {
				Pen still = shape == Shape.CRIT ? pen : pen.turned(age);
				for (int i = 0; i < 4; i++) {
					Pen arm = still.turned(i * Math.PI / 2);
					arm.quad(0, 0, 0.26, 0.26, 0, i % 2 == 0 ? 1.3 : 0.75, -0.26, 0.26, main);
				}
				disc(pen.above(0.28), 8, light);
			}
			case HEART -> {
				double[][] edge = {{0, -1}, {0.9, -0.05}, {1.05, 0.4}, {0.8, 0.82}, {0.4, 0.9}, {0, 0.55},
						{-0.4, 0.9}, {-0.8, 0.82}, {-1.05, 0.4}, {-0.9, -0.05}};
				for (int i = 0; i < edge.length; i++) {
					double[] a = edge[i];
					double[] b = edge[(i + 1) % edge.length];
					pen.quad(0, 0.1, a[0], a[1], b[0], b[1], 0, 0.1, main);
				}
				disc(new Pen(pen.surface(), pen.above(1).at(-0.45, 0.45), right, up, size * 0.18, 1, 0), 6, light);
			}
			case NOTE -> {
				disc(new Pen(pen.surface(), pen.at(-0.3, -0.6), right, up, size * 0.45, 1, 0), 8, main);
				pen.quad(-0.02, -0.6, 0.17, -0.6, 0.17, 1.0, -0.02, 1.0, main);
				pen.quad(0.17, 1.0, 0.75, 0.55, 0.7, 0.2, 0.17, 0.62, light);
			}
			case FLAKE -> {
				for (int i = 0; i < 3; i++) {
					pen.turned(i * Math.PI / 3).quad(-0.13, -1.1, 0.13, -1.1, 0.13, 1.1, -0.13, 1.1, main);
				}
				disc(pen.above(0.35), 6, light);
			}
			case PETAL -> {
				pen.quad(0, 1.1, 0.62, 0.35, 0.45, -0.45, 0, -0.9, main);
				pen.quad(0, 1.1, 0, -0.9, -0.45, -0.45, -0.62, 0.35, alpha(Ui.mix(color, 0xFFC04A80, 0.3F), fade));
			}
			case FLAME -> {
				pen.quad(0, 1.25, 0.65, -0.25, 0, -0.85, -0.65, -0.25, main);
				pen.above(1).quad(0, 0.45, 0.32, -0.3, 0, -0.65, -0.32, -0.3, light);
			}
			case ORB -> {
				disc(pen, 10, alpha(color, fade * 0.35));
				disc(pen.above(0.55), 10, main);
				disc(pen.above(0.25).above(1), 8, light);
			}
			case SMOKE -> disc(pen, 9, alpha(color, fade * 0.55));
			case RING -> {
				for (int i = 0; i < 20; i++) {
					double a = i * Math.PI / 10;
					double b = (i + 1) * Math.PI / 10;
					pen.quad(Math.cos(a), Math.sin(a), Math.cos(b), Math.sin(b), Math.cos(b) * 0.82, Math.sin(b) * 0.82,
							Math.cos(a) * 0.82, Math.sin(a) * 0.82, alpha(color, (1 - age) * 0.85));
				}
			}
		}
	}
}
