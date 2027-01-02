package zen.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * The emote wheel: every emote as a little moving figure in your skin, around a large preview.
 * Point and click, or hold the key, point and let go.
 */
public final class EmoteScreen extends Screen {
	private static final Emotes.Emote[] EMOTES = Emotes.Emote.values();
	private final float[] grow = new float[EMOTES.length];
	private final long opened = System.nanoTime();
	private long lastFrame = opened;
	private int hovered = -1;

	public EmoteScreen() {
		super(Text.literal("Emotes"));
	}

	private double ringRadius() {
		return Math.min(105.0, Math.min(height * 0.33, width * 0.3));
	}

	private double tileRadius() {
		return ringRadius() * 0.34;
	}

	/** The middle of an emote's circle once the wheel is fully open. */
	public double[] slotCenter(int index) {
		double angle = Math.PI * 2 * index / EMOTES.length - Math.PI / 2;
		return new double[]{width / 2.0 + Math.cos(angle) * ringRadius(), height / 2.0 + Math.sin(angle) * ringRadius()};
	}

	/** The slice the pointer is in, or -1 in the middle and well outside. */
	private int slotAt(double mouseX, double mouseY) {
		double dx = mouseX - width / 2.0;
		double dy = mouseY - height / 2.0;
		double away = Math.hypot(dx, dy);
		if (away < ringRadius() * 0.6 || away > ringRadius() + tileRadius() * 1.5) return -1;
		double turn = (Math.atan2(dy, dx) + Math.PI / 2) / (Math.PI * 2);
		return Math.floorMod((int) Math.round(turn * EMOTES.length), EMOTES.length);
	}

	/** Overshoots a little and settles. */
	private static double pop(double progress) {
		double p = Math.clamp(progress, 0.0, 1.0) - 1;
		return 1 + p * p * (2.6 * p + 1.6);
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		float shown = (float) Math.min(1.0, (System.nanoTime() - opened) / 2.0e8);
		context.fillGradient(0, 0, width, height, Ui.withAlpha(0x07070A, 0.45F * shown), Ui.withAlpha(0x07070A, 0.65F * shown));
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		long now = System.nanoTime();
		float seconds = Math.min(0.1F, (now - lastFrame) / 1.0e9F);
		lastFrame = now;
		double age = (now - opened) / 1.0e9;
		hovered = slotAt(mouseX, mouseY);

		double cx = width / 2.0;
		double cy = height / 2.0;
		double ring = ringRadius();
		double tile = tileRadius();

		// The glass disc everything sits on.
		double open = pop(age / 0.3);
		double disc = (ring + tile * 1.22) * (0.8 + 0.2 * open);
		Ui.setAlpha((float) Math.min(1.0, age / 0.18));
		Ui.shadow(context, cx - disc, cy - disc, disc * 2, disc * 2, disc, 5, 0.45F);
		if (Glass.ready()) Ui.liquid(context, cx - disc, cy - disc, disc * 2, disc * 2, disc, 0xB00C0C12);
		else Ui.rrect(context, cx - disc, cy - disc, disc * 2, disc * 2, disc, 0xD015151B, 0xE008080C);
		Ui.ring(context, cx - disc, cy - disc, disc * 2, disc * 2, disc, 1, 0x33FFFFFF);

		// A dot on the inner edge that points the way you are pointing.
		if (hovered >= 0) {
			double angle = Math.atan2(mouseY - cy, mouseX - cx);
			double at = ring * 0.62;
			Ui.rrect(context, cx + Math.cos(angle) * at - 2, cy + Math.sin(angle) * at - 2, 4, 4, 2, Ui.accent());
		}

		for (int i = 0; i < EMOTES.length; i++) {
			grow[i] = Ui.approach(grow[i], i == hovered ? 1 : 0, seconds, 16);
			double arrive = (age - i * 0.022) / 0.26;
			if (arrive <= 0) continue;
			double out = pop(arrive);
			double[] end = slotCenter(i);
			double x = cx + (end[0] - cx) * out;
			double y = cy + (end[1] - cy) * out;
			double r = tile * (0.6 + 0.4 * out) * (1 + 0.18 * grow[i]);
			Ui.setAlpha((float) Math.min(1.0, arrive * 1.6));

			if (grow[i] > 0.02F) Ui.glow(context, x - r, y - r, r * 2, r * 2, r, Ui.accent(), 0.5F * grow[i]);
			Ui.rrect(context, x - r, y - r, r * 2, r * 2, r,
					Ui.mix(0xE0262630, Ui.withAlpha(Ui.accent(), 0.95F), grow[i] * 0.75F),
					Ui.mix(0xE0121218, Ui.withAlpha(Ui.accentDeep(), 0.95F), grow[i] * 0.75F));
			Ui.ring(context, x - r, y - r, r * 2, r * 2, r, grow[i] > 0.5F ? 3 : 1,
					Ui.mix(0x30FFFFFF, 0xF0FFFFFF, grow[i]));

			// Figures move all the time, each from its own starting point.
			figure(context, EMOTES[i], x, y + r * 0.42, r * 0.6, age + i * 0.37);
			Ui.drawCentered(context, EMOTES[i].label, x, y + r * 0.52, Ui.TEXT, true, 0.55F);
		}

		// The middle: a large look at the one you are pointing at.
		double middle = ring * 0.56 * open;
		Ui.setAlpha((float) Math.min(1.0, age / 0.22));
		Ui.rrect(context, cx - middle, cy - middle, middle * 2, middle * 2, middle, 0xC01B1B23, 0xD00B0B10);
		Ui.ring(context, cx - middle, cy - middle, middle * 2, middle * 2, middle, 1,
				hovered >= 0 ? Ui.withAlpha(Ui.accent(), 0.9F) : 0x28FFFFFF);
		if (hovered >= 0) {
			figure(context, EMOTES[hovered], cx, cy + middle * 0.38, middle * 0.52, age);
			Ui.drawCentered(context, EMOTES[hovered].label, cx, cy + middle * 0.55, Ui.TEXT, true, 0.85F);
		} else {
			Ui.drawCentered(context, "Emotes", cx, cy - 8, Ui.TEXT, true, 1.1F);
			Ui.drawCentered(context, "Point and click", cx, cy + 6, 0xFF9C9CAA, false, 0.65F);
		}
		Ui.setAlpha(1.0F);
	}

	private static void figure(DrawContext context, Emotes.Emote emote, double x, double feetY, double scale, double seconds) {
		float t = (float) (seconds % (emote.length / 20.0));
		SkinPreview.emote(context, x, feetY, scale, Emotes.poseOf(emote, t));
	}

	private void pick(int index) {
		close();
		Emotes.start(EMOTES[index]);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		int slot = slotAt(click.x(), click.y());
		if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && slot >= 0) pick(slot);
		else if (click.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) close();
		return true;
	}

	@Override
	public boolean keyReleased(KeyInput input) {
		// Holding the key, pointing and letting go picks; a quick tap leaves the wheel open.
		if (ZenClient.emoteKey.matchesKey(input) && hovered >= 0 && System.nanoTime() - opened > 250_000_000L) {
			pick(hovered);
			return true;
		}
		return super.keyReleased(input);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
