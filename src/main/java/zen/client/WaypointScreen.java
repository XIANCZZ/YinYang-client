package zen.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.List;

/** Add, hide and delete saved spots. Built for tapping: the names are ready made. */
public class WaypointScreen extends Screen {
	private static final String[] NAMES = {"Home", "Base", "Mine", "Farm", "Portal", "Spot"};
	private static final int ROW = 22;

	private int panelX;
	private int panelY;
	private int panelWidth;
	private int panelHeight;
	private int listTop;
	private int listBottom;
	private float scroll;
	private double pressY;
	private float pressScroll;
	private boolean pressed;
	private boolean dragged;

	public WaypointScreen() {
		super(Text.literal("Waypoints"));
	}

	@Override
	protected void init() {
		panelWidth = Math.min(width - 12, 270);
		panelHeight = Math.min(height - 12, 196);
		panelX = (width - panelWidth) / 2;
		panelY = (height - panelHeight) / 2;
		listTop = panelY + 70;
		listBottom = panelY + panelHeight - 8;
	}

	private int nameWidth() {
		return (panelWidth - 20 - 2 * 4) / 3;
	}

	private int nameX(int index) {
		return panelX + 10 + (index % 3) * (nameWidth() + 4);
	}

	private int nameY(int index) {
		return panelY + 30 + (index / 3) * 19;
	}

	private float maxScroll() {
		return Math.max(0, Waypoints.all().size() * ROW - (listBottom - listTop));
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		context.fillGradient(0, 0, width, height, 0x40080808, 0x70080808);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		super.render(context, mouseX, mouseY, deltaTicks);
		int accent = Ui.accent();
		int deep = Ui.accentDeep();

		if (Glass.ready()) {
			Ui.liquid(context, panelX, panelY, panelWidth, panelHeight, 14, 0xB00E0E0E);
		} else {
			Ui.shadow(context, panelX, panelY, panelWidth, panelHeight, 14, 5, 0.45F);
			Ui.rrect(context, panelX, panelY, panelWidth, panelHeight, 14, 0xF2212121, 0xF20E0E0E);
			Ui.ring(context, panelX, panelY, panelWidth, panelHeight, 14, 1, Ui.withAlpha(0xFFFFFF, 0.18F));
		}

		Ui.draw(context, "Waypoints", panelX + 11, panelY + 10, Ui.TEXT, true, 1.2F);
		Ui.drawRight(context, "tap to save here", panelX + panelWidth - 28, panelY + 12, Ui.MUTED, false, 0.75F);
		Ui.drawCentered(context, "\u00D7", panelX + panelWidth - 15, panelY + 10, Ui.MUTED, false, 1.15F);

		for (int i = 0; i < NAMES.length; i++) {
			int x = nameX(i);
			int y = nameY(i);
			boolean over = Ui.inside(mouseX, mouseY, x, y, nameWidth(), 16);
			Ui.rrect(context, x, y, nameWidth(), 16, 8,
					over ? Ui.withAlpha(accent, 0.5F) : Ui.withAlpha(0xFFFFFF, 0.09F),
					over ? Ui.withAlpha(deep, 0.4F) : Ui.withAlpha(0xFFFFFF, 0.04F));
			Ui.ring(context, x, y, nameWidth(), 16, 8, 1, Ui.withAlpha(accent, 0.45F));
			Ui.drawCentered(context, "+ " + NAMES[i], x + nameWidth() / 2.0, y + 4, Ui.TEXT, true, 0.85F);
		}

		List<Waypoint> list = Waypoints.all();
		scroll = Math.clamp(scroll, 0.0F, maxScroll());
		if (list.isEmpty()) {
			Ui.drawCentered(context, "Nothing saved in this world yet", width / 2.0, listTop + 16, Ui.FAINT, false, 0.85F);
			return;
		}
		context.enableScissor(panelX, listTop, panelX + panelWidth, listBottom);
		for (int i = 0; i < list.size(); i++) {
			Waypoint point = list.get(i);
			double y = listTop + i * ROW - scroll;
			if (y + ROW < listTop || y > listBottom) continue;
			int x = panelX + 10;
			int w = panelWidth - 20;
			Ui.rrect(context, x, y, w, ROW - 3, 7, Ui.withAlpha(0xFFFFFF, 0.07F), Ui.withAlpha(0xFFFFFF, 0.03F));
			Ui.rrect(context, x + 7, y + 6, 7, 7, 3.5, point.shown ? point.color : Ui.withAlpha(point.color, 0.25F));
			boolean here = Waypoints.here(point);
			Ui.draw(context, Ui.fit(point.name, true, 0.9F, w * 0.34), x + 20, y + 5.5, point.shown ? Ui.TEXT : Ui.FAINT, true, 0.9F);
			String where = String.format("%.0f %.0f %.0f", point.x, point.y, point.z)
					+ (here ? "  \u00B7  " + Math.round(Waypoints.distance(point)) + "m" : "  \u00B7  " + point.dimension.replace("the_", ""));
			Ui.drawRight(context, Ui.fit(where, false, 0.75F, w * 0.52), x + w - 22, y + 6, Ui.MUTED, false, 0.75F);
			Ui.drawCentered(context, "\u00D7", x + w - 10, y + 4.5, Ui.BAD, true, 1.0F);
		}
		context.disableScissor();
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (click.button() != 0) return super.mouseClicked(click, doubled);
		double mouseX = client.mouse.getScaledX(client.getWindow());
		double mouseY = client.mouse.getScaledY(client.getWindow());

		if (Ui.inside(mouseX, mouseY, panelX + panelWidth - 24, panelY + 6, 18, 18)) {
			close();
			return true;
		}
		for (int i = 0; i < NAMES.length; i++) {
			if (Ui.inside(mouseX, mouseY, nameX(i), nameY(i), nameWidth(), 16)) {
				Waypoints.add(NAMES[i]);
				scroll = maxScroll();
				return true;
			}
		}
		if (mouseY >= listTop && mouseY < listBottom) {
			pressed = true;
			dragged = false;
			pressY = mouseY;
			pressScroll = scroll;
			return true;
		}
		return super.mouseClicked(click, doubled);
	}

	@Override
	public boolean mouseDragged(Click click, double offsetX, double offsetY) {
		if (!pressed) return super.mouseDragged(click, offsetX, offsetY);
		double mouseY = client.mouse.getScaledY(client.getWindow());
		if (Math.abs(mouseY - pressY) > 4) dragged = true;
		if (dragged) scroll = Math.clamp(pressScroll - (float) (mouseY - pressY), 0.0F, maxScroll());
		return true;
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (!pressed) return super.mouseReleased(click);
		pressed = false;
		if (dragged) return true;

		double mouseX = client.mouse.getScaledX(client.getWindow());
		double mouseY = client.mouse.getScaledY(client.getWindow());
		List<Waypoint> list = Waypoints.all();
		int index = (int) Math.floor((mouseY - listTop + scroll) / ROW);
		if (index < 0 || index >= list.size() || mouseX < panelX + 10 || mouseX > panelX + panelWidth - 10) return true;

		// The cross deletes; anywhere else on the row hides or shows the marker.
		if (mouseX > panelX + panelWidth - 30) list.remove(index);
		else list.get(index).shown = !list.get(index).shown;
		ZenConfig.save();
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		scroll = Math.clamp(scroll - (float) verticalAmount * 22.0F, 0.0F, maxScroll());
		return true;
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
