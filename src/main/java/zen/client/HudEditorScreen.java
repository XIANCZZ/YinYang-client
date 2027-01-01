package zen.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything about the HUD in one place: drag boxes (they line up with each other and the screen),
 * pull the corner or scroll to resize, nudge with the arrow keys, and change the selected box's
 * background from the bar in the middle. "Add or remove" switches boxes on and off.
 */
public class HudEditorScreen extends Screen {
	/** How near a line must be before a box jumps to it. */
	private static final int SNAP = 4;
	private static final int BUTTON = 16;
	private static final double HANDLE = 7;

	private final Map<String, Float> hover = new HashMap<>();
	private long lastFrame = System.nanoTime();

	private HudBox selected;
	private HudBox dragging;
	private HudBox resizing;
	private double startScale;
	private double startReach;
	private double grabX;
	private double grabY;
	private double pressX;
	private double pressY;
	private boolean moving;
	/** The lines the box being dragged sits on, or -1. */
	private double guideX = -1;
	private double guideY = -1;
	/** Showing the list of boxes to switch on and off. */
	private boolean adding;

	private record Button(String label, double x, double y, double width, boolean primary, Runnable action) {
	}

	public HudEditorScreen() {
		super(Text.literal("Drag the boxes to move your HUD"));
	}

	/** The boxes there is something to move in. */
	private List<HudBox> boxes() {
		List<HudBox> list = new ArrayList<>();
		for (HudBox box : HudBox.values()) {
			if (!box.enabled() || box.replaced()) continue;
			// A line still in its column with nothing to say takes no room there.
			if (box.stack >= 0 && !ZenConfig.moved(box) && !box.shownNow()) continue;
			list.add(box);
		}
		return list;
	}

	// ------------------------------------------------------------ the bar in the middle

	private double barY() {
		return height / 2.0 - 2;
	}

	/** One row of buttons, centred. Widths are given; the labels and actions go with them. */
	private void row(List<Button> into, double y, double[] widths, String[] labels, Runnable[] actions, String primary) {
		double total = -3;
		for (double width : widths) total += width + 3;
		double x = width / 2.0 - total / 2;
		for (int i = 0; i < widths.length; i++) {
			into.add(new Button(labels[i], x, y, widths[i], labels[i].equals(primary), actions[i]));
			x += widths[i] + 3;
		}
	}

	private List<Button> buttons() {
		List<Button> list = new ArrayList<>();
		if (adding) return list;
		double y = barY();
		HudBox box = selected;
		if (box == null) {
			row(list, y, new double[]{84, 62, 52}, new String[]{"Add or remove", "Reset all", "Done"},
					new Runnable[]{() -> adding = true, ZenConfig::resetPositions, this::close}, "Done");
			return list;
		}
		String look = ZenConfig.STYLE_NAMES[ZenConfig.styleIndex(ZenConfig.boxGlass(box))];
		row(list, y, new double[]{44, 44, 78, 44, 44}, new String[]{"Size \u2212", "Size +", "Back: " + look, "Fade +", "Fade \u2212"},
				new Runnable[]{() -> resize(box, -0.1), () -> resize(box, 0.1), () -> nextStyle(box), () -> fade(box, -0.1),
						() -> fade(box, 0.1)}, "");
		row(list, y + BUTTON + 3, new double[]{50, 50, 36, 50, 50}, new String[]{"Colour", "Settings", "Hide", "Reset", "Done"},
				new Runnable[]{() -> nextColour(box), () -> settings(box), () -> hide(box), () -> ZenConfig.resetBox(box), this::close},
				"Done");
		return list;
	}

	private void resize(HudBox box, double by) {
		ZenConfig.setBoxScale(box, ZenConfig.boxScale(box) + by);
		ZenConfig.save();
	}

	private void fade(HudBox box, double by) {
		ZenConfig.setBoxOpacity(box, ZenConfig.boxOpacity(box) + by);
		ZenConfig.save();
	}

	private void nextStyle(HudBox box) {
		int next = (ZenConfig.styleIndex(ZenConfig.boxGlass(box)) + 1) % ZenConfig.STYLE_CODES.length;
		ZenConfig.setBoxGlass(box, ZenConfig.STYLE_CODES[next]);
		ZenConfig.save();
	}

	private void nextColour(HudBox box) {
		int own = ZenConfig.boxColorChoice(box);
		ZenConfig.setBoxColor(box, (Math.max(0, own) + 1) % ZenConfig.panelColors().length);
	}

	private void hide(HudBox box) {
		show(box, false);
		selected = null;
	}

	private static void show(HudBox box, boolean on) {
		ZenConfig.set(box.feature, on);
		if (box == HudBox.ITEMS) ZenConfig.set(Feature.POTION_COUNT, on);
		ZenConfig.save();
	}

	private void settings(HudBox box) {
		ZenConfig.save();
		ZenScreen.openModule(box.feature);
		client.setScreen(new ZenScreen());
	}

	// ------------------------------------------------------------ the list of boxes

	/** Every box that could be on screen. */
	private static List<HudBox> all() {
		List<HudBox> list = new ArrayList<>();
		for (HudBox box : HudBox.values()) {
			if (!box.replaced()) list.add(box);
		}
		return list;
	}

	private int columns() {
		return Math.clamp((width - 20) / 90, 3, 5);
	}

	/** Left, top, width and height of a chip in the list. */
	private double[] chip(int index) {
		int columns = columns();
		int rows = (all().size() + columns - 1) / columns;
		double wide = Math.min(86, (width - 20.0) / columns - 3);
		double tall = Math.min(15, (height - 60.0) / rows - 2);
		double left = width / 2.0 - (columns * (wide + 3) - 3) / 2;
		double top = height / 2.0 - (rows * (tall + 2)) / 2 + 8;
		return new double[]{left + (index % columns) * (wide + 3), top + (index / columns) * (tall + 2), wide, tall};
	}

	private Button addingDone() {
		double[] last = chip(all().size() - 1);
		return new Button("Back", width / 2.0 - 30, Math.min(height - BUTTON - 2, last[1] + last[3] + 5), 60, true,
				() -> adding = false);
	}

	private void drawList(DrawContext context, int mouseX, int mouseY) {
		context.fill(0, 0, width, height, 0xC0080808);
		List<HudBox> list = all();
		Ui.drawCentered(context, "Click to add or remove", width / 2.0, chip(0)[1] - 14, Ui.TEXT, true, 1.0F);
		for (int i = 0; i < list.size(); i++) {
			HudBox box = list.get(i);
			double[] at = chip(i);
			boolean on = box.enabled();
			boolean over = Ui.inside(mouseX, mouseY, at[0], at[1], at[2], at[3]);
			if (on) Ui.rrect(context, at[0], at[1], at[2], at[3], 4, Ui.accent(), Ui.accentDeep());
			else Ui.rrect(context, at[0], at[1], at[2], at[3], 4, Ui.withAlpha(0xFFFFFF, over ? 0.20F : 0.09F));
			float scale = (float) Math.clamp((at[2] - 5) / Math.max(1.0F, Ui.width(box.label, true, 1.0F)), 0.5, 0.72);
			Ui.drawCentered(context, Ui.fit(box.label, true, scale, at[2] - 3), at[0] + at[2] / 2, at[1] + (at[3] - 9 * scale) / 2 + 0.4,
					on ? 0xFF101010 : Ui.TEXT, true, scale);
		}
		button(context, addingDone(), mouseX, mouseY);
	}

	// ------------------------------------------------------------ drawing

	// No blur here, so the real HUD stays readable while you move it.
	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		context.fillGradient(0, 0, width, height, 0x500A0A0A, 0x700A0A0A);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		super.render(context, mouseX, mouseY, deltaTicks);
		long now = System.nanoTime();
		float seconds = Math.min(0.1F, (now - lastFrame) / 1.0e9F);
		lastFrame = now;
		if (adding) {
			drawList(context, mouseX, mouseY);
			return;
		}

		int accent = Ui.accent();
		int deep = Ui.accentDeep();

		// Guides show what the box has lined up with.
		if (guideX >= 0) Ui.rrect(context, guideX - 0.5, 0, 1, height, 0, Ui.withAlpha(accent, 0.6F));
		if (guideY >= 0) Ui.rrect(context, 0, guideY - 0.5, width, 1, 0, Ui.withAlpha(accent, 0.6F));

		HudBox named = null;
		for (HudBox box : boxes()) {
			double[] at = box.bounds(width, height);
			boolean chosen = box == selected;
			boolean over = dragging == null && Ui.inside(mouseX, mouseY, at[0], at[1], at[2], at[3]);
			float glow = Ui.approach(hover.getOrDefault(box.name(), 0.0F), over || chosen || box == dragging ? 1.0F : 0.0F, seconds, 16);
			hover.put(box.name(), glow);
			Ui.rrect(context, at[0] - 1, at[1] - 1, at[2] + 2, at[3] + 2, 4, Ui.withAlpha(accent, 0.06F + 0.16F * glow));
			Ui.ring(context, at[0] - 1, at[1] - 1, at[2] + 2, at[3] + 2, 4, chosen ? 2 : 1, Ui.withAlpha(accent, 0.3F + 0.6F * glow));
			if (over || box == dragging || chosen && named == null) named = box;
			// A box with nothing in it yet says what it is for.
			else if (!box.shownNow()) {
				Ui.drawCentered(context, box.label, at[0] + at[2] / 2, at[1] + at[3] / 2 - 3.5, Ui.MUTED, true, 0.7F);
			}
		}

		// The corner you can pull.
		if (selected != null && selected.enabled()) {
			double[] corner = corner(selected);
			Ui.rrect(context, corner[0], corner[1], HANDLE, HANDLE, HANDLE / 2, 0xFFFFFFFF);
			Ui.ring(context, corner[0], corner[1], HANDLE, HANDLE, HANDLE / 2, 1, 0xFF101010);
		}

		// Only the box you are on is named, so the labels never pile up.
		if (named != null) {
			double[] at = named.bounds(width, height);
			double wide = Ui.width(named.label, true, 0.78F) + 12;
			double x = Math.clamp(at[0] + (at[2] - wide) / 2, 2, width - wide - 2);
			double y = at[1] >= 16 ? at[1] - 15 : at[1] + at[3] + 3;
			Ui.rrect(context, x, y, wide, 12, 6, accent, deep);
			Ui.draw(context, named.label, x + 6, y + 2.6, 0xFF101010, true, 0.78F);
		}

		String title = selected == null ? "Edit HUD"
				: selected.label + "  \u00B7  " + Math.round(ZenConfig.boxScale(selected) * 100) + "%  \u00B7  fade "
				+ Math.round((1 - ZenConfig.boxOpacity(selected)) * 100) + "%";
		Ui.drawCentered(context, title, width / 2.0, barY() - 27, Ui.TEXT, true, 1.05F);
		Ui.drawCentered(context, selected == null ? "Click a box to change it  \u2022  Drag to move  \u2022  Pull its corner to resize"
				: "Arrows nudge  \u2022  Shift stops snapping  \u2022  Delete hides", width / 2.0, barY() - 12, Ui.MUTED, false, 0.72F);
		for (Button button : buttons()) button(context, button, mouseX, mouseY);
	}

	private void button(DrawContext context, Button button, int mouseX, int mouseY) {
		boolean over = Ui.inside(mouseX, mouseY, button.x(), button.y(), button.width(), BUTTON);
		boolean solid = button.primary() || over;
		Ui.rrect(context, button.x(), button.y(), button.width(), BUTTON, 7, solid ? Ui.accent() : 0xE8222222,
				solid ? Ui.accentDeep() : 0xE8161616);
		Ui.ring(context, button.x(), button.y(), button.width(), BUTTON, 7, 1, Ui.withAlpha(0xFFFFFF, 0.18F));
		float scale = (float) Math.min(0.76, (button.width() - 5) / Math.max(1.0F, Ui.width(button.label(), true, 1.0F)));
		Ui.drawCentered(context, button.label(), button.x() + button.width() / 2, button.y() + (BUTTON - 9 * scale) / 2.0 + 0.4,
				solid ? 0xFF101010 : Ui.TEXT, true, scale);
	}

	// ------------------------------------------------------------ input

	private double[] corner(HudBox box) {
		double[] at = box.bounds(width, height);
		return new double[]{Math.min(width - HANDLE, at[0] + at[2] - HANDLE / 2), Math.min(height - HANDLE, at[1] + at[3] - HANDLE / 2)};
	}

	private HudBox boxAt(double mouseX, double mouseY) {
		List<HudBox> list = boxes();
		// Topmost (last drawn) box wins.
		for (int i = list.size() - 1; i >= 0; i--) {
			double[] at = list.get(i).bounds(width, height);
			if (Ui.inside(mouseX, mouseY, at[0], at[1], at[2], at[3])) return list.get(i);
		}
		return null;
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		double mouseX = client.mouse.getScaledX(client.getWindow());
		double mouseY = client.mouse.getScaledY(client.getWindow());

		if (adding) {
			if (click.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return true;
			Button back = addingDone();
			if (Ui.inside(mouseX, mouseY, back.x(), back.y(), back.width(), BUTTON)) {
				back.action().run();
				return true;
			}
			List<HudBox> list = all();
			for (int i = 0; i < list.size(); i++) {
				double[] at = chip(i);
				if (Ui.inside(mouseX, mouseY, at[0], at[1], at[2], at[3])) {
					show(list.get(i), !list.get(i).enabled());
					break;
				}
			}
			return true;
		}
		if (click.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			HudBox box = boxAt(mouseX, mouseY);
			if (box != null) settings(box);
			return true;
		}
		if (click.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseClicked(click, doubled);
		for (Button button : buttons()) {
			if (Ui.inside(mouseX, mouseY, button.x(), button.y(), button.width(), BUTTON)) {
				button.action().run();
				return true;
			}
		}
		if (selected != null && selected.enabled()) {
			double[] corner = corner(selected);
			if (Ui.inside(mouseX, mouseY, corner[0] - 2, corner[1] - 2, HANDLE + 4, HANDLE + 4)) {
				double[] at = selected.bounds(width, height);
				resizing = selected;
				startScale = ZenConfig.boxScale(selected);
				startReach = Math.max(4, Math.hypot(mouseX - at[0], mouseY - at[1]));
				return true;
			}
		}
		selected = boxAt(mouseX, mouseY);
		if (selected != null) {
			double[] at = selected.bounds(width, height);
			dragging = selected;
			moving = false;
			pressX = mouseX;
			pressY = mouseY;
			grabX = mouseX - at[0];
			grabY = mouseY - at[1];
		}
		return true;
	}

	/**
	 * Where a box's edge should go on one axis so that it lines up with the screen or another box,
	 * as {new position, line} or {position, -1}.
	 */
	private double[] snap(double position, double size, double screen, HudBox moved, int axis) {
		List<Double> lines = new ArrayList<>(List.of((double) HudBox.MARGIN, screen / 2.0, screen - HudBox.MARGIN));
		for (HudBox box : boxes()) {
			if (box == moved) continue;
			double[] at = box.bounds(width, height);
			lines.add(at[axis]);
			lines.add(at[axis] + at[axis + 2] / 2);
			lines.add(at[axis] + at[axis + 2]);
		}
		double best = SNAP;
		double result = position;
		double line = -1;
		for (double candidate : lines) {
			// The box's near edge, middle and far edge can each meet a line.
			for (double part : new double[]{0, size / 2, size}) {
				double gap = candidate - (position + part);
				if (Math.abs(gap) < Math.abs(best)) {
					best = gap;
					result = position + gap;
					line = candidate;
				}
			}
		}
		return new double[]{result, line};
	}

	@Override
	public boolean mouseDragged(Click click, double offsetX, double offsetY) {
		double mouseX = client.mouse.getScaledX(client.getWindow());
		double mouseY = client.mouse.getScaledY(client.getWindow());
		if (resizing != null) {
			double[] at = resizing.bounds(width, height);
			ZenConfig.setBoxScale(resizing, startScale * Math.hypot(mouseX - at[0], mouseY - at[1]) / startReach);
			return true;
		}
		if (dragging == null) return super.mouseDragged(click, offsetX, offsetY);
		// A plain click selects without pulling the box out of its column.
		if (!moving && Math.hypot(mouseX - pressX, mouseY - pressY) < 3) return true;
		moving = true;

		double[] at = dragging.bounds(width, height);
		double x = mouseX - grabX;
		double y = mouseY - grabY;
		guideX = -1;
		guideY = -1;
		if (!click.hasShift()) {
			double[] across = snap(x, at[2], width, dragging, 0);
			double[] down = snap(y, at[3], height, dragging, 1);
			x = across[0];
			y = down[0];
			guideX = across[1];
			guideY = down[1];
		}
		dragging.moveTo(x, y, at[2], at[3], width, height);
		return true;
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (dragging == null && resizing == null) return super.mouseReleased(click);
		dragging = null;
		resizing = null;
		guideX = -1;
		guideY = -1;
		ZenConfig.save();
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		HudBox box = adding ? null : boxAt(mouseX, mouseY);
		if (box == null) return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
		selected = box;
		resize(box, Math.signum(verticalAmount) * 0.05);
		return true;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (adding && input.isEscape()) {
			adding = false;
			return true;
		}
		if (selected != null && selected.enabled()) {
			int step = input.hasShift() ? 10 : 1;
			int dx = input.isLeft() ? -step : input.isRight() ? step : 0;
			int dy = input.isUp() ? -step : input.isDown() ? step : 0;
			if (dx != 0 || dy != 0) {
				double[] at = selected.bounds(width, height);
				selected.moveTo(at[0] + dx, at[1] + dy, at[2], at[3], width, height);
				// Noted at once, so a held key keeps stepping before the next frame.
				selected.drawnAt(Math.clamp(at[0] + dx, HudBox.MARGIN, width - at[2] - HudBox.MARGIN),
						Math.clamp(at[1] + dy, HudBox.MARGIN, height - at[3] - HudBox.MARGIN), at[2], at[3]);
				ZenConfig.save();
				return true;
			}
			if (input.getKeycode() == GLFW.GLFW_KEY_DELETE || input.getKeycode() == GLFW.GLFW_KEY_BACKSPACE) {
				hide(selected);
				return true;
			}
		}
		return super.keyPressed(input);
	}

	@Override
	public void close() {
		ZenConfig.save();
		client.setScreen(new ZenScreen());
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	/** Used by the game test to show a box as picked. */
	public void select(HudBox box) {
		selected = box;
	}

	/** Used by the game test to look at the list of boxes. */
	public void showList() {
		adding = true;
	}
}
