package zen.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Move and dress the HUD. Drag boxes (they line up with each other and the screen), pull the corner
 * or scroll to resize and nudge with the arrow keys. The small button in the middle slides out a side
 * panel that lists every box, switches it on or off and holds the look of the one you picked. The
 * panel follows an idea from Velo Client (MIT, see assets/zen/licenses).
 */
public class HudEditorScreen extends Screen {
	/** How near a line must be before a box jumps to it. */
	private static final int SNAP = 4;
	/** How far outside a box a press still picks it, so thin lines are easy to hit. */
	private static final double REACH = 4;
	private static final double HANDLE = 8;
	private static final double ROW = 18;
	private static final double GROUP = 14;
	private static final double MARGIN = 6;
	private static final double HEAD = 24;
	private static final double FOOT = 24;

	private final Map<String, Float> anim = new HashMap<>();
	private final Scroller scroller = new Scroller();
	private long lastFrame = System.nanoTime();
	private float seconds;
	private float appear;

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

	/** Whether the side panel is out, and how far it has slid, 0 to 1. */
	private boolean open;
	private float slid;
	private boolean left = ZenConfig.editorLeft();
	/** The box whose look the panel shows, or null for the list of boxes. */
	private HudBox detail;
	private float turned = 1;
	private Settings.Slider sliding;
	/** A press in the panel is a tap unless the pointer moves, in which case it scrolls. */
	private boolean panelPressed;
	private boolean swiped;
	private float pressScroll;
	/** The highlight that travels from box to box. */
	private double[] halo;

	private record Button(String label, double x, double y, double width, boolean primary, Runnable action) {
		static final double TALL = 16;

		boolean holds(double mouseX, double mouseY) {
			return Ui.inside(mouseX, mouseY, x, y, width, TALL);
		}
	}

	/** One line of the panel's list: a group title when the box is null. */
	private record Item(String title, HudBox box, double y) {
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

	private float ease(String key, boolean target, float speed) {
		float value = Ui.approach(anim.getOrDefault(key, 0.0F), target ? 1.0F : 0.0F, seconds, speed);
		anim.put(key, value);
		return value;
	}

	private static float smooth(float t) {
		float back = 1 - t;
		return 1 - back * back * back;
	}

	// ------------------------------------------------------------ picking

	private static double gap(double[] at, double x, double y) {
		double dx = Math.max(0, Math.max(at[0] - x, x - at[0] - at[2]));
		double dy = Math.max(0, Math.max(at[1] - y, y - at[1] - at[3]));
		return Math.hypot(dx, dy);
	}

	/**
	 * The box under the pointer. Where boxes overlap the smallest wins, so nothing hides behind a
	 * bigger one; just outside a box, the nearest one counts.
	 */
	private HudBox boxAt(double mouseX, double mouseY) {
		HudBox best = null;
		double bestGap = REACH;
		double bestArea = Double.MAX_VALUE;
		for (HudBox box : boxes()) {
			double[] at = box.bounds(width, height);
			double gap = gap(at, mouseX, mouseY);
			double area = at[2] * at[3];
			if (gap < bestGap || gap == bestGap && area <= bestArea) {
				best = box;
				bestGap = gap;
				bestArea = area;
			}
		}
		return best;
	}

	// ------------------------------------------------------------ changes

	private void resize(HudBox box, double by) {
		ZenConfig.setBoxScale(box, ZenConfig.boxScale(box) + by);
		ZenConfig.save();
		UiSounds.slider();
	}

	private static void show(HudBox box, boolean on) {
		ZenConfig.set(box.feature, on);
		if (box == HudBox.ITEMS) ZenConfig.set(Feature.POTION_COUNT, on);
		ZenConfig.save();
		UiSounds.toggle(on);
	}

	private void hide(HudBox box) {
		show(box, false);
		if (selected == box) selected = null;
		if (detail == box) look(null);
	}

	private void settings(HudBox box) {
		ZenConfig.save();
		ZenScreen.openModule(box.feature);
		client.setScreen(new ZenScreen());
	}

	private void openPanel(HudBox box) {
		if (!open) UiSounds.expand();
		open = true;
		look(box);
	}

	private void closePanel() {
		if (open) UiSounds.collapse();
		open = false;
		sliding = null;
		panelPressed = false;
	}

	/** Shows a box's look in the panel, or the list when null. */
	private void look(HudBox box) {
		if (detail == box) return;
		detail = box;
		turned = 0;
		sliding = null;
		scroller.jump(0);
	}

	/** Picks a box and, if the panel would cover it, sends the panel to the other side. */
	private void pick(HudBox box) {
		selected = box;
		if (open) look(box);
		if (box == null || !open) return;
		double[] at = box.bounds(width, height);
		boolean covered = left ? at[0] < panelWidth() + MARGIN : at[0] + at[2] > width - panelWidth() - MARGIN;
		if (covered) {
			left = at[0] + at[2] / 2 >= width / 2.0;
			slid = 0;
		}
	}

	// ------------------------------------------------------------ the panel's places

	private double panelWidth() {
		return Math.clamp(width * 0.40, 150, 196);
	}

	private double panelX() {
		double wide = panelWidth();
		double hidden = (1 - smooth(slid)) * (wide + MARGIN + 4);
		return left ? MARGIN - hidden : width - wide - MARGIN + hidden;
	}

	private double listTop() {
		return MARGIN + HEAD;
	}

	private double listBottom() {
		return height - MARGIN - FOOT;
	}

	private double innerX() {
		return panelX() + 6;
	}

	private double innerWidth() {
		return panelWidth() - 14;
	}

	private boolean overPanel(double mouseX, double mouseY) {
		return open && Ui.inside(mouseX, mouseY, panelX(), MARGIN, panelWidth(), height - 2 * MARGIN);
	}

	private List<Item> items() {
		List<Item> items = new ArrayList<>();
		double y = 0;
		for (boolean text : new boolean[]{false, true}) {
			items.add(new Item(text ? "Text lines" : "Panels", null, y));
			y += GROUP;
			for (HudBox box : HudBox.values()) {
				if (box.replaced() || (box.stack >= 0) != text) continue;
				items.add(new Item(null, box, y));
				y += ROW + 2;
			}
			y += 3;
		}
		return items;
	}

	private List<Settings.Setting> rows() {
		List<Settings.Setting> rows = Settings.box(detail);
		HudBox box = detail;
		rows.add(new Settings.Action("All module settings", "Open", () -> settings(box)));
		return rows;
	}

	private float maxScroll() {
		double content;
		if (detail == null) {
			List<Item> items = items();
			content = items.get(items.size() - 1).y() + ROW;
		} else {
			content = SettingsView.height(rows());
		}
		return (float) Math.max(0, content - (listBottom() - listTop()));
	}

	private List<Button> panelButtons() {
		List<Button> list = new ArrayList<>();
		double x = panelX();
		double wide = panelWidth();
		list.add(new Button("\u00D7", x + wide - 22, MARGIN + 4, 16, false, this::closePanel));
		list.add(new Button("\u21C4", x + wide - 41, MARGIN + 4, 16, false, () -> {
			left = !left;
			ZenConfig.setEditorLeft(left);
			slid = 0;
			UiSounds.tab();
		}));
		if (detail != null) {
			list.add(new Button("\u2039", x + 6, MARGIN + 4, 16, false, () -> {
				look(null);
				selected = null;
				UiSounds.back();
			}));
		}
		double y = height - MARGIN - FOOT + 4;
		double half = (wide - 16) / 2;
		HudBox box = detail;
		if (box == null) {
			list.add(new Button("Reset all", x + 6, y, half, false, () -> {
				ZenConfig.resetPositions();
				UiSounds.click();
			}));
		} else {
			list.add(new Button(box.enabled() ? "Hide" : "Show", x + 6, y, half, false, () -> show(box, !box.enabled())));
		}
		list.add(new Button("Done", x + 10 + half, y, half, true, this::close));
		return list;
	}

	/** The small buttons in the middle of the screen, there while the panel is away. */
	private List<Button> middleButtons() {
		List<Button> list = new ArrayList<>();
		if (open) return list;
		double y = height / 2.0 + 12;
		HudBox box = selected;
		double total = 74 + 4 + 44 + (box == null ? 0 : 4 + 52);
		double x = width / 2.0 - total / 2;
		list.add(new Button("\u262F  Modules", x, y, 74, false, () -> openPanel(null)));
		x += 78;
		if (box != null) {
			list.add(new Button("Options", x, y, 52, false, () -> openPanel(box)));
			x += 56;
		}
		list.add(new Button("Done", x, y, 44, true, this::close));
		return list;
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
		seconds = Math.min(0.1F, (now - lastFrame) / 1.0e9F);
		lastFrame = now;
		appear = Math.min(1.0F, appear + seconds * 5);
		slid = Math.clamp(slid + (open ? seconds : -seconds) * 4.5F, 0.0F, 1.0F);
		turned = Math.min(1.0F, turned + seconds * 6);

		Ui.setAlpha(smooth(appear));
		try {
			drawBoxes(context, mouseX, mouseY);
			if (slid < 1) drawMiddle(context, mouseX, mouseY);
			if (slid > 0) drawPanel(context, mouseX, mouseY);
		} finally {
			Ui.setAlpha(1.0F);
		}
	}

	private void drawBoxes(DrawContext context, int mouseX, int mouseY) {
		int accent = Ui.accent();
		int deep = Ui.accentDeep();

		// Guides show what the box has lined up with.
		if (guideX >= 0) Ui.rrect(context, guideX - 0.5, 0, 1, height, 0, Ui.withAlpha(accent, 0.6F));
		if (guideY >= 0) Ui.rrect(context, 0, guideY - 0.5, width, 1, 0, Ui.withAlpha(accent, 0.6F));

		boolean onPanel = overPanel(mouseX, mouseY);
		HudBox under = dragging != null ? dragging : onPanel ? hoveredRow(mouseX, mouseY) : boxAt(mouseX, mouseY);
		if (under != null && !under.enabled()) under = null;

		for (HudBox box : boxes()) {
			double[] at = box.bounds(width, height);
			boolean chosen = box == selected;
			float glow = ease("box" + box.name(), box == under || chosen, 16);
			double grow = 1 + glow;
			Ui.rrect(context, at[0] - grow, at[1] - grow, at[2] + 2 * grow, at[3] + 2 * grow, 4,
					Ui.withAlpha(accent, 0.05F + 0.13F * glow));
			Ui.ring(context, at[0] - grow, at[1] - grow, at[2] + 2 * grow, at[3] + 2 * grow, 4, 1,
					Ui.withAlpha(accent, 0.22F + 0.45F * glow));
			// A box with nothing in it yet says what it is for.
			if (!box.shownNow() && box != under) {
				Ui.drawCentered(context, box.label, at[0] + at[2] / 2, at[1] + at[3] / 2 - 3.5, Ui.MUTED, true, 0.7F);
			}
		}

		if (selected != null && selected.enabled()) {
			double[] at = selected.bounds(width, height);
			if (halo == null) halo = at.clone();
			// It flies to a newly picked box, then sticks to it while you drag.
			for (int i = 0; i < 4; i++) {
				halo[i] = dragging != null || resizing != null ? at[i] : at[i] + (halo[i] - at[i]) * Math.exp(-22 * seconds);
			}
			Ui.ring(context, halo[0] - 3, halo[1] - 3, halo[2] + 6, halo[3] + 6, 5, 2, Ui.withAlpha(accent, 0.95F));

			double[] corner = corner(selected);
			float big = ease("handle", resizing != null || onHandle(mouseX, mouseY), 18);
			Ui.rrect(context, corner[0] - big, corner[1] - big, HANDLE + 2 * big, HANDLE + 2 * big, HANDLE, 0xFFFFFFFF);
			Ui.ring(context, corner[0] - big, corner[1] - big, HANDLE + 2 * big, HANDLE + 2 * big, HANDLE, 1, 0xFF101010);

			double[] cross = cross(selected);
			float over = ease("cross", Ui.inside(mouseX, mouseY, cross[0], cross[1], HANDLE + 1, HANDLE + 1), 18);
			Ui.rrect(context, cross[0], cross[1], HANDLE + 1, HANDLE + 1, HANDLE, Ui.mix(0xF0222222, 0xFFFF5566, over));
			Ui.ring(context, cross[0], cross[1], HANDLE + 1, HANDLE + 1, HANDLE, 1, 0x70FFFFFF);
			Ui.drawCentered(context, "\u00D7", cross[0] + (HANDLE + 1) / 2, cross[1] + 0.6, 0xFFFFFFFF, true, 0.85F);
		} else {
			halo = null;
		}

		// Only the box you are on is named, so the labels never pile up.
		HudBox named = under != null ? under : selected;
		if (named != null && named.enabled()) {
			double[] at = named.bounds(width, height);
			String label = named.label + "  " + Math.round(ZenConfig.boxScale(named) * 100) + "%";
			double wide = Ui.width(label, true, 0.74F) + 12;
			double x = Math.clamp(at[0] + (at[2] - wide) / 2, 2, width - wide - 2);
			double y = at[1] >= 18 ? at[1] - 17 : at[1] + at[3] + 6;
			Ui.rrect(context, x, y, wide, 12, 6, accent, deep);
			Ui.draw(context, label, x + 6, y + 2.7, 0xFF101010, true, 0.74F);
		}
	}

	private void drawMiddle(DrawContext context, int mouseX, int mouseY) {
		// It steps back while you drag, so it never hides where you are going.
		float here = (1 - smooth(slid)) * (1 - 0.8F * ease("away", dragging != null && moving || resizing != null, 12));
		Ui.setAlpha(smooth(appear) * here);
		for (Button button : middleButtons()) button(context, button, mouseX, mouseY);
		if (!open) {
			Ui.drawCentered(context, "Drag to move  \u2022  Right-click a box for its options  \u2022  Shift stops snapping",
					width / 2.0, height / 2.0 + 33, Ui.MUTED, false, 0.66F);
		}
		Ui.setAlpha(smooth(appear));
	}

	private void button(DrawContext context, Button button, int mouseX, int mouseY) {
		float over = ease("button" + button.label(), button.holds(mouseX, mouseY), 18);
		double grow = over * 0.8;
		double x = button.x() - grow;
		double y = button.y() - grow;
		double wide = button.width() + 2 * grow;
		double tall = Button.TALL + 2 * grow;
		boolean solid = button.primary();
		int top = solid ? Ui.accent() : Ui.mix(0xE8222222, Ui.accent(), over);
		int bottom = solid ? Ui.accentDeep() : Ui.mix(0xE8161616, Ui.accentDeep(), over);
		Ui.rrect(context, x, y, wide, tall, 7, top, bottom);
		Ui.ring(context, x, y, wide, tall, 7, 1, Ui.withAlpha(0xFFFFFF, 0.16F + 0.25F * over));
		float scale = (float) Math.min(0.76, (button.width() - 5) / Math.max(1.0F, Ui.width(button.label(), true, 1.0F)));
		Ui.drawCentered(context, button.label(), button.x() + button.width() / 2, button.y() + (Button.TALL - 9 * scale) / 2.0 + 0.4,
				solid || over > 0.5F ? 0xFF101010 : Ui.TEXT, true, scale);
	}

	private void drawPanel(DrawContext context, int mouseX, int mouseY) {
		double x = panelX();
		double wide = panelWidth();
		double tall = height - 2 * MARGIN;
		int body = Ui.withAlpha(ZenConfig.MENU_COLORS[ZenConfig.menuColorIndex()], (float) ZenConfig.menuOpacity());
		if (Glass.ready()) {
			Ui.liquid(context, x, MARGIN, wide, tall, 10, body);
		} else {
			Ui.shadow(context, x, MARGIN, wide, tall, 10, 5, 0.45F);
			Ui.rrect(context, x, MARGIN, wide, tall, 10, body);
		}
		Ui.ring(context, x, MARGIN, wide, tall, 10, 1, 0x30FFFFFF);
		Ui.rrect(context, x + 1, MARGIN + HEAD - 1, wide - 2, 0.5, 0, 0x22FFFFFF);
		Ui.rrect(context, x + 1, height - MARGIN - FOOT, wide - 2, 0.5, 0, 0x22FFFFFF);

		String title = detail == null ? "HUD" : detail.label;
		double titleX = x + (detail == null ? 10 : 27);
		Ui.draw(context, Ui.fit(title, true, 0.95F, x + wide - 45 - titleX), titleX, MARGIN + 8, Ui.TEXT, true, 0.95F);
		if (detail == null) {
			long on = boxes().size();
			Ui.draw(context, on + " showing", titleX + Ui.width(title, true, 0.95F) + 6, MARGIN + 9.5, Ui.FAINT, false, 0.66F);
		}
		for (Button button : panelButtons()) button(context, button, mouseX, mouseY);

		scroller.update(seconds, maxScroll());
		context.enableScissor((int) x, (int) listTop(), (int) (x + wide), (int) listBottom());
		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate((1 - smooth(turned)) * (detail == null ? -16 : 16), 0.0F);
		float alpha = smooth(appear) * turned;
		Ui.setAlpha(alpha);
		if (detail == null) {
			drawList(context, mouseX, mouseY);
		} else {
			SettingsView.draw(context, rows(), innerX(), listTop() + 3 - scroller.at(), innerWidth(), listTop(), listBottom(),
					mouseX, mouseY, null);
		}
		Ui.setAlpha(smooth(appear));
		matrices.popMatrix();
		context.disableScissor();

		float most = maxScroll();
		if (most > 0) {
			double track = listBottom() - listTop() - 4;
			double length = Math.max(12, track * track / (track + most));
			Ui.rrect(context, x + wide - 5, listTop() + 2 + (track - length) * scroller.at() / most, 2, length, 1,
					Ui.withAlpha(0xFFFFFF, 0.28F));
		}
	}

	private HudBox hoveredRow(double mouseX, double mouseY) {
		if (detail != null || mouseY < listTop() || mouseY >= listBottom()) return null;
		for (Item item : items()) {
			if (item.box() != null && Ui.inside(mouseX, mouseY, innerX(), listTop() + 3 + item.y() - scroller.at(),
					innerWidth(), ROW)) return item.box();
		}
		return null;
	}

	private void drawList(DrawContext context, int mouseX, int mouseY) {
		double x = innerX();
		double wide = innerWidth();
		HudBox under = hoveredRow(mouseX, mouseY);
		for (Item item : items()) {
			double y = listTop() + 3 + item.y() - scroller.at();
			if (y + ROW < listTop() || y > listBottom()) continue;
			HudBox box = item.box();
			if (box == null) {
				Ui.draw(context, item.title().toUpperCase(), x + 2, y + 4, 0xFFAEAEAE, true, 0.62F);
				continue;
			}
			boolean on = box.enabled();
			float over = ease("row" + box.name(), box == under, 18);
			float lit = ease("on" + box.name(), on, 14);
			Ui.rrect(context, x, y, wide, ROW, 5, Ui.mix(0x0DFFFFFF, 0x22FFFFFF, over));
			if (box == selected) Ui.ring(context, x, y, wide, ROW, 5, 1, Ui.accent());

			Matrix3x2fStack matrices = context.getMatrices();
			matrices.pushMatrix();
			matrices.translate((float) (x + 10 + over * 1.5), (float) (y + ROW / 2));
			matrices.scale(0.72F, 0.72F);
			context.drawItem(Icons.of(box.feature), -8, -8);
			matrices.popMatrix();

			Ui.draw(context, Ui.fit(box.label, true, 0.74F, wide - 48), x + 20 + over * 1.5, y + 5.6,
					Ui.mix(0xFF8A8A8A, 0xFFFFFFFF, lit), true, 0.74F);
			Ui.toggle(context, x + wide - 21, y + 4.5, 17, 9, lit, Ui.accent(), Ui.accentDeep());
		}
	}

	// ------------------------------------------------------------ input

	private double[] corner(HudBox box) {
		double[] at = box.bounds(width, height);
		return new double[]{Math.min(width - HANDLE, at[0] + at[2] - 2), Math.min(height - HANDLE, at[1] + at[3] - 2)};
	}

	private double[] cross(HudBox box) {
		double[] at = box.bounds(width, height);
		return new double[]{Math.min(width - HANDLE - 1, at[0] + at[2] - 2), Math.max(0, at[1] - HANDLE + 1)};
	}

	private boolean onHandle(double mouseX, double mouseY) {
		if (selected == null || !selected.enabled()) return false;
		double[] corner = corner(selected);
		return Ui.inside(mouseX, mouseY, corner[0] - 2, corner[1] - 2, HANDLE + 4, HANDLE + 4);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		double mouseX = client.mouse.getScaledX(client.getWindow());
		double mouseY = client.mouse.getScaledY(client.getWindow());
		boolean primary = click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT;

		if (overPanel(mouseX, mouseY)) {
			if (primary) pressPanel(mouseX, mouseY);
			return true;
		}
		if (click.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			HudBox box = boxAt(mouseX, mouseY);
			if (box != null) {
				UiSounds.click();
				openPanel(box);
				pick(box);
			}
			return true;
		}
		if (!primary) return super.mouseClicked(click, doubled);
		for (Button button : middleButtons()) {
			if (button.holds(mouseX, mouseY)) {
				UiSounds.click();
				button.action().run();
				return true;
			}
		}
		if (selected != null && selected.enabled()) {
			double[] cross = cross(selected);
			if (Ui.inside(mouseX, mouseY, cross[0], cross[1], HANDLE + 1, HANDLE + 1)) {
				hide(selected);
				return true;
			}
			if (onHandle(mouseX, mouseY)) {
				double[] at = selected.bounds(width, height);
				resizing = selected;
				startScale = ZenConfig.boxScale(selected);
				startReach = Math.max(4, Math.hypot(mouseX - at[0], mouseY - at[1]));
				UiSounds.pickUp();
				return true;
			}
		}
		HudBox box = boxAt(mouseX, mouseY);
		if (box == null) {
			// A press on nothing lets go.
			selected = null;
			if (open) look(null);
			return true;
		}
		double[] at = box.bounds(width, height);
		pick(box);
		dragging = box;
		moving = false;
		pressX = mouseX;
		pressY = mouseY;
		grabX = mouseX - at[0];
		grabY = mouseY - at[1];
		UiSounds.pickUp();
		return true;
	}

	private void pressPanel(double mouseX, double mouseY) {
		for (Button button : panelButtons()) {
			if (button.holds(mouseX, mouseY)) {
				button.action().run();
				return;
			}
		}
		if (mouseY < listTop() || mouseY >= listBottom()) return;
		// A press on a slider's track drags it; anywhere else may scroll.
		if (detail != null) {
			double top = listTop() + 3 - scroller.at();
			double y = top;
			for (Settings.Setting row : rows()) {
				if (row instanceof Settings.Slider && Ui.inside(mouseX, mouseY, innerX(), y, innerWidth(), row.height())) {
					sliding = SettingsView.click(rows(), innerX(), top, innerWidth(), mouseX, mouseY).drag();
					if (sliding != null) return;
				}
				y += row.height() + SettingsView.GAP;
			}
		}
		panelPressed = true;
		swiped = false;
		pressX = mouseX;
		pressY = mouseY;
		scroller.grab();
		pressScroll = scroller.at();
	}

	/** The button came up in the panel without scrolling. */
	private void tapPanel(double mouseX, double mouseY) {
		if (detail != null) {
			SettingsView.click(rows(), innerX(), listTop() + 3 - scroller.at(), innerWidth(), mouseX, mouseY);
			ZenConfig.save();
			return;
		}
		HudBox box = hoveredRow(mouseX, mouseY);
		if (box == null) return;
		if (mouseX >= innerX() + innerWidth() - 26) {
			show(box, !box.enabled());
			if (!box.enabled() && selected == box) selected = null;
			return;
		}
		if (!box.enabled()) show(box, true);
		else UiSounds.click();
		pick(box);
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
		if (sliding != null) {
			SettingsView.slide(sliding, innerX(), innerWidth(), mouseX);
			return true;
		}
		if (panelPressed) {
			if (Math.abs(mouseY - pressY) > 4) swiped = true;
			if (swiped) scroller.drag(pressScroll - (float) (mouseY - pressY), maxScroll());
			return true;
		}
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
		if (sliding != null) {
			sliding = null;
			ZenConfig.save();
			return true;
		}
		if (panelPressed) {
			panelPressed = false;
			scroller.release();
			if (!swiped) tapPanel(pressX, pressY);
			return true;
		}
		if (dragging == null && resizing == null) return super.mouseReleased(click);
		if (dragging != null && moving || resizing != null) UiSounds.drop();
		dragging = null;
		resizing = null;
		moving = false;
		guideX = -1;
		guideY = -1;
		ZenConfig.save();
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (overPanel(mouseX, mouseY)) {
			scroller.wheel(verticalAmount, maxScroll());
			return true;
		}
		HudBox box = boxAt(mouseX, mouseY);
		if (box == null) return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
		pick(box);
		resize(box, Math.signum(verticalAmount) * 0.05);
		return true;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (input.isEscape() && open) {
			if (detail != null) {
				look(null);
				selected = null;
				UiSounds.back();
			} else {
				closePanel();
			}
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

	/** The middle of the button that brings the panel out. For the automatic tests, like the ones below. */
	public double[] modulesButton() {
		Button button = middleButtons().getFirst();
		return new double[]{button.x() + button.width() / 2, button.y() + Button.TALL / 2};
	}

	/** The middle of a box's row in the panel's list, or of the switch at its end. */
	public double[] rowPoint(HudBox box, boolean onSwitch) {
		for (Item item : items()) {
			if (item.box() == box) {
				return new double[]{innerX() + (onSwitch ? innerWidth() - 12 : innerWidth() / 3),
						listTop() + 3 + item.y() - scroller.at() + ROW / 2};
			}
		}
		return null;
	}

	/** The box whose look the panel is showing, or null. */
	public HudBox shownBox() {
		return detail;
	}

	public boolean panelOpen() {
		return open;
	}

	/** Used by the game test to show a box as picked, with its options out. */
	public void select(HudBox box) {
		selected = box;
		open = true;
		slid = 1;
		appear = 1;
		look(box);
		turned = 1;
	}

	/** Used by the game test to look at the panel's list of boxes. */
	public void showList() {
		open = true;
		slid = 1;
		appear = 1;
	}
}
