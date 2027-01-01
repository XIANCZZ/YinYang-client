package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.util.function.IntUnaryOperator;

/** Capes, wings, halos, hats, faces and pets for your own player. Nobody else sees them. */
public final class Cosmetics {
	// New designs go on the end, so saved choices keep their meaning.
	static final String[] CAPES = {"Aurora", "Ember", "Royal", "Accent", "Galaxy", "Sakura", "Ocean", "Bolt", "Heart", "Checker", "YinYang", "Yours"};
	static final String[] WINGS = {"Angel", "Shadow", "Accent", "Demon", "Butterfly", "Fairy", "Fire", "Crystal"};
	static final String[] HATS = {"Top hat", "Crown", "Party", "Wizard", "Cat ears", "Horns", "Winter", "Headset", "Flowers"};
	static final String[] HALOS = {"Gold", "Ice", "Rose", "Rainbow", "Accent"};
	static final String[] TRAILS = {"Sparkle", "Flame", "Hearts", "Notes", "Snow", "Cherry", "Soul", "Portal"};
	static final String[] HITS = {"Crit", "Magic", "Hearts", "Flame", "Soul", "Notes", "Smoke"};

	static final String[] FACES = {"Shades", "Specs", "3D glasses", "Visor", "Ninja", "Fox mask", "Clown nose"};
	static final String[] PETS = {"Slime", "Ghost", "Bee", "Cat", "Dragon", "Orb"};

	static final String[] AURAS = {"Sparkle", "Flame", "Hearts", "Snow", "Soul", "Cherry"};

	/** A cape is painted as this many squares across and down. */
	static final int CAPE_COLS = 16;
	static final int CAPE_ROWS = 24;

	private static final int SIDES = 16;
	private static Surface surface;

	/** Takes the flat pieces that cosmetics are made of. */
	interface Surface {
		void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color);
	}

	private Cosmetics() {
	}

	static boolean anyWorn() {
		return ZenConfig.isOn(Feature.CAPE) || ZenConfig.isOn(Feature.WINGS)
				|| ZenConfig.isOn(Feature.HALO) || ZenConfig.isOn(Feature.HAT)
				|| ZenConfig.isOn(Feature.FACE) || ZenConfig.isOn(Feature.PET) || ZenConfig.isOn(Feature.AURA);
	}

	/** Points around a body: to its right, up from its feet and behind it. */
	record Frame(Vec3d feet, double yaw, double pitch, double pivot) {
		Vec3d at(double side, double up, double back) {
			// The head also tilts up and down around the neck.
			double height = up - pivot;
			double forward = -back;
			double y = pivot + height * Math.cos(pitch) - forward * Math.sin(pitch);
			double ahead = forward * Math.cos(pitch) + height * Math.sin(pitch);
			return feet.add(-Math.cos(yaw) * side - Math.sin(yaw) * ahead, y, -Math.sin(yaw) * side + Math.cos(yaw) * ahead);
		}
	}

	/** Called while the game collects debug shapes, inside the drawing scope. */
	static void render(MinecraftClient client, float tickProgress) {
		Surface world = (a, b, c, d, color) -> {
			// Both windings, so it shows from either side.
			GizmoDrawing.quad(a, b, c, d, DrawStyle.filled(color));
			GizmoDrawing.quad(d, c, b, a, DrawStyle.filled(color));
		};
		// Trails and hit bursts show in any view.
		Effects.render(world, client.gameRenderer.getCamera().getYaw(), client.gameRenderer.getCamera().getPitch());

		ClientPlayerEntity player = client.player;
		if (player == null || !anyWorn() || player.isInvisible() || player.isSpectator()
				|| client.options.getPerspective().isFirstPerson()) return;
		EntityPose pose = player.getPose();
		if (pose != EntityPose.STANDING && pose != EntityPose.CROUCHING) return;

		double drop = pose == EntityPose.CROUCHING ? 0.22 : 0.0;
		Vec3d feet = player.getLerpedPos(tickProgress);
		double bodyYaw = Math.toRadians(MathHelper.lerpAngleDegrees(tickProgress, player.lastBodyYaw, player.bodyYaw));
		double headYaw = Math.toRadians(MathHelper.lerpAngleDegrees(tickProgress, player.lastHeadYaw, player.headYaw));
		Frame body = new Frame(feet.add(0, -drop, 0), bodyYaw, 0, 0);
		Frame head = new Frame(feet.add(0, -drop, 0), headYaw, Math.toRadians(player.getPitch(tickProgress)), 1.42);

		boolean elytra = player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
		double back = player.getEquippedStack(EquipmentSlot.CHEST).isEmpty() ? 0.16 : 0.22;
		if (!elytra) {
			if (ZenConfig.isOn(Feature.CAPE)) cape(world, body, ZenConfig.capeStyle(), drop > 0, back, ZenClient.speed, now(), false, 0);
			if (ZenConfig.isOn(Feature.WINGS)) wings(world, body, ZenConfig.wingStyle(), ZenClient.speed, now());
		}
		if (ZenConfig.isOn(Feature.HAT)) hat(world, head, ZenConfig.hatStyle());
		if (ZenConfig.isOn(Feature.HALO)) halo(world, head, ZenConfig.haloStyle(), haloHeight());
		if (ZenConfig.isOn(Feature.FACE)) face(world, head, ZenConfig.faceStyle());
		if (ZenConfig.isOn(Feature.PET)) pet(world, body, ZenConfig.petStyle());
		if (ZenConfig.isOn(Feature.AURA)) {
			double yaw = Math.toRadians(client.gameRenderer.getCamera().getYaw());
			Effects.aura(world, body.feet(), new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw)), now(), ZenConfig.auraStyle(), 1.0);
		}
	}

	private static void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color) {
		surface.quad(a, b, c, d, color);
	}

	/** Seconds, for everything that moves. */
	static double now() {
		return (System.currentTimeMillis() % 3_600_000L) / 1000.0;
	}

	// ------------------------------------------------------------ capes

	/** The colour of one square of a cape, counted from your left shoulder downward, at a moment. */
	static int capeColor(int style, int col, int row, double time) {
		if (style >= CAPES.length - 1) return CustomCape.color(col, row);
		double u = (col + 0.5) / CAPE_COLS;
		double v = (row + 0.5) / CAPE_ROWS;
		boolean edge = col == 0 || col == CAPE_COLS - 1 || row == CAPE_ROWS - 1;
		// The cape is about twice as tall as it is wide; this keeps shapes from stretching.
		double x = u - 0.5;
		double y = (v - 0.5) * 1.98;
		float down = (float) v;
		int color = switch (style) {
			case 0 -> {
				double band = Math.max(0, Math.sin(v * 9 + Math.sin(u * 3.5 + time * 0.9) * 1.8 - time * 1.3));
				int light = Ui.mix(0xFF35F2B8, 0xFF9B6BFF, (float) (0.5 + 0.5 * Math.sin(u * 3 + time * 0.7)));
				yield Ui.mix(Ui.mix(0xFF0A2038, 0xFF1C1150, down), light, (float) (band * band));
			}
			case 1 -> {
				double flame = Math.clamp((v - 0.45) * 1.9 + (noise(u * 4, v * 7 + time * 2.4) - 0.5) * 1.6, 0.0, 1.0);
				int ember = flame < 0.4 ? Ui.mix(0xFF17080A, 0xFF8A1418, (float) (flame / 0.4))
						: flame < 0.75 ? Ui.mix(0xFF8A1418, 0xFFF0661A, (float) ((flame - 0.4) / 0.35))
						: Ui.mix(0xFFF0661A, 0xFFFFD85A, (float) ((flame - 0.75) / 0.25));
				yield ember;
			}
			case 2 -> {
				boolean gold = edge || col == 1 && row % 2 == 0 || col == CAPE_COLS - 2 && row % 2 == 0 || row >= CAPE_ROWS - 3;
				float emblem = cover(u, v, (ex, ey) -> {
					double d = Math.abs(ex) / 0.24 + Math.abs(ey + 0.18) / 0.34;
					return d < 1 && (d > 0.62 || d < 0.32);
				});
				int cloth = Ui.mix(Ui.mix(0xFF26357C, 0xFF0C1032, down), 0xFFF4C542, emblem);
				yield shine(gold ? 0xFFF4C542 : cloth, u, v, time);
			}
			case 3 -> shine(Ui.mix(Ui.accent(), Ui.accentDeep(), down), u, v, time);
			case 4 -> {
				double cloud = noise(u * 3 + time * 0.12, v * 5 - time * 0.08);
				int sky = Ui.mix(Ui.mix(0xFF0B0826, 0xFF2C1260, down), 0xFFB0408A, (float) Math.clamp((cloud - 0.5) * 2.2, 0.0, 1.0));
				double star = noise(col * 7.31, row * 5.17);
				yield star > 0.80 ? Ui.mix(sky, 0xFFFFFFFF, (float) (0.5 + 0.5 * Math.sin(time * 3 + star * 90))) : sky;
			}
			case 5 -> {
				int cloth = Ui.mix(0xFFFFB7D2, 0xFFA83E78, down);
				float petals = cover(u, v, (ex, ey) -> {
					for (int i = 0; i < 6; i++) {
						double px = ((i * 0.37 + 0.13) % 1.0) - 0.5 + 0.07 * Math.sin(time * 1.3 + i * 2);
						double py = ((i * 0.61 + time * (0.09 + i * 0.008)) % 1.2 - 0.1 - 0.5) * 1.98;
						double dx = ex - px;
						double dy = ey - py;
						if (dx * dx * 1.6 + dy * dy + dx * dy < 0.0055) return true;
					}
					return false;
				});
				yield Ui.mix(cloth, 0xFFFFF0F6, petals);
			}
			case 6 -> {
				int water = Ui.mix(0xFF35C8E0, 0xFF0A2460, down);
				for (int i = 1; i <= 4; i++) {
					double crest = i * 0.21 + 0.03 * Math.sin(u * 9 + time * 2.2 + i * 1.7);
					double gap = v - crest;
					if (Math.abs(gap) < 0.022) water = 0xFFE8FBFF;
					else if (gap > 0 && gap < 0.09) water = Ui.mix(water, 0xFF0A2460, 0.35F);
				}
				yield water;
			}
			case 7 -> {
				float bolt = cover(u, v, (ex, ey) -> inside(ex, ey, BOLT_SHAPE));
				double strike = Math.pow(Math.max(0, Math.sin(time * 2.3)), 12);
				int sky = Ui.mix(Ui.mix(0xFF23263A, 0xFF0E0F18, down), 0xFF5A6298, (float) (strike * 0.7));
				yield Ui.mix(sky, Ui.mix(0xFFFFD83D, 0xFFFFFFFF, (float) strike), bolt);
			}
			case 8 -> {
				double beat = 1 + 0.10 * Math.pow(Math.max(0, Math.sin(time * 4.2)), 4);
				float heart = cover(u, v, (ex, ey) -> {
					double hx = ex / (0.30 * beat);
					double hy = -(ey + 0.1) / (0.32 * beat);
					double base = hx * hx + hy * hy - 1;
					return base * base * base - hx * hx * hy * hy * hy < 0;
				});
				yield Ui.mix(Ui.mix(0xFF3A0C16, 0xFF18050A, down), Ui.mix(0xFFFF4D6D, 0xFFC0143C, down), heart);
			}
			case 9 -> shine((col / 4 + row / 4) % 2 == 0 ? Ui.accent() : 0xFF14161F, u, v, time);
			default -> {
				float disc = cover(u, v, (ex, ey) -> Math.hypot(ex, ey + 0.12) < 0.38);
				float light = cover(u, v, (ex, ey) -> {
					double x0 = ex / 0.38;
					double y0 = -(ey + 0.12) / 0.38;
					if (x0 * x0 + y0 * y0 >= 1) return false;
					double upper = Math.hypot(x0, y0 - 0.5);
					double lower = Math.hypot(x0, y0 + 0.5);
					if (upper < 0.17) return false;
					if (lower < 0.17) return true;
					return upper < 0.5 || lower >= 0.5 && x0 > 0;
				});
				int cloth = Ui.mix(Ui.mix(0xFF4A4A4A, 0xFF262626, down), 0xFF050505, disc);
				yield Ui.mix(cloth, 0xFFF4F4F4, light);
			}
		};
		// A stitched hem gives the cloth an edge.
		return edge && style != 2 ? Ui.mix(color, 0xFF000000, 0.3F) : color;
	}

	private static final double[][] BOLT_SHAPE = {
			{0.15, -0.60}, {-0.23, 0.07}, {-0.02, 0.07}, {-0.16, 0.56}, {0.24, -0.12}, {0.04, -0.12}};

	private interface Area {
		boolean has(double x, double y);
	}

	/** How much of one cape square lies inside a shape, so its edges come out smooth. */
	private static float cover(double u, double v, Area area) {
		int hits = 0;
		for (int i = 0; i < 4; i++) {
			double su = u + (i % 2 == 0 ? -0.25 : 0.25) / CAPE_COLS;
			double sv = v + (i < 2 ? -0.25 : 0.25) / CAPE_ROWS;
			if (area.has(su - 0.5, (sv - 0.5) * 1.98)) hits++;
		}
		return hits / 4.0F;
	}

	private static boolean inside(double x, double y, double[][] shape) {
		boolean in = false;
		for (int i = 0, j = shape.length - 1; i < shape.length; j = i++) {
			if (shape[i][1] > y != shape[j][1] > y
					&& x < (shape[j][0] - shape[i][0]) * (y - shape[i][1]) / (shape[j][1] - shape[i][1]) + shape[i][0]) in = !in;
		}
		return in;
	}

	/** A band of light that slides across every few seconds. */
	private static int shine(int color, double u, double v, double time) {
		double across = (time * 0.45) % 3.2 - 0.6;
		double d = u * 0.6 + v - across;
		return Ui.mix(color, 0xFFFFFFFF, (float) (0.5 * Math.exp(-d * d * 90)));
	}

	/** Smooth random values from 0 to 1. */
	private static double noise(double x, double y) {
		int ix = (int) Math.floor(x);
		int iy = (int) Math.floor(y);
		double fx = x - ix;
		double fy = y - iy;
		fx = fx * fx * (3 - 2 * fx);
		fy = fy * fy * (3 - 2 * fy);
		double top = MathHelper.lerp(fx, grain(ix, iy), grain(ix + 1, iy));
		double bottom = MathHelper.lerp(fx, grain(ix, iy + 1), grain(ix + 1, iy + 1));
		return MathHelper.lerp(fy, top, bottom);
	}

	private static double grain(int x, int y) {
		int n = x * 374761393 + y * 668265263;
		n = (n ^ n >>> 13) * 1274126177;
		return ((n ^ n >>> 16) & 0xFFFF) / 65535.0;
	}

	private static final ClothCape WORLD_CLOTH = new ClothCape(1);
	private static final ClothCape PREVIEW_CLOTH = new ClothCape(2);

	/**
	 * A cape of real cloth. {@code travel} is how far you have walked when you are only walking on
	 * the spot, as in the preview; in the world your own movement swings it.
	 */
	static void cape(Surface target, Frame body, int style, boolean sneaking, double back, double speed, double time,
					 boolean preview, double travel) {
		surface = target;
		ClothCape cloth = preview ? PREVIEW_CLOTH : WORLD_CLOTH;
		double lean = sneaking ? 0.4 : 0.0;
		Vec3d foot = body.at(0, 0, 0);
		Vec3d right = body.at(1, 0, 0).subtract(foot);
		Vec3d behind = body.at(0, 0, 1).subtract(foot);
		Vec3d below = new Vec3d(0, -1, 0);
		// Sneaking tips the shoulders forward, and the cape with them.
		Vec3d down = below.multiply(Math.cos(lean)).add(behind.multiply(Math.sin(lean)));
		Vec3d out = behind.multiply(Math.cos(lean)).subtract(below.multiply(Math.sin(lean)));
		Vec3d top = body.at(0, 1.40, back + (sneaking ? 0.22 : 0.0));

		Vec3d origin = top.subtract(behind.multiply(travel));
		cloth.frame(new Matrix3f(
				(float) right.x, (float) right.y, (float) right.z,
				(float) down.x, (float) down.y, (float) down.z,
				(float) out.x, (float) out.y, (float) out.z), origin.x, origin.y, origin.z);
		cloth.simulate((float) (Math.min(1.0, speed / 7.0) * 0.5));

		Vector3f local = new Vector3f();
		Vec3d[][] points = new Vec3d[CAPE_ROWS + 1][CAPE_COLS + 1];
		for (int row = 0; row <= CAPE_ROWS; row++) {
			for (int col = 0; col <= CAPE_COLS; col++) {
				cloth.point(col / (double) CAPE_COLS, row / (double) CAPE_ROWS, local);
				points[row][col] = top.add(right.multiply(local.x * 0.8)).add(down.multiply(local.y * 0.95))
						.add(out.multiply(local.z - ClothCape.BACK));
			}
		}
		for (int row = 0; row < CAPE_ROWS; row++) {
			for (int col = 0; col < CAPE_COLS; col++) {
				// Folds facing up catch the light and folds facing down fall into shadow.
				cloth.normal((col + 0.5) / CAPE_COLS, (row + 0.5) / CAPE_ROWS, local);
				double shade = Math.clamp(-local.y * 0.45 + local.x * 0.18, -0.30, 0.24);
				int color = capeColor(style, col, row, time);
				color = shade > 0 ? Ui.mix(color, 0xFFFFFFFF, (float) shade * 0.7F) : Ui.mix(color, 0xFF000000, (float) -shade);
				quad(points[row][col], points[row][col + 1], points[row + 1][col + 1], points[row + 1][col], color);
			}
		}
	}

	// ------------------------------------------------------------ wings

	/** One wing's shape at a moment. Points are measured outward and upward from the shoulder. */
	private record Pose(Frame body, int side, double inner, double outer, double lift) {
		/** Where the wing bends, so the far half can lag behind the near one. */
		private static final double BEND = 0.46;

		Vec3d at(double out, double up, double layer) {
			double x;
			double z;
			if (out <= BEND) {
				x = out * Math.cos(inner);
				z = out * Math.sin(inner);
			} else {
				x = BEND * Math.cos(inner) + (out - BEND) * Math.cos(outer);
				z = BEND * Math.sin(inner) + (out - BEND) * Math.sin(outer);
			}
			double size = ZenConfig.wingSize();
			return body.at(side * (0.07 + x * size), 1.28 + (up + out * lift) * size, 0.21 + layer + z * size * 0.7);
		}
	}

	static void wings(Surface target, Frame body, int style, double speed, double time) {
		surface = target;
		// A slow beat, deeper while you are moving.
		double deep = 1 + Math.min(speed, 7) / 14;
		double beat = time * 2.7;
		for (int side = -1; side <= 1; side += 2) {
			Pose pose = new Pose(body, side, 0.38 + 0.22 * deep * stroke(beat), 0.46 + 0.42 * deep * stroke(beat - 0.85),
					0.10 * deep * stroke(beat - 0.45));
			switch (style) {
				case 3 -> demon(pose);
				case 4 -> butterfly(new Pose(body, side, 0.30 + 0.55 * Math.sin(time * 3.4), 0.30 + 0.55 * Math.sin(time * 3.4),
						0.04 * Math.sin(time * 3.4 - 1)), time);
				case 5 -> fairy(new Pose(body, side, 0.45 + 0.28 * Math.sin(time * 9), 0.45 + 0.30 * Math.sin(time * 9 - 0.5),
						0.02 * Math.sin(time * 9)), time);
				case 7 -> crystal(pose, time);
				default -> feathered(pose, style, time);
			}
		}
	}

	/**
	 * A wingbeat from -1 to 1 that rises gently and comes down hard, from Velo Client's wings
	 * (MIT, see assets/zen/licenses/velo-client.txt).
	 */
	private static double stroke(double angle) {
		double turn = angle / (Math.PI * 2);
		turn -= Math.floor(turn);
		double x = turn < 0.7 ? turn / 0.7 : 1 - (turn - 0.7) / 0.3;
		return x * x * (3 - 2 * x) * 2 - 1;
	}

	private static double[] mixPoint(double[] a, double[] b, double t) {
		return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t};
	}

	/** A point along the top of a feathered wing, from the shoulder at 0 to the tip at 1. */
	private static double[] bone(double t) {
		double[][] path = {{0.0, 0.04}, {0.44, 0.34}, {0.80, 0.42}, {1.14, 0.30}};
		double at = Math.clamp(t, 0.0, 0.999) * (path.length - 1);
		int i = (int) at;
		return mixPoint(path[i], path[i + 1], at - i);
	}

	/** A flat strip from one point to another, narrowing as it goes. */
	private static void strip(Pose pose, double[] from, double[] to, double wide, double narrow, double layer, int color) {
		double dx = to[0] - from[0];
		double dy = to[1] - from[1];
		double length = Math.max(1.0e-4, Math.hypot(dx, dy));
		double nx = -dy / length;
		double ny = dx / length;
		quad(pose.at(from[0] + nx * wide / 2, from[1] + ny * wide / 2, layer), pose.at(to[0] + nx * narrow / 2, to[1] + ny * narrow / 2, layer),
				pose.at(to[0] - nx * narrow / 2, to[1] - ny * narrow / 2, layer), pose.at(from[0] - nx * wide / 2, from[1] - ny * wide / 2, layer),
				color);
	}

	/** One feather: a rounded blade with a pale quill down the middle. */
	private static void feather(Pose pose, double[] root, double degrees, double length, double width, double layer,
								int base, int tip) {
		double angle = Math.toRadians(degrees);
		double dx = Math.cos(angle);
		double dy = Math.sin(angle);
		double nx = -dy;
		double ny = dx;
		double[][] cuts = {{0.0, 0.32}, {0.45, 0.52}, {0.80, 0.42}, {1.0, 0.06}};
		for (int i = 0; i < cuts.length - 1; i++) {
			double a = cuts[i][0] * length;
			double b = cuts[i + 1][0] * length;
			double wa = cuts[i][1] * width;
			double wb = cuts[i + 1][1] * width;
			int color = Ui.mix(base, tip, i / 2.0F);
			quad(pose.at(root[0] + dx * a + nx * wa, root[1] + dy * a + ny * wa, layer),
					pose.at(root[0] + dx * b + nx * wb, root[1] + dy * b + ny * wb, layer),
					pose.at(root[0] + dx * b - nx * wb, root[1] + dy * b - ny * wb, layer),
					pose.at(root[0] + dx * a - nx * wa, root[1] + dy * a - ny * wa, layer),
					// Alternate sides differ a little, so neighbours stand apart.
					Ui.mix(color, 0xFF000000, 0.04F));
		}
		strip(pose, root, new double[]{root[0] + dx * length * 0.82, root[1] + dy * length * 0.82}, width * 0.10, 0.003,
				layer + 0.003, Ui.mix(base, 0xFFFFFFFF, 0.45F));
	}

	private static void feathered(Pose pose, int style, double time) {
		// Short feathers on top, the middle row under them and the long flight feathers behind.
		int top;
		int middle;
		int tip;
		switch (style) {
			case 1 -> {
				top = 0xFF453A62;
				middle = 0xFF221C34;
				tip = 0xFF8F45D8;
			}
			case 2 -> {
				top = Ui.mix(Ui.accent(), 0xFFFFFFFF, 0.55F);
				middle = Ui.accent();
				tip = Ui.accentDeep();
			}
			case 6 -> {
				top = 0xFFFFF0A0;
				middle = 0xFFFF9A1F;
				tip = 0xFFD8231A;
			}
			default -> {
				top = 0xFFFFFFFF;
				middle = 0xFFF0F4FF;
				tip = 0xFFB9CAEF;
			}
		}
		boolean fire = style == 6;
		for (int i = 0; i < 9; i++) {
			double t = i / 8.0;
			double flicker = fire ? 1 + 0.10 * Math.sin(time * 9 + i * 1.7) : 1;
			feather(pose, bone(0.62 + 0.38 * t), -86 + 74 * t, (0.74 - 0.26 * t * t) * flicker, 0.16,
					0.0012 * i, middle, fire ? Ui.mix(tip, middle, (float) (0.3 + 0.3 * Math.sin(time * 7 + i))) : tip);
		}
		for (int i = 0; i < 8; i++) {
			double t = i / 8.0;
			double flicker = fire ? 1 + 0.10 * Math.sin(time * 8 + i * 2.3) : 1;
			feather(pose, bone(0.66 * t), -102 + 14 * t, (0.40 + 0.28 * t) * flicker, 0.17, 0.014 + 0.0012 * i, middle,
					Ui.mix(middle, tip, 0.75F));
		}
		for (int i = 0; i < 11; i++) {
			double t = i / 10.0;
			double[] root = bone(0.90 * t);
			root[1] -= 0.02;
			feather(pose, root, -100 + 58 * t, 0.29 - 0.05 * t, 0.13, 0.028 + 0.0008 * i, top, Ui.mix(top, middle, 0.8F));
		}
		for (int i = 0; i < 8; i++) {
			double t = i / 7.0;
			feather(pose, bone(0.86 * t), -112 + 66 * t, 0.14, 0.10, 0.040 + 0.0008 * i, Ui.mix(top, 0xFFFFFFFF, 0.3F), top);
		}
		for (int i = 0; i < 6; i++) {
			strip(pose, bone(i / 6.0), bone((i + 1) / 6.0), 0.075 - 0.009 * i, 0.066 - 0.009 * i, 0.05, top);
		}
	}

	private static void demon(Pose pose) {
		double[] root = {0.0, 0.04};
		double[] elbow = {0.42, 0.46};
		double[] wrist = {0.70, 0.52};
		// The fingers' tips, ending where the skin joins your back.
		double[][] tips = {{1.36, 0.66}, {1.24, 0.02}, {0.92, -0.34}, {0.46, -0.44}, {0.04, -0.20}};
		int deep = 0xFF3A0912;
		int red = 0xFF9C1830;
		for (int i = 0; i < tips.length - 1; i++) {
			double[] a = tips[i];
			double[] b = tips[i + 1];
			// The skin between two fingers hangs in a curve toward the wrist.
			double[] pull = mixPoint(mixPoint(a, b, 0.5), wrist, 0.32);
			double[] last = a;
			for (int step = 1; step <= 5; step++) {
				double t = step / 5.0;
				double[] next = mixPoint(mixPoint(a, pull, t), mixPoint(pull, b, t), t);
				double[] near = mixPoint(wrist, last, 0.55);
				double[] nearNext = mixPoint(wrist, next, 0.55);
				quad(pose.at(wrist[0], wrist[1], 0), pose.at(near[0], near[1], 0), pose.at(nearNext[0], nearNext[1], 0),
						pose.at(wrist[0], wrist[1], 0), Ui.mix(deep, 0xFF000000, i % 2 * 0.18F));
				quad(pose.at(near[0], near[1], 0), pose.at(last[0], last[1], 0), pose.at(next[0], next[1], 0),
						pose.at(nearNext[0], nearNext[1], 0), Ui.mix(Ui.mix(deep, red, 0.75F), 0xFF000000, i % 2 * 0.16F));
				last = next;
			}
		}
		double[] join = tips[tips.length - 1];
		quad(pose.at(wrist[0], wrist[1], -0.002), pose.at(join[0], join[1], -0.002), pose.at(root[0], root[1], -0.002),
				pose.at(elbow[0], elbow[1], -0.002), Ui.mix(deep, red, 0.3F));
		int bone = 0xFF1C0A10;
		strip(pose, root, elbow, 0.10, 0.07, 0.012, bone);
		strip(pose, elbow, wrist, 0.07, 0.055, 0.013, bone);
		for (int i = 0; i < 4; i++) strip(pose, wrist, tips[i], 0.045, 0.006, 0.014 + i * 0.001, bone);
		strip(pose, wrist, new double[]{wrist[0] + 0.02, wrist[1] + 0.20}, 0.06, 0.004, 0.02, 0xFFE8D8C8);
	}

	/** A filled outline drawn from a point inside it, scaled about that point. */
	private static void fan(Pose pose, double[] centre, double[][] edge, double scale, double layer, int color) {
		for (int i = 0; i < edge.length; i++) {
			double[] a = mixPoint(centre, edge[i], scale);
			double[] b = mixPoint(centre, edge[(i + 1) % edge.length], scale);
			quad(pose.at(centre[0], centre[1], layer), pose.at(a[0], a[1], layer), pose.at(b[0], b[1], layer),
					pose.at(centre[0], centre[1], layer), color);
		}
	}

	private static void butterfly(Pose pose, double time) {
		double[][] upper = {{0.02, 0.04}, {0.16, 0.44}, {0.42, 0.72}, {0.74, 0.86}, {1.02, 0.80}, {1.12, 0.58},
				{1.02, 0.30}, {0.76, 0.10}, {0.40, 0.00}, {0.04, -0.03}};
		double[][] lower = {{0.02, -0.02}, {0.40, -0.05}, {0.70, -0.18}, {0.78, -0.42}, {0.66, -0.62}, {0.46, -0.66},
				{0.26, -0.50}, {0.09, -0.26}};
		for (int part = 0; part < 2; part++) {
			double[][] shape = part == 0 ? upper : lower;
			double[] middle = part == 0 ? new double[]{0.50, 0.34} : new double[]{0.38, -0.30};
			double layer = part * 0.003;
			fan(pose, middle, shape, 1.0, layer, 0xFF160E08);
			fan(pose, middle, shape, 0.84, layer + 0.003, 0xFFE8450F);
			fan(pose, middle, shape, 0.52, layer + 0.006, 0xFFFFC02E);
			double[] root = {0.03, 0.0};
			for (int i = 1; i < shape.length - 1; i += 2) {
				strip(pose, root, mixPoint(middle, shape[i], 0.86), 0.028, 0.006, layer + 0.009, 0xFF2A180A);
			}
			for (int i = 1; i < shape.length - 1; i++) {
				double[] dot = mixPoint(middle, shape[i], 0.92);
				double s = 0.022 + 0.006 * Math.sin(time * 3 + i);
				quad(pose.at(dot[0], dot[1] + s, layer + 0.011), pose.at(dot[0] + s, dot[1], layer + 0.011),
						pose.at(dot[0], dot[1] - s, layer + 0.011), pose.at(dot[0] - s, dot[1], layer + 0.011), 0xFFFFF6E0);
			}
		}
		strip(pose, new double[]{0.03, -0.20}, new double[]{0.03, 0.14}, 0.06, 0.04, 0.02, 0xFF160E08);
	}

	private static void fairy(Pose pose, double time) {
		double[][] upper = {{0.02, 0.03}, {0.20, 0.42}, {0.52, 0.74}, {0.90, 0.92}, {1.04, 0.80}, {0.86, 0.46}, {0.48, 0.14}};
		double[][] lower = {{0.02, 0.0}, {0.38, -0.04}, {0.68, -0.24}, {0.74, -0.50}, {0.52, -0.54}, {0.22, -0.32}};
		for (int part = 0; part < 2; part++) {
			double[][] shape = part == 0 ? upper : lower;
			double[] middle = part == 0 ? new double[]{0.52, 0.44} : new double[]{0.40, -0.24};
			double layer = part * 0.003;
			float hue = (float) (0.62 + 0.16 * Math.sin(time * 1.1 + part * 2));
			int glow = 0xFF000000 | MathHelper.hsvToRgb(hue, 0.45F, 1.0F);
			fan(pose, middle, shape, 1.0, layer, Ui.withAlpha(glow, 0.55F));
			fan(pose, middle, shape, 0.62, layer + 0.003, Ui.withAlpha(0xFFFFFF, 0.55F));
			for (int i = 1; i < shape.length; i++) {
				strip(pose, shape[0], mixPoint(shape[0], shape[i], 0.94), 0.020, 0.003, layer + 0.006, 0xE6FFFFFF);
				strip(pose, shape[i - 1], shape[i], 0.014, 0.014, layer + 0.006, Ui.withAlpha(glow, 0.95F));
			}
		}
	}

	private static void crystal(Pose pose, double time) {
		for (int i = 0; i < 6; i++) {
			double angle = Math.toRadians(52 - i * 25);
			double bob = 0.035 * Math.sin(time * 2.2 + i * 1.1);
			double dx = Math.cos(angle);
			double dy = Math.sin(angle);
			double start = 0.24 + bob;
			double length = 1.02 - 0.09 * i - (i % 2) * 0.10;
			double width = 0.085;
			double[] base = {dx * start, dy * start + 0.06};
			double[] end = {dx * (start + length), dy * (start + length) + 0.06};
			double[] middle = mixPoint(base, end, 0.38);
			double[] left = {middle[0] - dy * width, middle[1] + dx * width};
			double[] right = {middle[0] + dy * width, middle[1] - dx * width};
			float glint = (float) (0.5 + 0.5 * Math.sin(time * 2.6 - i * 0.9));
			double layer = 0.004 * i;
			quad(pose.at(base[0], base[1], layer), pose.at(left[0], left[1], layer), pose.at(end[0], end[1], layer),
					pose.at(end[0], end[1], layer), Ui.mix(0xD8BFEFFF, 0xF0FFFFFF, glint));
			quad(pose.at(base[0], base[1], layer), pose.at(right[0], right[1], layer), pose.at(end[0], end[1], layer),
					pose.at(end[0], end[1], layer), Ui.mix(0xD83FA8E8, 0xE07AD8FF, glint));
		}
		double[] core = {0.14, 0.06};
		double s = 0.075;
		quad(pose.at(core[0], core[1] + s, 0.03), pose.at(core[0] + s, core[1], 0.03), pose.at(core[0], core[1] - s, 0.03),
				pose.at(core[0] - s, core[1], 0.03), 0xF0E6FBFF);
	}

	// ------------------------------------------------------------ hats and halos

	/** Hats that sit beside the head can be hidden by it; the rest are always above. */
	static boolean hatBesideHead(int style) {
		return style == 4 || style == 5 || style == 7;
	}

	private static Vec3d around(Frame head, double radius, double up, int step) {
		double angle = step * Math.PI * 2 / SIDES;
		return head.at(Math.cos(angle) * radius, up, Math.sin(angle) * radius);
	}

	/** A round slice between two heights. */
	private static void ring(Frame head, double low, double lowRadius, double high, double highRadius, IntUnaryOperator color) {
		for (int i = 0; i < SIDES; i++) {
			quad(around(head, lowRadius, low, i), around(head, lowRadius, low, i + 1),
					around(head, highRadius, high, i + 1), around(head, highRadius, high, i), color.applyAsInt(i));
		}
	}

	/** The same, in one colour, shaded a little around the back. */
	private static void band(Frame head, double low, double lowRadius, double high, double highRadius, int color) {
		ring(head, low, lowRadius, high, highRadius,
				i -> Ui.mix(color, 0xFF000000, (float) (0.18 + 0.18 * Math.cos(i * Math.PI * 2 / SIDES))));
	}

	private static void box(Frame head, double x0, double x1, double y0, double y1, double z0, double z1, int color, int lid) {
		int dim = Ui.mix(color, 0xFF000000, 0.25F);
		quad(head.at(x0, y1, z0), head.at(x1, y1, z0), head.at(x1, y0, z0), head.at(x0, y0, z0), color);
		quad(head.at(x1, y1, z1), head.at(x0, y1, z1), head.at(x0, y0, z1), head.at(x1, y0, z1), color);
		quad(head.at(x0, y1, z1), head.at(x0, y1, z0), head.at(x0, y0, z0), head.at(x0, y0, z1), dim);
		quad(head.at(x1, y1, z0), head.at(x1, y1, z1), head.at(x1, y0, z1), head.at(x1, y0, z0), dim);
		quad(head.at(x0, y1, z1), head.at(x1, y1, z1), head.at(x1, y1, z0), head.at(x0, y1, z0), lid);
	}

	static void hat(Surface target, Frame head, int style) {
		surface = target;
		double base = 1.89;
		switch (style) {
			case 0 -> {
				band(head, base, 0.45, base, 0.27, 0xFF23232C);
				band(head, base, 0.27, base + 0.09, 0.27, Ui.accent());
				band(head, base + 0.09, 0.27, base + 0.42, 0.27, 0xFF2C2C38);
				band(head, base + 0.42, 0.27, base + 0.42, 0.0, 0xFF34343F);
			}
			case 1 -> {
				band(head, base - 0.04, 0.30, base + 0.09, 0.31, 0xFFF4C542);
				for (int i = 0; i < SIDES; i += 2) {
					Vec3d tip = around(head, 0.33, base + 0.26, i + 1);
					quad(around(head, 0.31, base + 0.09, i), around(head, 0.31, base + 0.09, i + 2), tip, tip, 0xFFFFD95E);
				}
			}
			case 2 -> {
				for (int i = 0; i < 5; i++) {
					band(head, base + i * 0.1, 0.25 * (1 - i / 5.0), base + (i + 1) * 0.1, 0.25 * (1 - (i + 1) / 5.0),
							i % 2 == 0 ? Ui.accent() : 0xFFFFF2F8);
				}
			}
			case 3 -> {
				band(head, base, 0.48, base, 0.24, 0xFF3A2378);
				band(head, base, 0.25, base + 0.08, 0.22, 0xFFF4C542);
				for (int i = 0; i < 5; i++) {
					double low = base + 0.08 + i * 0.11;
					band(head, low, 0.22 * (1 - i / 5.0), low + 0.11, 0.22 * (1 - (i + 1) / 5.0), 0xFF4B2E9E);
				}
			}
			case 4 -> {
				for (int side = -1; side <= 1; side += 2) ear(head, side);
			}
			case 5 -> {
				for (int side = -1; side <= 1; side += 2) horn(head, side);
			}
			case 6 -> {
				band(head, 1.82, 0.32, 1.90, 0.32, 0xFFF4F6FB);
				band(head, 1.90, 0.31, 2.02, 0.27, 0xFFD32F45);
				band(head, 2.02, 0.27, 2.11, 0.17, 0xFFD32F45);
				band(head, 2.11, 0.17, 2.15, 0.0, 0xFFD32F45);
				box(head, -0.07, 0.07, 2.13, 2.26, -0.07, 0.07, 0xFFF4F6FB, 0xFFFFFFFF);
			}
			case 7 -> {
				int steps = 12;
				for (int i = 0; i < steps; i++) {
					double a = i * Math.PI / steps;
					double b = (i + 1) * Math.PI / steps;
					Vec3d p = head.at(Math.cos(a) * 0.30, 1.66 + Math.sin(a) * 0.30, -0.04);
					Vec3d q = head.at(Math.cos(b) * 0.30, 1.66 + Math.sin(b) * 0.30, -0.04);
					quad(p, q, head.at(Math.cos(b) * 0.30, 1.66 + Math.sin(b) * 0.30, 0.04),
							head.at(Math.cos(a) * 0.30, 1.66 + Math.sin(a) * 0.30, 0.04), 0xFF2A2D38);
				}
				box(head, -0.35, -0.27, 1.54, 1.76, -0.08, 0.08, Ui.accent(), Ui.accentDeep());
				box(head, 0.27, 0.35, 1.54, 1.76, -0.08, 0.08, Ui.accent(), Ui.accentDeep());
			}
			default -> {
				band(head, base - 0.03, 0.30, base + 0.02, 0.30, 0xFF3E9B4F);
				int[] petals = {0xFFFF8FC0, 0xFFFFE066, 0xFFFFFFFF, 0xFF8FB8FF};
				for (int i = 0; i < SIDES; i += 2) {
					double angle = i * Math.PI * 2 / SIDES;
					double x = Math.cos(angle) * 0.31;
					double z = Math.sin(angle) * 0.31;
					box(head, x - 0.045, x + 0.045, base - 0.03, base + 0.07, z - 0.045, z + 0.045, petals[i / 2 % 4],
							petals[i / 2 % 4]);
				}
			}
		}
	}

	private static void ear(Frame head, int side) {
		Vec3d tip = head.at(side * 0.21, 2.11, 0);
		Vec3d innerFront = head.at(side * 0.06, 1.87, -0.05);
		Vec3d outerFront = head.at(side * 0.26, 1.87, -0.05);
		Vec3d innerBack = head.at(side * 0.06, 1.87, 0.05);
		Vec3d outerBack = head.at(side * 0.26, 1.87, 0.05);
		quad(innerFront, outerFront, tip, tip, 0xFF2E2E38);
		quad(innerBack, outerBack, tip, tip, 0xFF25252E);
		quad(innerFront, innerBack, tip, tip, 0xFF1D1D25);
		quad(outerFront, outerBack, tip, tip, 0xFF1D1D25);
		Vec3d pink = head.at(side * 0.19, 2.03, -0.032);
		quad(head.at(side * 0.11, 1.90, -0.058), head.at(side * 0.22, 1.90, -0.058), pink, pink, 0xFFFF9EC4);
	}

	private static void horn(Frame head, int side) {
		// Out, up and how thick, from the root to the point.
		double[][] path = {{0.17, 1.80, 0.065}, {0.31, 1.89, 0.050}, {0.37, 2.03, 0.033}, {0.33, 2.18, 0.004}};
		for (int i = 0; i < path.length - 1; i++) {
			double[] a = path[i];
			double[] b = path[i + 1];
			int color = Ui.mix(0xFF9C2233, 0xFF2A0A0E, i / 2.0F);
			for (int face = 0; face < 4; face++) {
				quad(corner(head, side, a, face), corner(head, side, a, face + 1),
						corner(head, side, b, face + 1), corner(head, side, b, face),
						Ui.mix(color, 0xFF000000, face % 2 * 0.22F));
			}
		}
	}

	private static Vec3d corner(Frame head, int side, double[] point, int index) {
		int i = index % 4;
		double out = i == 0 || i == 3 ? -point[2] : point[2];
		double back = i < 2 ? -point[2] : point[2];
		return head.at(side * (point[0] + out), point[1], back);
	}

	/** Raised to clear whatever hat is on. */
	static double haloHeight() {
		if (!ZenConfig.isOn(Feature.HAT)) return 2.08;
		return switch (ZenConfig.hatStyle()) {
			case 0, 2 -> 2.42;
			case 3 -> 2.62;
			case 4, 5, 6 -> 2.34;
			default -> 2.14;
		};
	}

	static void halo(Surface target, Frame head, int style, double height) {
		surface = target;
		double bob = height + 0.03 * Math.sin(System.currentTimeMillis() / 500.0);
		IntUnaryOperator color = switch (style) {
			case 1 -> i -> 0xFFA8E8FF;
			case 2 -> i -> 0xFFFF9EC4;
			case 3 -> i -> 0xFF000000 | MathHelper.hsvToRgb(i / (float) SIDES, 0.65F, 1.0F);
			case 4 -> i -> Ui.accent();
			default -> i -> 0xFFFFE27A;
		};
		ring(head, bob, 0.34, bob, 0.24, color);
		ring(head, bob - 0.02, 0.34, bob + 0.02, 0.34, i -> Ui.mix(color.applyAsInt(i), 0xFFFFFFFF, 0.45F));
	}

	// ------------------------------------------------------------ glasses, masks and pets

	/** A flat plate in front of the face. */
	private static void plate(Frame head, double x0, double x1, double y0, double y1, int color) {
		quad(head.at(x0, y1, -0.285), head.at(x1, y1, -0.285), head.at(x1, y0, -0.285), head.at(x0, y0, -0.285), color);
	}

	/** Round the sides of the head, from the face back past the ears. */
	private static void arms(Frame head, double y0, double y1, int color) {
		for (int side = -1; side <= 1; side += 2) {
			double x = side * 0.275;
			quad(head.at(x, y1, -0.285), head.at(x, y1, 0.02), head.at(x, y0, 0.02), head.at(x, y0, -0.285), color);
		}
	}

	static void face(Surface target, Frame head, int style) {
		surface = target;
		switch (style) {
			case 0 -> {
				plate(head, -0.22, -0.03, 1.56, 1.66, 0xFF101218);
				plate(head, 0.03, 0.22, 1.56, 1.66, 0xFF101218);
				plate(head, -0.275, 0.275, 1.645, 1.67, 0xFF101218);
				arms(head, 1.645, 1.67, 0xFF101218);
			}
			case 1 -> {
				for (int side = -1; side <= 1; side += 2) {
					double x = side * 0.125;
					plate(head, x - 0.09, x + 0.09, 1.65, 1.675, 0xFFF4C542);
					plate(head, x - 0.09, x + 0.09, 1.545, 1.57, 0xFFF4C542);
					plate(head, x - 0.09, x - 0.065, 1.545, 1.675, 0xFFF4C542);
					plate(head, x + 0.065, x + 0.09, 1.545, 1.675, 0xFFF4C542);
				}
				plate(head, -0.035, 0.035, 1.62, 1.64, 0xFFF4C542);
				arms(head, 1.62, 1.64, 0xFFF4C542);
			}
			case 2 -> {
				plate(head, -0.25, 0.25, 1.53, 1.69, 0xFFF4F6FB);
				quad(head.at(-0.21, 1.66, -0.29), head.at(-0.03, 1.66, -0.29), head.at(-0.03, 1.56, -0.29), head.at(-0.21, 1.56, -0.29), 0xFFE0334A);
				quad(head.at(0.03, 1.66, -0.29), head.at(0.21, 1.66, -0.29), head.at(0.21, 1.56, -0.29), head.at(0.03, 1.56, -0.29), 0xFF2F8BE8);
				arms(head, 1.63, 1.67, 0xFFF4F6FB);
			}
			case 3 -> {
				plate(head, -0.275, 0.275, 1.55, 1.68, Ui.accent());
				plate(head, -0.20, 0.06, 1.645, 1.665, 0xFFFFFFFF);
				arms(head, 1.55, 1.68, Ui.accentDeep());
			}
			case 4 -> {
				plate(head, -0.275, 0.275, 1.40, 1.555, 0xFF23232C);
				arms(head, 1.40, 1.555, 0xFF181820);
			}
			case 5 -> {
				plate(head, -0.25, 0.25, 1.46, 1.70, 0xFFF4F6FB);
				for (int side = -1; side <= 1; side += 2) {
					quad(head.at(side * 0.04, 1.64, -0.29), head.at(side * 0.19, 1.66, -0.29), head.at(side * 0.17, 1.61, -0.29),
							head.at(side * 0.06, 1.60, -0.29), 0xFF23232C);
					quad(head.at(side * 0.08, 1.70, -0.29), head.at(side * 0.25, 1.82, -0.29), head.at(side * 0.25, 1.70, -0.29),
							head.at(side * 0.25, 1.70, -0.29), 0xFFD9432F);
				}
				quad(head.at(-0.05, 1.52, -0.29), head.at(0.05, 1.52, -0.29), head.at(0, 1.47, -0.29), head.at(0, 1.47, -0.29), 0xFFD9432F);
			}
			default -> box(head, -0.045, 0.045, 1.49, 1.58, -0.345, -0.27, 0xFFE0334A, 0xFFFF6B7A);
		}
	}

	/** Floats by your shoulder, bobbing gently. */
	static void pet(Surface target, Frame body, int style) {
		surface = target;
		double y = 1.30 + 0.07 * Math.sin(System.currentTimeMillis() / 420.0);
		double x = -0.78;
		int main = switch (style) {
			case 0 -> 0xFF72D35B;
			case 1 -> 0xFFEDF1FA;
			case 2 -> 0xFFFFC93C;
			case 3 -> 0xFFE08A3C;
			case 4 -> 0xFF6C3BB8;
			default -> Ui.accent();
		};
		if (style == 5) {
			box(body, x - 0.09, x + 0.09, y - 0.09, y + 0.09, -0.09, 0.09, main, 0xFFFFFFFF);
			for (int i = 0; i < 3; i++) {
				double turn = System.currentTimeMillis() / 500.0 + i * Math.PI * 2 / 3;
				double a = x + Math.cos(turn) * 0.19;
				double b = Math.sin(turn) * 0.19;
				box(body, a - 0.028, a + 0.028, y - 0.028, y + 0.028, b - 0.028, b + 0.028, 0xFFFFFFFF, 0xFFFFFFFF);
			}
			return;
		}
		box(body, x - 0.14, x + 0.14, y - 0.12, y + 0.14, -0.13, 0.13, main, Ui.mix(main, 0xFFFFFFFF, 0.25F));
		for (int side = -1; side <= 1; side += 2) {
			double eye = x + side * 0.065;
			box(body, eye - 0.025, eye + 0.025, y + 0.02, y + 0.075, -0.15, -0.13, 0xFF14161F, 0xFF14161F);
		}
		switch (style) {
			case 1 -> {
				for (int i = -1; i <= 1; i++) {
					box(body, x + i * 0.095 - 0.035, x + i * 0.095 + 0.035, y - 0.19, y - 0.12, -0.05, 0.05, main, main);
				}
			}
			case 2 -> {
				box(body, x - 0.142, x + 0.142, y - 0.122, y + 0.142, 0.01, 0.06, 0xFF23232C, 0xFF23232C);
				for (int side = -1; side <= 1; side += 2) {
					double wing = y + 0.16 + 0.04 * Math.sin(System.currentTimeMillis() / 60.0);
					quad(body.at(x, y + 0.14, -0.04), body.at(x + side * 0.20, wing + 0.04, -0.07),
							body.at(x + side * 0.20, wing + 0.04, 0.09), body.at(x, y + 0.14, 0.06), 0xCCE8F4FF);
				}
			}
			case 3 -> {
				for (int side = -1; side <= 1; side += 2) {
					Vec3d tip = body.at(x + side * 0.11, y + 0.25, -0.02);
					quad(body.at(x + side * 0.03, y + 0.14, -0.07), body.at(x + side * 0.14, y + 0.14, -0.07), tip, tip, main);
				}
				box(body, x - 0.03, x + 0.03, y - 0.06, y + 0.14, 0.13, 0.19, main, main);
			}
			case 4 -> {
				double lift = 0.09 * Math.sin(System.currentTimeMillis() / 180.0);
				for (int side = -1; side <= 1; side += 2) {
					quad(body.at(x + side * 0.14, y + 0.06, 0.02), body.at(x + side * 0.38, y + 0.20 + lift, 0.06),
							body.at(x + side * 0.30, y - 0.02 + lift, 0.06), body.at(x + side * 0.14, y - 0.04, 0.02), 0xFFB45CF0);
					box(body, x + side * 0.08 - 0.025, x + side * 0.08 + 0.025, y + 0.14, y + 0.22, -0.02, 0.03, 0xFFF4C542, 0xFFF4C542);
				}
			}
			default -> {
			}
		}
	}
}
