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
		SPARK, STAR, HEART, NOTE, FLAKE, PETAL, FLAME, ORB, RING, CRIT, SMOKE, BUBBLE, BOLT, LEAF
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
			case 8 -> new Look(Shape.STAR, 0xFFFFE27A, 0.09, 0.18, 0.0, 1.6);
			case 9 -> new Look(Shape.BUBBLE, 0xFF9FE8FF, 0.085, 0.45, 0.0, 0.0);
			case 10 -> new Look(Shape.BOLT, 0xFFFFE94A, 0.12, 0.20, 0.0, 0.0);
			case 11 -> new Look(Shape.LEAF, 0xFF7FC24A, 0.10, -0.28, 0.0, 2.5);
			case 12 -> new Look(Shape.SPARK, 0xFF9333EA, 0.12, 0.30, 0.0, 2.0);
			case 13 -> new Look(Shape.ORB, YIN_YANG, 0.09, 0.15, 0.0, 0.0);
			default -> new Look(Shape.SPARK, 0xFFFFF3B0, 0.11, 0.10, 0.0, 1.2);
		};
	}

	/** A colour that stands for "black and white pieces in turn". */
	private static final int YIN_YANG = 1;
	/** The hit effect that is a wave of rings. */
	private static final int SHOCKWAVE = 12;

	private static Look hitLook(int style) {
		return switch (style) {
			case 1 -> new Look(Shape.SPARK, 0xFF5CF0FF, 0.15, 0.4, -1.5, 2.0);
			case 2 -> new Look(Shape.HEART, 0xFFFF4D6D, 0.11, 1.2, -1.5, 0.0);
			case 3 -> new Look(Shape.FLAME, 0xFFFF7A1A, 0.14, 0.9, 0.5, 0.0);
			case 4 -> new Look(Shape.FLAME, 0xFF35E0E8, 0.13, 1.0, 0.5, 0.0);
			case 5 -> new Look(Shape.NOTE, 0, 0.12, 1.3, -2.0, 0.0);
			case 6 -> new Look(Shape.SMOKE, 0xFF9AA0AE, 0.16, 0.5, 0.3, 0.0);
			case 7 -> new Look(Shape.STAR, 0xFFFFE27A, 0.13, 1.1, -3.0, 4.0);
			case 8 -> new Look(Shape.BUBBLE, 0xFF9FE8FF, 0.11, 0.8, 0.6, 0.0);
			case 9 -> new Look(Shape.BOLT, 0xFFFFE94A, 0.18, 0.2, -0.5, 0.0);
			case 10 -> new Look(Shape.PETAL, 0xFFFF9EC4, 0.12, 1.0, -2.2, 6.0);
			case 11 -> new Look(Shape.SPARK, 0xFFA855F7, 0.15, 0.2, 0.6, 3.0);
			case 12 -> new Look(Shape.SPARK, 0xFFFFFFFF, 0.10, 0.0, 0.0, 0.0);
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
		if (ZenConfig.hitStyle() == SHOCKWAVE) {
			add(new Bit(middle, Vec3d.ZERO, now, 0.5, new Look(Shape.RING, look.color(), 0.32, 0, 0, 0), 0xFFBFE9FF, 0));
			add(new Bit(middle, Vec3d.ZERO, now, 0.65, new Look(Shape.RING, look.color(), 0.44, 0, 0, 0), 0x99FFFFFF, 0));
		}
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

	/** Which trail's shapes each aura borrows. */
	private static final int[] AURA_LOOKS = {0, 1, 2, 4, 6, 5, 12, 8, 10, 0, 11, 13, 3};
	private static final int RINGS = 9;
	private static final int YINYANG_AURA = 11;
	private static final int LIGHTNING_AURA = 8;
	private static final int ENDER_AURA = 6;

	/** Lights moving round the body, worked out from the time alone. */
	static void aura(Cosmetics.Surface surface, Vec3d feet, Vec3d right, double time, int style, double zoom) {
		Look look = bigger(trailLook(AURA_LOOKS[style]), zoom * 0.8);
		Vec3d up = new Vec3d(0, 1, 0);
		switch (style) {
			case RINGS -> {
				// Hoops of light rising from the ground.
				for (int ring = 0; ring < 3; ring++) {
					double phase = frac(time / 2.4 + ring / 3.0);
					double radius = 0.72 - 0.16 * phase;
					int color = Ui.withAlpha(Ui.mix(Ui.accent(), 0xFF7DD3FC, ring / 2.0F), (float) Math.sin(phase * Math.PI));
					hoop(surface, feet.add(0, 0.05 + phase * 1.85, 0), radius, 0.045 * zoom, color);
				}
			}
			case YINYANG_AURA -> {
				// A black and a white light chasing each other, each with a tail.
				for (int side = 0; side < 2; side++) {
					for (int i = 0; i < 9; i++) {
						double angle = time * 2.6 + side * Math.PI - i * 0.22;
						double height = 0.95 + 0.38 * Math.sin(time * 1.3 - i * 0.12 + side * Math.PI);
						Vec3d at = feet.add(Math.cos(angle) * 0.68, height, Math.sin(angle) * 0.68);
						Look orb = bigger(look, 1.5 - i * 0.13);
						draw(surface, at, right, up, orb, side == 0 ? 0xFFFFFFFF : 0xFF141414, 0.2 + i * 0.07, 0);
					}
				}
			}
			case LIGHTNING_AURA -> {
				long beat = (long) Math.floor(time * 7);
				for (int i = 0; i < 7; i++) {
					double angle = hash(i, beat, 1) * Math.PI * 2;
					Vec3d at = feet.add(Math.cos(angle) * 0.6, 0.2 + hash(i, beat, 2) * 1.6, Math.sin(angle) * 0.6);
					draw(surface, at, right, up, bigger(look, 0.8 + hash(i, beat, 3)), color(look, hash(i, beat, 4)), 0.3,
							(hash(i, beat, 5) - 0.5) * 1.2);
				}
			}
			case ENDER_AURA -> {
				// Motes drawn in toward you, as round a portal.
				for (int i = 0; i < 18; i++) {
					double phase = frac(time / 1.8 + i / 18.0);
					long cycle = (long) Math.floor(time / 1.8 + i / 18.0);
					double angle = hash(i, cycle, 1) * Math.PI * 2 + phase * 2.5;
					double radius = 1.05 * (1 - phase) + 0.25;
					Vec3d at = feet.add(Math.cos(angle) * radius, 0.15 + hash(i, cycle, 2) * 1.7 + 0.2 * phase,
							Math.sin(angle) * radius);
					draw(surface, at, right, up, look, color(look, hash(i, cycle, 3)), phase * 0.9 + 0.05, time + i);
				}
			}
			default -> {
				// Two strands climbing round the body.
				int count = 14;
				for (int i = 0; i < count; i++) {
					double phase = frac(time / 3.0 + i / (double) count);
					double angle = time * 1.8 + i * Math.PI * 2 / count + (i % 2) * Math.PI;
					Vec3d at = feet.add(Math.cos(angle) * 0.62, 0.1 + phase * 1.8, Math.sin(angle) * 0.62);
					draw(surface, at, right, up, look, color(look, i / (double) count), phase * 0.9 + 0.05, time + i);
				}
			}
		}
	}

	/** A flat circle lying level. */
	private static void hoop(Cosmetics.Surface surface, Vec3d centre, double radius, double wide, int color) {
		int sides = 32;
		for (int i = 0; i < sides; i++) {
			double a = i * Math.PI * 2 / sides;
			double b = (i + 1) * Math.PI * 2 / sides;
			surface.quad(centre.add(Math.cos(a) * radius, 0, Math.sin(a) * radius),
					centre.add(Math.cos(b) * radius, 0, Math.sin(b) * radius),
					centre.add(Math.cos(b) * (radius - wide), wide, Math.sin(b) * (radius - wide)),
					centre.add(Math.cos(a) * (radius - wide), wide, Math.sin(a) * (radius - wide)), color);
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
		if (look.color() == YIN_YANG) return (int) (pick * 97) % 2 == 0 ? 0xFFFFFFFF : 0xFF141414;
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
			case BUBBLE -> {
				disc(pen, 12, alpha(color, fade * 0.22));
				for (int i = 0; i < 12; i++) {
					double a = i * Math.PI / 6;
					double b = (i + 1) * Math.PI / 6;
					pen.above(1).quad(Math.cos(a), Math.sin(a), Math.cos(b), Math.sin(b), Math.cos(b) * 0.8, Math.sin(b) * 0.8,
							Math.cos(a) * 0.8, Math.sin(a) * 0.8, main);
				}
				disc(new Pen(pen.surface(), pen.above(1).above(1).at(-0.35, 0.38), right, up, size * 0.2, 1, 0), 6, light);
			}
			case BOLT -> {
				pen.quad(0.35, 1.3, -0.45, -0.05, -0.05, -0.05, 0.15, 0.35, main);
				pen.quad(-0.35, -1.3, 0.45, 0.05, 0.05, 0.05, -0.15, -0.35, main);
				pen.quad(-0.45, -0.05, 0.15, 0.35, 0.45, 0.05, -0.15, -0.35, main);
				pen.above(1).quad(0.22, 0.8, -0.12, 0.05, -0.22, -0.8, 0.12, -0.05, light);
			}
			case LEAF -> {
				pen.quad(0, 1.15, 0.6, 0.15, 0, -0.85, -0.6, 0.15, main);
				pen.above(1).quad(-0.06, 0.9, 0.06, 0.9, 0.06, -1.25, -0.06, -1.25, light);
			}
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
