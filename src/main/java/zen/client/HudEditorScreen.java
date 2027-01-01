package zen.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Drag boxes to move them, scroll over one to resize it and right click it for all its settings.
 */
public class HudEditorScreen extends Screen {
	private static final int SNAP = 4;

	private final Map<String, Float> hover = new HashMap<>();
	private long lastFrame = System.nanoTime();

	private HudBox selected;
	private HudBox dragging;
	private double grabX;
	private double grabY;
	private double pressX;
	private double pressY;
	private boolean moving;
	private boolean snappedX;
	private boolean snappedY;

	private record Button(String label, double x, double y, double width, Runnable action) {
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

	private List<Button> buttons() {
		List<Button> list = new ArrayList<>();
		double y = height / 2.0 + 6;
		if (selected != null) {
			list.add(new Button("Settings", width / 2.0 - 106, y, 68, () -> settings(selected)));
			list.add(new Button("Reset box", width / 2.0 - 34, y, 68, () -> ZenConfig.resetBox(selected)));
		} else {
			list.add(new Button("Reset all", width / 2.0 - 72, y, 68, ZenConfig::resetPositions));
		}
		list.add(new Button("Done", selected != null ? width / 2.0 + 38 : width / 2.0 + 4, y, 68, this::close));
		return list;
	}

	private void settings(HudBox box) {
		ZenConfig.save();
		ZenScreen.openModule(box.feature);
		client.setScreen(new ZenScreen());
	}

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

		int accent = Ui.accent();
		int deep = Ui.accentDeep();

		// Centre guides appear while a box is close enough to snap.
		if (snappedX) Ui.rrect(context, width / 2.0 - 0.5, 0, 1, height, 0, Ui.withAlpha(accent, 0.55F));
		if (snappedY) Ui.rrect(context, 0, height / 2.0 - 0.5, width, 1, 0, Ui.withAlpha(accent, 0.55F));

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

		// Only the box you are on is named, so the labels never pile up.
		if (named != null) {
			double[] at = named.bounds(width, height);
			double wide = Ui.width(named.label, true, 0.78F) + 12;
			double x = Math.clamp(at[0] + (at[2] - wide) / 2, 2, width - wide - 2);
			double y = at[1] >= 16 ? at[1] - 15 : at[1] + at[3] + 3;
			Ui.rrect(context, x, y, wide, 12, 6, accent, deep);
			Ui.draw(context, named.label, x + 6, y + 2.6, 0xFF101010, true, 0.78F);
		}

		Ui.drawCentered(context, selected == null ? "Edit HUD" : selected.label, width / 2.0, height / 2.0 - 24, Ui.TEXT, true, 1.15F);
		Ui.drawCentered(context, "Drag to move  \u2022  Scroll to resize  \u2022  Right click for settings", width / 2.0,
				height / 2.0 - 8, Ui.MUTED, false, 0.76F);
		for (Button button : buttons()) {
			boolean over = Ui.inside(mouseX, mouseY, button.x(), button.y(), button.width(), 17);
			boolean primary = button.label().equals("Done");
			Ui.rrect(context, button.x(), button.y(), button.width(), 17, 8.5,
					primary || over ? accent : 0xE0202020, primary || over ? deep : 0xE0161616);
			Ui.ring(context, button.x(), button.y(), button.width(), 17, 8.5, 1, Ui.withAlpha(0xFFFFFF, 0.18F));
			Ui.drawCentered(context, button.label(), button.x() + button.width() / 2, button.y() + 4.8,
					primary || over ? 0xFF101010 : Ui.TEXT, true, 0.82F);
		}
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

		if (click.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			HudBox box = boxAt(mouseX, mouseY);
			if (box != null) settings(box);
			return true;
		}
		if (click.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseClicked(click, doubled);
		for (Button button : buttons()) {
			if (Ui.inside(mouseX, mouseY, button.x(), button.y(), button.width(), 17)) {
				button.action().run();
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

	@Override
	public boolean mouseDragged(Click click, double offsetX, double offsetY) {
		if (dragging == null) return super.mouseDragged(click, offsetX, offsetY);
		double mouseX = client.mouse.getScaledX(client.getWindow());
		double mouseY = client.mouse.getScaledY(client.getWindow());
		// A plain click selects without pulling the box out of its column.
		if (!moving && Math.hypot(mouseX - pressX, mouseY - pressY) < 3) return true;
		moving = true;

		double[] at = dragging.bounds(width, height);
		double x = mouseX - grabX;
		double y = mouseY - grabY;
		snappedX = Math.abs(x + at[2] / 2 - width / 2.0) < SNAP;
		snappedY = Math.abs(y + at[3] / 2 - height / 2.0) < SNAP;
		if (snappedX) x = width / 2.0 - at[2] / 2;
		if (snappedY) y = height / 2.0 - at[3] / 2;
		dragging.moveTo(x, y, at[2], at[3], width, height);
		return true;
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (dragging == null) return super.mouseReleased(click);
		dragging = null;
		snappedX = false;
		snappedY = false;
		ZenConfig.save();
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		HudBox box = boxAt(mouseX, mouseY);
		if (box == null) return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
		selected = box;
		ZenConfig.setBoxScale(box, ZenConfig.boxScale(box) + Math.signum(verticalAmount) * 0.05);
		ZenConfig.save();
		return true;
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
}
