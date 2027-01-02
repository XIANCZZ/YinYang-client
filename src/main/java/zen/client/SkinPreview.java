package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * A turning model of your player with your own skin and the cosmetics that are switched on. It is
 * drawn by the menu itself, so it also works from the title screen.
 */
public final class SkinPreview {
	/** One skin pixel, in blocks. */
	private static final double PIXEL = 1.875 / 32;
	private static final double TILT = Math.toRadians(9);
	private static final Identifier TRIANGLE = Identifier.of("zen", "textures/gui/triangle.png");

	private static Supplier<SkinTextures> ownSkin;
	/** Degrees turned from facing you. */
	private static double angle = 150;
	private static boolean spinning = true;
	private static long lastFrame;

	private SkinPreview() {
	}

	/** Your own skin, in a world or not. */
	static SkinTextures ownSkin(MinecraftClient client) {
		if (client.player != null) return client.player.getSkin();
		if (ownSkin == null) ownSkin = client.getSkinProvider().supplySkinTextures(client.getGameProfile(), false);
		return ownSkin.get();
	}

	/** Turns the model by hand, which also stops it spinning. */
	static void turn(double degrees) {
		spinning = false;
		angle = (angle + degrees) % 360;
	}

	/** Holds the model at one angle, for the automatic tests. */
	public static void hold(double degrees) {
		spinning = false;
		angle = degrees;
	}

	/** A face or a flat piece, ready to draw: how near it is, and how. */
	private record Piece(double depth, Runnable draw) {
	}

	/** Model space to the screen: x is to your right as you look, y is up and z is toward you. */
	private record View(double cos, double sin, double tilt, double centerX, double baseY, double scale) {
		double depth(Vec3d point) {
			return point.y * Math.sin(tilt) + (-point.x * sin + point.z * cos) * Math.cos(tilt);
		}

		float x(Vec3d point) {
			return (float) (centerX + (point.x * cos + point.z * sin) * scale);
		}

		float y(Vec3d point) {
			return (float) (baseY - (point.y * Math.cos(tilt) - (-point.x * sin + point.z * cos) * Math.sin(tilt)) * scale);
		}
	}

	/** What the preview is showing off. */
	enum Mode {
		WEAR, TRAIL, HIT
	}

	static void draw(DrawContext context, double x, double y, double width, double height) {
		draw(context, x, y, width, height, Mode.WEAR);
	}

	/**
	 * In {@code TRAIL} you walk, seen from the side, with the trail behind you; in {@code HIT} you
	 * strike a practice dummy to show the burst.
	 */
	static void draw(DrawContext context, double x, double y, double width, double height, Mode mode) {
		long now = System.nanoTime();
		double seconds = Math.min(0.1, (now - lastFrame) / 1.0e9);
		lastFrame = now;
		if (spinning) angle = (angle + 35 * seconds) % 360;
		double time = Cosmetics.now();

		double radians = Math.toRadians(mode == Mode.WEAR ? angle : 90);
		double across = mode == Mode.TRAIL ? 2.6 : mode == Mode.HIT ? 2.7 : ZenConfig.isOn(Feature.PET) ? 2.1 : 1.55;
		double scale = Math.min((height - 10) / 2.75, width / across);
		double middle = x + width * (mode == Mode.TRAIL ? 0.70 : mode == Mode.HIT ? 0.28 : 0.5);
		View view = new View(Math.cos(radians), Math.sin(radians), TILT, middle, y + height / 2 + scale * 1.32, scale);

		SkinTextures skin = ownSkin(MinecraftClient.getInstance());

		List<Piece> behind = new ArrayList<>();
		List<Piece> body = new ArrayList<>();
		List<Piece> top = new ArrayList<>();
		Cosmetics.Frame frame = new Cosmetics.Frame(Vec3d.ZERO, 0, 0, 0);
		Cosmetics.Surface back = Cosmetics.lit(flat(context, view, behind));
		double speed = mode == Mode.TRAIL ? 4.5 : 0;
		if (ZenConfig.isOn(Feature.CAPE)) {
			Cosmetics.cape(cloth(context, view, behind, CapeArt.worn(ZenConfig.capeStyle())), frame, false, 0.16, speed, time,
					true, speed * time);
		}
		if (ZenConfig.isOn(Feature.WINGS)) Cosmetics.wings(back, frame, ZenConfig.wingStyle(), speed, time);
		if (ZenConfig.isOn(Feature.HAT)) {
			int style = ZenConfig.hatStyle();
			// Hats beside the head sort against it; the rest always sit on top.
			Cosmetics.hat(Cosmetics.lit(flat(context, view, Cosmetics.hatBesideHead(style) ? body : top)), frame, style);
		}
		if (ZenConfig.isOn(Feature.HALO)) {
			Cosmetics.halo(flat(context, view, top), frame, ZenConfig.haloStyle(), Cosmetics.haloHeight());
		}
		if (ZenConfig.isOn(Feature.FACE) && view.cos() > -0.2) Cosmetics.face(Cosmetics.lit(flat(context, view, body)), frame, ZenConfig.faceStyle());
		if (ZenConfig.isOn(Feature.PET)) Cosmetics.pet(Cosmetics.lit(flat(context, view, top)), frame, ZenConfig.petStyle());
		if (ZenConfig.isOn(Feature.AURA)) {
			Effects.aura(flat(context, view, top), Vec3d.ZERO, new Vec3d(view.cos(), 0, view.sin()), time, ZenConfig.auraStyle(), 1.0);
		}

		Vec3d right = new Vec3d(view.cos(), 0, view.sin());
		double swing = mode == Mode.TRAIL ? Math.sin(time * 8) * 0.7 : 0;
		double punch = 0;
		if (mode == Mode.HIT) {
			// The arm is out as the burst begins.
			double since = (time + 0.15) % Effects.PREVIEW_BEAT;
			if (since < 0.3) punch = -1.6 * Math.sin(since / 0.3 * Math.PI);
		}
		skin(context, view, body, skin.body().texturePath(), skin.model() == PlayerSkinType.SLIM, swing, punch);

		if (mode == Mode.TRAIL) {
			Effects.previewTrail(flat(context, view, top), new Vec3d(0, 0.05, -0.3), new Vec3d(0, 0, -1), right, time,
					ZenConfig.trailStyle(), 1.25);
		} else if (mode == Mode.HIT) {
			boolean struck = time % Effects.PREVIEW_BEAT < 0.22;
			dummy(flat(context, view, body), 1.35, struck);
			Effects.previewHit(flat(context, view, top), new Vec3d(-0.3, 1.0, 1.1), right, time, ZenConfig.hitStyle(), 1.2);
		}

		// Seen from the front, capes and wings are behind you; from behind they cover you.
		boolean fromBehind = view.cos() < 0;
		paint(fromBehind ? body : behind);
		paint(fromBehind ? behind : body);
		paint(top);
	}

	/** Your skin doing an emote, standing with its feet at the given spot. {@code scale} is pixels per block. */
	static void emote(DrawContext context, double centerX, double feetY, double scale, Emotes.Pose pose) {
		double radians = Math.toRadians(14) - pose.turn;
		View view = new View(Math.cos(radians), Math.sin(radians), TILT, centerX, feetY - pose.lift * PIXEL * scale, scale);
		SkinTextures skin = ownSkin(MinecraftClient.getInstance());
		Identifier texture = skin.body().texturePath();
		int arm = skin.model() == PlayerSkinType.SLIM ? 3 : 4;
		List<Piece> pieces = new ArrayList<>();
		float[] out = {0, 0, 0.05F};
		float[] in = {0, 0, -0.05F};
		posed(context, view, pieces, texture, -4, 24, 8, 8, 8, 0, 0, 32, 0, 0.5,
				joint(pose.head, 0, 24, pose.upperDown, pose.upperForward));
		posed(context, view, pieces, texture, -4, 12, 8, 12, 4, 16, 16, 16, 32, 0.25,
				joint(pose.body, 0, 24, pose.upperDown, pose.upperForward));
		posed(context, view, pieces, texture, -4 - arm, 12, arm, 12, 4, 40, 16, 40, 32, 0.25,
				joint(pose.rightArm == null ? out : pose.rightArm, -5, 22, pose.armDown, pose.armForward));
		posed(context, view, pieces, texture, 4, 12, arm, 12, 4, 32, 48, 48, 48, 0.25,
				joint(pose.leftArm == null ? in : pose.leftArm, 5, 22, pose.armDown, pose.armForward));
		posed(context, view, pieces, texture, -4, 0, 4, 12, 4, 0, 16, 0, 32, 0.25, joint(pose.rightLeg, -2, 12, 0, 0));
		posed(context, view, pieces, texture, 0, 0, 4, 12, 4, 16, 48, 0, 48, 0.25, joint(pose.leftLeg, 2, 12, 0, 0));
		paint(pieces);
	}

	/**
	 * Turns a part about its joint the way the game does. The game's model has down and back as its
	 * positive directions and this one has up and forward, so two of the angles are reversed.
	 */
	private static UnaryOperator<Vec3d> joint(float[] angles, double x, double y, double down, double forward) {
		double pitch = angles == null ? 0 : angles[0];
		double yaw = angles == null ? 0 : -angles[1];
		double roll = angles == null ? 0 : -angles[2];
		Vec3d pivot = new Vec3d(x * PIXEL, y * PIXEL, 0);
		Vec3d moved = pivot.add(0, -down * PIXEL, forward * PIXEL);
		return point -> {
			Vec3d p = point.subtract(pivot);
			p = new Vec3d(p.x, p.y * Math.cos(pitch) - p.z * Math.sin(pitch), p.y * Math.sin(pitch) + p.z * Math.cos(pitch));
			p = new Vec3d(p.x * Math.cos(yaw) + p.z * Math.sin(yaw), p.y, -p.x * Math.sin(yaw) + p.z * Math.cos(yaw));
			p = new Vec3d(p.x * Math.cos(roll) - p.y * Math.sin(roll), p.x * Math.sin(roll) + p.y * Math.cos(roll), p.z);
			return p.add(moved);
		};
	}

	private static void posed(DrawContext context, View view, List<Piece> pieces, Identifier texture, int left, int bottom,
							  int w, int h, int d, int u, int v, int outerU, int outerV, double grow, UnaryOperator<Vec3d> pose) {
		box(context, view, pieces, texture, left, bottom, w, h, d, u, v, 0, pose);
		box(context, view, pieces, texture, left, bottom, w, h, d, outerU, outerV, grow, pose);
	}

	/** A straw practice dummy that far in front of you, flushing when it is struck. */
	private static void dummy(Cosmetics.Surface surface, double z, boolean struck) {
		int flush = ZenConfig.isOn(Feature.HIT_COLOR) ? Combat.HIT_COLORS[ZenConfig.hitColor()] : 0xFFFF3B3B;
		int straw = struck ? Ui.mix(0xFFD9B36A, flush, 0.6F) : 0xFFD9B36A;
		int wood = struck ? Ui.mix(0xFF7A5230, flush, 0.6F) : 0xFF7A5230;
		block(surface, -0.07, 0.07, 0.0, 0.55, z - 0.07, z + 0.07, wood);
		block(surface, -0.2, 0.2, 0.0, 0.07, z - 0.28, z + 0.28, wood);
		block(surface, -0.24, 0.24, 0.55, 1.28, z - 0.2, z + 0.2, straw);
		block(surface, -0.25, 0.25, 0.62, 0.7, z - 0.21, z + 0.21, wood);
		block(surface, -0.26, 0.26, 1.0, 1.1, z - 0.42, z - 0.2, wood);
		block(surface, -0.12, 0.12, 1.28, 1.34, z - 0.08, z + 0.08, wood);
		block(surface, -0.23, 0.23, 1.34, 1.8, z - 0.23, z + 0.23, straw);
		block(surface, -0.24, 0.24, 1.66, 1.72, z - 0.24, z + 0.24, 0xFFB8323C);
	}

	/** The faces of a box that a viewer at the side can see. */
	private static void block(Cosmetics.Surface surface, double x0, double x1, double y0, double y1, double z0, double z1, int color) {
		surface.quad(new Vec3d(x0, y1, z0), new Vec3d(x0, y1, z1), new Vec3d(x0, y0, z1), new Vec3d(x0, y0, z0), color);
		surface.quad(new Vec3d(x0, y1, z0), new Vec3d(x1, y1, z0), new Vec3d(x1, y1, z1), new Vec3d(x0, y1, z1),
				Ui.mix(color, 0xFFFFFFFF, 0.25F));
	}

	/** A flat stage seen head on, for effects in the picture tiles; its middle is the origin. */
	static void stage(DrawContext context, double x, double y, double width, double height, double blocks,
					  Consumer<Cosmetics.Surface> shape) {
		View view = new View(1, 0, 0, x + width / 2, y + height / 2, Math.min(width, height) / blocks);
		List<Piece> pieces = new ArrayList<>();
		shape.accept(flat(context, view, pieces));
		paint(pieces);
	}

	private static void paint(List<Piece> pieces) {
		pieces.sort(Comparator.comparingDouble(Piece::depth));
		pieces.forEach(piece -> piece.draw().run());
	}

	/** One cosmetic on its own, sized to fill the box. */
	static void picture(DrawContext context, double x, double y, double width, double height, double turn, double tilt,
						Consumer<Cosmetics.Surface> shape) {
		double radians = Math.toRadians(turn);
		View plain = new View(Math.cos(radians), Math.sin(radians), Math.toRadians(tilt), 0, 0, 1);
		float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
		shape.accept((a, b, c, d, color) -> {
			for (Vec3d point : new Vec3d[]{a, b, c, d}) {
				bounds[0] = Math.min(bounds[0], plain.x(point));
				bounds[1] = Math.min(bounds[1], plain.y(point));
				bounds[2] = Math.max(bounds[2], plain.x(point));
				bounds[3] = Math.max(bounds[3], plain.y(point));
			}
		});
		double scale = Math.min(width / Math.max(0.01F, bounds[2] - bounds[0]), height / Math.max(0.01F, bounds[3] - bounds[1]));
		View view = new View(plain.cos(), plain.sin(), plain.tilt(),
				x + width / 2 - (bounds[0] + bounds[2]) / 2 * scale, y + height / 2 - (bounds[1] + bounds[3]) / 2 * scale, scale);
		List<Piece> pieces = new ArrayList<>();
		shape.accept(Cosmetics.lit(flat(context, view, pieces)));
		paint(pieces);
	}

	/** Lays each piece of a cape's picture onto its place on the cloth. */
	private static Cosmetics.CapeMesh cloth(DrawContext context, View view, List<Piece> pieces, Identifier texture) {
		// Every piece takes a 16 by 16 part of the picture.
		int sheetWidth = Cosmetics.CAPE_COLS * 16;
		int sheetHeight = Cosmetics.CAPE_ROWS * 16;
		return (a, b, c, d, u0, v0, u1, v1, shade) -> {
			double depth = (view.depth(a) + view.depth(b) + view.depth(c) + view.depth(d)) / 4;
			float x = view.x(a);
			float y = view.y(a);
			// A hair over size, so no seams show between neighbours.
			float acrossX = (view.x(b) - x) * 1.06F;
			float acrossY = (view.y(b) - y) * 1.06F;
			float downX = (view.x(d) - x) * 1.06F;
			float downY = (view.y(d) - y) * 1.06F;
			float turn = acrossX * downY - acrossY * downX;
			if (Math.abs(turn) < 0.01F) return;
			pieces.add(new Piece(depth, () -> {
				Matrix3x2fStack matrices = context.getMatrices();
				matrices.pushMatrix();
				if (turn > 0) {
					matrices.mul(new Matrix3x2f(acrossX / 16, acrossY / 16, downX / 16, downY / 16, x, y));
					context.drawTexture(RenderPipelines.GUI_TEXTURED, texture, 0, 0, u0 * sheetWidth, v0 * sheetHeight, 16, 16,
							sheetWidth, sheetHeight, Ui.fade(shade));
				} else {
					// Seen from the other side: the game skips backward shapes, so start from the far corner.
					matrices.mul(new Matrix3x2f(-acrossX / 16, -acrossY / 16, downX / 16, downY / 16, x + acrossX, y + acrossY));
					// The part of the picture runs backwards to match.
					context.drawTexture(RenderPipelines.GUI_TEXTURED, texture, 0, 0, u1 * sheetWidth, v0 * sheetHeight, 16, 16,
							-16, 16, sheetWidth, sheetHeight, Ui.fade(shade));
				}
				matrices.popMatrix();
			}));
		};
	}

	private static Cosmetics.Surface flat(DrawContext context, View view, List<Piece> pieces) {
		return (a, b, c, d, color) -> {
			double depth = (view.depth(a) + view.depth(b) + view.depth(c) + view.depth(d)) / 4;
			float ax = view.x(a);
			float ay = view.y(a);
			float bx = view.x(b);
			float by = view.y(b);
			float cx = view.x(c);
			float cy = view.y(c);
			float dx = view.x(d);
			float dy = view.y(d);
			pieces.add(new Piece(depth, () -> {
				triangle(context, ax, ay, bx, by, cx, cy, color);
				triangle(context, ax, ay, cx, cy, dx, dy, color);
			}));
		};
	}

	/** Stretches a half filled square onto any three points. */
	private static void triangle(DrawContext context, float x0, float y0, float x1, float y1, float x2, float y2, int color) {
		float ax = x1 - x0;
		float ay = y1 - y0;
		float bx = x2 - x0;
		float by = y2 - y0;
		float turn = ax * by - ay * bx;
		if (Math.abs(turn) < 0.01F) return;
		// The game skips shapes that wind backwards, so those swap two corners.
		if (turn < 0) {
			float keepX = ax;
			float keepY = ay;
			ax = bx;
			ay = by;
			bx = keepX;
			by = keepY;
		}
		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.mul(new Matrix3x2f(ax / 128, ay / 128, bx / 128, by / 128, x0, y0));
		context.drawTexture(RenderPipelines.GUI_TEXTURED, TRIANGLE, 0, 0, 0, 0, 128, 128, 128, 128, Ui.fade(color));
		matrices.popMatrix();
	}

	private static void skin(DrawContext context, View view, List<Piece> pieces, Identifier texture, boolean slim,
							 double swing, double punch) {
		int arm = slim ? 3 : 4;
		// Each part: left edge and bottom in pixels, size, then where it and its outer layer are on the skin.
		part(context, view, pieces, texture, -4, 24, 8, 8, 8, 0, 0, 32, 0, 0.5, 0, 0);
		part(context, view, pieces, texture, -4, 12, 8, 12, 4, 16, 16, 16, 32, 0.25, 0, 0);
		part(context, view, pieces, texture, -4 - arm, 12, arm, 12, 4, 40, 16, 40, 32, 0.25, -swing * 0.8 + punch, 22);
		part(context, view, pieces, texture, 4, 12, arm, 12, 4, 32, 48, 48, 48, 0.25, swing * 0.8, 22);
		part(context, view, pieces, texture, -4, 0, 4, 12, 4, 0, 16, 0, 32, 0.25, swing, 12);
		part(context, view, pieces, texture, 0, 0, 4, 12, 4, 16, 48, 0, 48, 0.25, -swing, 12);
	}

	/** Your right side is on the left of the screen while you face yourself, so it has the lower x. */
	private static void part(DrawContext context, View view, List<Piece> pieces, Identifier texture, int left, int bottom,
							 int w, int h, int d, int u, int v, int outerU, int outerV, double grow, double turn, int pivot) {
		// Limbs swing forward and back about their shoulder or hip.
		double cos = Math.cos(turn);
		double sin = Math.sin(turn);
		double at = pivot * PIXEL;
		UnaryOperator<Vec3d> pose = turn == 0 ? point -> point : point -> new Vec3d(point.x,
				at + (point.y - at) * cos - point.z * sin, (point.y - at) * sin + point.z * cos);
		box(context, view, pieces, texture, left, bottom, w, h, d, u, v, 0, pose);
		box(context, view, pieces, texture, left, bottom, w, h, d, outerU, outerV, grow, pose);
	}

	private static void box(DrawContext context, View view, List<Piece> pieces, Identifier texture, int left, int bottom,
							int w, int h, int d, int u, int v, double grow, UnaryOperator<Vec3d> pose) {
		double x0 = (left - grow) * PIXEL;
		double x1 = (left + w + grow) * PIXEL;
		double y0 = (bottom - grow) * PIXEL;
		double y1 = (bottom + h + grow) * PIXEL;
		double z0 = -(d / 2.0 + grow) * PIXEL;
		double z1 = (d / 2.0 + grow) * PIXEL;
		// Front, back, both sides and the top: its top left, top right and bottom left corners.
		face(context, view, pieces, texture, pose, x0, y1, z1, x1, y1, z1, x0, y0, z1, u + d, v + d, w, h, 1.0F);
		face(context, view, pieces, texture, pose, x1, y1, z0, x0, y1, z0, x1, y0, z0, u + d + w + d, v + d, w, h, 0.88F);
		face(context, view, pieces, texture, pose, x0, y1, z0, x0, y1, z1, x0, y0, z0, u, v + d, d, h, 0.78F);
		face(context, view, pieces, texture, pose, x1, y1, z1, x1, y1, z0, x1, y0, z1, u + d + w, v + d, d, h, 0.78F);
		face(context, view, pieces, texture, pose, x0, y1, z0, x1, y1, z0, x0, y1, z1, u + d, v, w, d, 1.0F);
		// The underside only shows when a limb is raised.
		face(context, view, pieces, texture, pose, x0, y0, z1, x1, y0, z1, x0, y0, z0, u + d + w, v, w, d, 0.7F);
	}

	private static void face(DrawContext context, View view, List<Piece> pieces, Identifier texture, UnaryOperator<Vec3d> pose,
							 double ax, double ay, double az, double bx, double by, double bz, double cx, double cy, double cz,
							 int u, int v, int width, int height, float shade) {
		Vec3d a = pose.apply(new Vec3d(ax, ay, az));
		Vec3d b = pose.apply(new Vec3d(bx, by, bz));
		Vec3d c = pose.apply(new Vec3d(cx, cy, cz));
		float x = view.x(a);
		float y = view.y(a);
		float acrossX = view.x(b) - x;
		float acrossY = view.y(b) - y;
		float downX = view.x(c) - x;
		float downY = view.y(c) - y;
		// Faces turned away from you wind the other way round.
		if (acrossX * downY - acrossY * downX <= 0.01F) return;

		int grey = Math.round(255 * shade);
		int tint = 0xFF000000 | grey << 16 | grey << 8 | grey;
		double depth = (view.depth(b) + view.depth(c)) / 2;
		pieces.add(new Piece(depth, () -> {
			Matrix3x2fStack matrices = context.getMatrices();
			matrices.pushMatrix();
			// Stretches the skin's pixels onto the slanted face.
			matrices.mul(new Matrix3x2f(acrossX / width, acrossY / width, downX / height, downY / height, x, y));
			context.drawTexture(RenderPipelines.GUI_TEXTURED, texture, 0, 0, u, v, width, height, 64, 64, Ui.fade(tint));
			matrices.popMatrix();
		}));
	}
}
