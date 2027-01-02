package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2fStack;

/**
 * Drawing helpers shared by the menu and the HUD.
 *
 * <p>Shapes are drawn at the real screen resolution (one unit is one device pixel), so corners are
 * as smooth as the screen allows, whatever the GUI scale is. Text uses the Inter font.
 */
public final class Ui {
	public static final int TEXT = 0xFFF3F3F3;
	public static final int MUTED = 0xFFA2A2A2;
	public static final int FAINT = 0xFF666666;
	public static final int GOOD = 0xFF5EEAA8;
	public static final int WARN = 0xFFFFC857;
	public static final int BAD = 0xFFFF6B7A;
	public static final int TRACK = 0xFF2F2F2F;

	/** Each theme is a light and a deeper shade of the same color. */
	public static final int[][] THEMES = {
			{0xFF5CD2FF, 0xFF3B82F6},
			{0xFFB794FF, 0xFF7C5CFF},
			{0xFFFF8FB1, 0xFFF0476F},
			{0xFF6EF0C4, 0xFF22B58A},
			{0xFFFFD27A, 0xFFFF9F43},
			{0xFFF6F6F6, 0xFFB6B6B6},
			{0xFFFF6464, 0xFFC81E3A},
			{0xFFB6F25C, 0xFF5CB82E},
			{0xFFFF9BEA, 0xFFB955E8},
			{0xFFFFFFFF, 0xFFBDBDBD},
	};
	public static final String[] THEME_NAMES = {"Glacier", "Violet", "Rose", "Mint", "Amber", "Mono", "Crimson", "Lime", "Candy", "Yin Yang"};

	/** One font you can pick: how it looks normally and in bold. */
	private record Face(String label, Style regular, Style bold) {
		Face(String label, String regular, String bold) {
			this(label, style(regular), style(bold));
		}

		private static Style style(String id) {
			return Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of(id)));
		}
	}

	// The order is what gets saved, so add new fonts at the end.
	private static final Face[] FACES = {
			new Face("Inter", "zen:regular", "zen:bold"),
			new Face("Matcha Mint", "zen:matcha", "zen:matcha"),
			new Face("Geist", "zen:geist", "zen:geist_bold"),
			new Face("JetBrains Mono", "zen:jetbrains", "zen:jetbrains"),
			new Face("IBM Plex", "zen:plex", "zen:plex"),
			new Face("Poppins", "zen:poppins", "zen:poppins"),
			new Face("Sora", "zen:sora", "zen:sora_bold"),
			new Face("Space Grotesk", "zen:grotesk", "zen:grotesk"),
			new Face("Archivo", "zen:archivo", "zen:archivo_bold"),
			new Face("Minecraft", "minecraft:default", "minecraft:default")
	};
	static final String[] FONT_NAMES = java.util.Arrays.stream(FACES).map(Face::label).toArray(String[]::new);

	private static float alpha = 1.0F;

	private Ui() {
	}

	// ---------------------------------------------------------------- colors

	public static int accent() {
		if (ZenConfig.isOn(Feature.RAINBOW)) return rainbow(0.0F);
		return THEMES[Math.floorMod(ZenConfig.theme(), THEMES.length)][0];
	}

	public static int accentDeep() {
		if (ZenConfig.isOn(Feature.RAINBOW)) return rainbow(0.12F);
		return THEMES[Math.floorMod(ZenConfig.theme(), THEMES.length)][1];
	}

	private static int rainbow(float offset) {
		float hue = ((System.currentTimeMillis() % 5000L) / 5000.0F + offset) % 1.0F;
		return 0xFF000000 | MathHelper.hsvToRgb(hue, 0.5F, 1.0F);
	}

	/** Mixes two ARGB colors; t = 0 gives the first, t = 1 the second. */
	public static int mix(int from, int to, float t) {
		t = Math.clamp(t, 0.0F, 1.0F);
		int result = 0;
		for (int shift = 0; shift <= 24; shift += 8) {
			int a = (from >>> shift) & 0xFF;
			int b = (to >>> shift) & 0xFF;
			result |= (Math.round(a + (b - a) * t) & 0xFF) << shift;
		}
		return result;
	}

	/** The same color with its alpha replaced. */
	public static int withAlpha(int color, float a) {
		return (Math.round(Math.clamp(a, 0.0F, 1.0F) * 255) << 24) | (color & 0xFFFFFF);
	}

	/** Everything drawn after this is multiplied by the given opacity. Reset it to 1 when done. */
	public static void setAlpha(float value) {
		alpha = Math.clamp(value, 0.0F, 1.0F);
	}

	public static int fade(int color) {
		if (alpha >= 0.999F) return color;
		return (Math.round(((color >>> 24) & 0xFF) * alpha) << 24) | (color & 0xFFFFFF);
	}

	public static float approach(float current, float target, float seconds, float speed) {
		// The same curve at every frame rate: quick off the mark, soft on arrival.
		return target + (current - target) * (float) Math.exp(-speed * seconds);
	}

	public static boolean inside(double mouseX, double mouseY, double x, double y, double width, double height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	// ---------------------------------------------------------------- shapes

	/** Device pixels per GUI pixel. */
	private static int scale() {
		return Math.max(1, MinecraftClient.getInstance().getWindow().getScaleFactor());
	}

	/** Horizontal inset of a rounded corner on the given row, counted from the top edge. */
	private static int inset(int row, int radius) {
		double dy = radius - row - 0.5;
		return radius - (int) Math.round(Math.sqrt(Math.max(0.0, radius * (double) radius - dy * dy)));
	}

	public static void rrect(DrawContext context, double x, double y, double w, double h, double radius, int color) {
		rrect(context, x, y, w, h, radius, color, color);
	}

	/** A rounded rectangle with a vertical gradient. Sizes are in GUI pixels and may be fractional. */
	public static void rrect(DrawContext context, double x, double y, double w, double h, double radius, int top, int bottom) {
		top = fade(top);
		bottom = fade(bottom);
		if ((top >>> 24) == 0 && (bottom >>> 24) == 0) return;

		int s = scale();
		int px = (int) Math.round(x * s);
		int py = (int) Math.round(y * s);
		int pw = (int) Math.round(w * s);
		int ph = (int) Math.round(h * s);
		if (pw <= 0 || ph <= 0) return;
		int r = Math.min((int) Math.round(radius * s), Math.min(pw, ph) / 2);

		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.scale(1.0F / s, 1.0F / s);

		int row = 0;
		// Rows with no inset join the middle, so a pill has no seam across its centre.
		while (row < r && inset(row, r) > 0) {
			int in = inset(row, r);
			int end = row + 1;
			while (end < r && inset(end, r) == in) end++;
			float mid = (end - row) / 2.0F;
			context.fill(px + in, py + row, px + pw - in, py + end, mix(top, bottom, (row + mid) / ph));
			context.fill(px + in, py + ph - end, px + pw - in, py + ph - row, mix(top, bottom, (ph - row - mid) / ph));
			row = end;
		}
		if (ph - row > row) {
			if (top == bottom) {
				context.fill(px, py + row, px + pw, py + ph - row, top);
			} else {
				context.fillGradient(px, py + row, px + pw, py + ph - row,
						mix(top, bottom, (float) row / ph), mix(top, bottom, (float) (ph - row) / ph));
			}
		}
		matrices.popMatrix();
	}

	/** A one device pixel outline (or thicker, in device pixels) just inside the given rectangle. */
	public static void ring(DrawContext context, double x, double y, double w, double h, double radius, int thickness, int color) {
		color = fade(color);
		if ((color >>> 24) == 0) return;

		int s = scale();
		int px = (int) Math.round(x * s);
		int py = (int) Math.round(y * s);
		int pw = (int) Math.round(w * s);
		int ph = (int) Math.round(h * s);
		int t = Math.max(1, thickness);
		if (pw <= 2 * t || ph <= 2 * t) return;
		int r = Math.min((int) Math.round(radius * s), Math.min(pw, ph) / 2);
		int ri = Math.max(0, r - t);
		int band = Math.max(r, t);

		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.scale(1.0F / s, 1.0F / s);

		int row = 0;
		while (row < band) {
			int outer = row < r ? inset(row, r) : 0;
			boolean full = row < t;
			int inner = full ? -1 : t + (row - t < ri ? inset(row - t, ri) : 0);
			int end = row + 1;
			while (end < band) {
				int outer2 = end < r ? inset(end, r) : 0;
				boolean full2 = end < t;
				int inner2 = full2 ? -1 : t + (end - t < ri ? inset(end - t, ri) : 0);
				if (outer2 != outer || full2 != full || inner2 != inner) break;
				end++;
			}
			for (int side = 0; side < 2; side++) {
				int y0 = side == 0 ? py + row : py + ph - end;
				int y1 = side == 0 ? py + end : py + ph - row;
				if (full) {
					context.fill(px + outer, y0, px + pw - outer, y1, color);
				} else if (inner > outer) {
					context.fill(px + outer, y0, px + inner, y1, color);
					context.fill(px + pw - inner, y0, px + pw - outer, y1, color);
				}
			}
			row = end;
		}
		if (ph - band > band) {
			context.fill(px, py + band, px + t, py + ph - band, color);
			context.fill(px + pw - t, py + band, px + pw, py + ph - band, color);
		}
		matrices.popMatrix();
	}

	/** A soft shadow built from a few widening layers. */
	/** A soft light spilling out from behind a rectangle. */
	public static void glow(DrawContext context, double x, double y, double w, double h, double radius, int color, float strength) {
		for (int i = 10; i >= 1; i--) {
			double grow = i * 2.4;
			rrect(context, x - grow, y - grow, w + 2 * grow, h + 2 * grow, radius + grow, withAlpha(color, strength / 10));
		}
	}

	public static void shadow(DrawContext context, double x, double y, double w, double h, double radius, int layers, float strength) {
		for (int i = layers; i >= 1; i--) {
			double grow = i * 1.6;
			rrect(context, x - grow, y - grow + 3, w + 2 * grow, h + 2 * grow, radius + grow,
					withAlpha(0x000000, strength / layers));
		}
	}

	private static float boxOpacity = 0.75F;
	private static float boxRound = 1.3F;
	private static int boxGlass = 0;
	private static int boxTint = 0xFF000000;
	private static boolean boxAccent;

	/** Chooses the look of the glass panels drawn until {@link #endBox()}. */
	public static void beginBox(HudBox box) {
		boxOpacity = (float) ZenConfig.boxOpacity(box);
		boxRound = (float) ZenConfig.boxRoundness(box);
		boxGlass = ZenConfig.boxGlass(box);
		boxTint = ZenConfig.boxColor(box);
		boxAccent = ZenConfig.boxColorIsAccent(box);
	}

	public static float backdropOpacity() {
		return boxOpacity;
	}

	/** True when the current box has a background behind it. */
	public static boolean hasPanel() {
		return boxGlass != 3 && boxOpacity > 0.01F;
	}

	public static void endBox() {
		boxOpacity = (float) ZenConfig.hudOpacity();
		boxRound = (float) ZenConfig.roundness();
		boxGlass = ZenConfig.glassStyle();
		boxTint = ZenConfig.panelColors()[ZenConfig.panelColorIndex()];
		boxAccent = ZenConfig.panelColorIndex() == 0;
	}

	/**
	 * Liquid glass: a see-through body, a bright specular sheen along the top, a coloured glow
	 * at the bottom and a rim that is lighter on the top edge.
	 */
	public static void glass(DrawContext context, double x, double y, double w, double h, double radius) {
		float op = boxOpacity;
		if (!hasPanel()) return;
		double r = Math.min(radius * boxRound, Math.min(w, h) / 2.0);
		int accent = accent();
		int deep = accentDeep();

		if (Glass.ready() && boxGlass < 3) {
			// The background slider sets how strongly the glass is tinted.
			float strength = Math.min(1.25F, op / 0.75F);
			int tint = switch (boxGlass) {
				case 1 -> withAlpha(0xE7E7E7, 0.22F * strength);
				case 2 -> withAlpha(boxTint, 0.46F * strength);
				default -> withAlpha(0x0A0A0A, 0.70F * strength);
			};
			liquid(context, x, y, w, h, r, tint);
			return;
		}

		if (boxGlass == 4) { // Solid: one flat colour
			int flat = boxAccent ? mix(boxTint, 0xFF000000, 0.82F) : boxTint;
			rrect(context, x, y, w, h, r, withAlpha(flat, op));
			return;
		}
		if (boxGlass == 5) { // Outline: only a border
			ring(context, x, y, w, h, r, 2, withAlpha(boxTint, Math.min(1.0F, op * 1.3F)));
			return;
		}

		float under;
		int top;
		int bottom;
		switch (boxGlass) {
			case 1 -> { // Frost: light and milky
				under = 0.30F;
				top = withAlpha(0xEDEDED, 0.34F * op);
				bottom = withAlpha(0xB6B6B6, 0.16F * op);
			}
			case 2 -> { // Tint: your panel colour, or the accent
				under = 0.40F;
				top = withAlpha(boxTint, 0.62F * op);
				bottom = withAlpha(boxTint, 0.34F * op);
			}
			default -> { // Smoke: dark and clear
				under = 0.66F;
				top = withAlpha(0x323232, 0.46F * op);
				bottom = withAlpha(0x101010, 0.50F * op);
			}
		}
		rrect(context, x, y, w, h, r, withAlpha(0x0B0B0B, under * op));
		rrect(context, x, y, w, h, r, top, bottom);

		// Colour pooling in the lower half, like light bending through the glass.
		rrect(context, x + 1, y + h * 0.52, w - 2, h * 0.48 - 1, Math.max(0, r - 1),
				withAlpha(deep, 0.0F), withAlpha(accent, 0.13F * op));
		// Soft sheen over the top half.
		rrect(context, x + 1, y + 1, w - 2, h * 0.46, Math.max(0, r - 1),
				withAlpha(0xFFFFFF, 0.05F + 0.14F * op), withAlpha(0xFFFFFF, 0.0F));

		ring(context, x, y, w, h, r, 1, withAlpha(0xFFFFFF, 0.10F + 0.14F * op));
		// Bright specular line on the top edge, fading towards the corners.
		double inset = Math.max(3, r * 0.9);
		rrect(context, x + inset, y + 0.3, w - 2 * inset, 0.6, 0.3, withAlpha(0xFFFFFF, 0.20F + 0.40F * op));
	}

	/** A real liquid glass rounded rectangle. Only call when {@link Glass#ready()} is true. */
	public static void liquid(DrawContext context, double x, double y, double w, double h, double radius, int tint) {
		int s = scale();
		int px = (int) Math.round(x * s);
		int py = (int) Math.round(y * s);
		int pw = (int) Math.round(w * s);
		int ph = (int) Math.round(h * s);
		if (pw <= 0 || ph <= 0 || alpha <= 0.01F) return;
		int r = Math.min((int) Math.round(radius * s), Math.min(pw, ph) / 2);

		Matrix3x2fStack matrices = context.getMatrices();
		// How many real pixels one drawing unit covers, including any box size setting.
		float devicePixels = matrices.m00();
		matrices.pushMatrix();
		matrices.scale(1.0F / s, 1.0F / s);
		Glass.draw(context, px, py, pw, ph, r, devicePixels, tint, alpha);
		matrices.popMatrix();
	}

	/** Pill shaped choice buttons; the caller handles clicks. */
	public static void segmented(DrawContext context, double x, double y, double w, double h,
								 String[] labels, int selected, int accent, int deep) {
		rrect(context, x, y, w, h, h / 2, withAlpha(0xFFFFFF, 0.06F));
		ring(context, x, y, w, h, h / 2, 1, withAlpha(0xFFFFFF, 0.10F));
		double part = w / labels.length;
		if (selected >= 0) rrect(context, x + selected * part + 1.5, y + 1.5, part - 3, h - 3, (h - 3) / 2, accent, deep);
		// Long words shrink a little on narrow screens so they stay inside their pill.
		float scale = 0.8F;
		for (String label : labels) scale = Math.min(scale, (float) (part - 4) / Math.max(1.0F, width(label, true, 1.0F)));
		for (int i = 0; i < labels.length; i++) {
			drawCentered(context, labels[i], x + part * (i + 0.5), y + (h - 10 * scale) / 2.0 + 0.2,
					i == selected ? 0xFF0D0D0D : MUTED, true, scale);
		}
	}

	/** An on and off switch; {@code on} runs from 0 to 1 so it can slide. */
	public static void toggle(DrawContext context, double x, double y, double w, double h, float on, int accent, int deep) {
		rrect(context, x, y, w, h, h * 0.3, mix(0x30FFFFFF, accent, on), mix(0x28FFFFFF, deep, on));
		double knob = h - 4;
		rrect(context, x + 2 + (w - 4 - knob) * on, y + 2, knob, knob, knob * 0.28, mix(0xFF8E8E8E, onKnob(accent), on));
	}

	/** White on a coloured switch, black on a white one. */
	private static int onKnob(int accent) {
		int light = (accent >> 16 & 0xFF) * 3 + (accent >> 8 & 0xFF) * 6 + (accent & 0xFF);
		return light > 2200 ? 0xFF101010 : 0xFFFFFFFF;
	}

	// ---------------------------------------------------------------- text

	private static TextRenderer renderer() {
		return MinecraftClient.getInstance().textRenderer;
	}

	public static Text text(String value, boolean bold) {
		Face face = FACES[ZenConfig.font()];
		return Text.literal(value).setStyle(bold ? face.bold() : face.regular());
	}

	/** The width of text written in one of the fonts, whichever is chosen. */
	static float widthIn(int font, String value, float scale) {
		return renderer().getWidth(Text.literal(value).setStyle(FACES[font].bold())) * scale;
	}

	/** Writes in one of the fonts, whichever is chosen, to show what it looks like. */
	static void drawIn(DrawContext context, int font, String value, double centerX, double y, int color, float scale) {
		color = fade(color);
		if ((color >>> 24) < 12) return;
		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate((float) (centerX - widthIn(font, value, scale) / 2.0), (float) y);
		matrices.scale(scale, scale);
		context.drawText(renderer(), Text.literal(value).setStyle(FACES[font].bold()), 0, 0, color, false);
		matrices.popMatrix();
	}

	public static float width(String value, boolean bold, float scale) {
		return renderer().getWidth(text(value, bold)) * scale;
	}

	public static void draw(DrawContext context, String value, double x, double y, int color, boolean bold, float scale) {
		draw(context, value, x, y, color, bold, scale, false);
	}

	public static void draw(DrawContext context, String value, double x, double y, int color, boolean bold, float scale, boolean shadow) {
		color = fade(color);
		if ((color >>> 24) < 12) return;

		int s = scale();
		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		// Snap to whole device pixels so the letters stay sharp.
		matrices.translate((float) (Math.round(x * s) / (double) s), (float) (Math.round(y * s) / (double) s));
		if (scale != 1.0F) matrices.scale(scale, scale);
		context.drawText(renderer(), text(value, bold), 0, 0, color, shadow);
		matrices.popMatrix();
	}

	public static void drawCentered(DrawContext context, String value, double centerX, double y, int color, boolean bold, float scale) {
		draw(context, value, centerX - width(value, bold, scale) / 2.0, y, color, bold, scale);
	}

	public static void drawRight(DrawContext context, String value, double rightX, double y, int color, boolean bold, float scale) {
		draw(context, value, rightX - width(value, bold, scale), y, color, bold, scale);
	}

	/** Shortens the text with an ellipsis so it fits in the given width. */
	public static String fit(String value, boolean bold, float scale, double maxWidth) {
		if (width(value, bold, scale) <= maxWidth) return value;
		int length = value.length();
		while (length > 0 && width(value.substring(0, length) + "\u2026", bold, scale) > maxWidth) length--;
		return value.substring(0, length).stripTrailing() + "\u2026";
	}
}
