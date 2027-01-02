package zen.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The Zen menu: a header, a row of tabs, cards in named groups, and a page of settings for each
 * module. The look began from Velo Client's menu (MIT, see assets/zen/licenses).
 */
public class ZenScreen extends Screen {
	private static final int GAP = 5;
	private static final int GROUP_TITLE = 13;

	private static int tab = 0;
	/** The module whose page is open, or null. */
	private static Feature open;
	private static float startScroll;

	private final Map<String, Float> hover = new HashMap<>();
	private final Map<Feature, Float> switches = new HashMap<>();
	private final long openedAt = System.nanoTime();
	private long lastFrame = System.nanoTime();

	private int shownTab = -1;
	private Feature shownPage;
	private float contentFade;
	private float indicatorX = -1;
	private final Scroller scroller = new Scroller();
	/** Which way the page slides in from: -1 left, 1 right, 0 from below. */
	private int slideFrom;
	/** Seconds since the page changed, for cards that arrive one after another. */
	private float sinceChange;
	private boolean heard;
	/** Where the grid was before a module page was opened. */
	private float gridScroll;
	private Settings.Slider dragging;
	private Settings.Key listening;
	private String search = "";
	private boolean searching;
	// A press on the list is a tap unless the finger moves, in which case it scrolls.
	private boolean pressed;
	private boolean swiped;
	private double pressX;
	private double pressY;
	private float pressScroll;
	private boolean turning;
	private double turnX;

	private boolean compact;
	private int panelX;
	private int panelY;
	private int panelWidth;
	private int panelHeight;
	private int headerHeight;
	private int tabHeight;
	private int contentX;
	private int contentWidth;
	private int baseTop;
	private int listTop;
	private int listBottom;
	private int previewWidth;
	private int cardHeight;

	public ZenScreen() {
		super(Text.literal("YinYang Client"));
	}

	public static int tabCount() {
		return Menu.SECTIONS.size();
	}

	/** Opens the menu on this section next time. */
	public static void selectTab(int index) {
		tab = Math.floorMod(index, Menu.SECTIONS.size());
		open = null;
		startScroll = 0;
	}

	/** Opens the menu on a module's own page next time. */
	public static void openModule(Feature feature) {
		int section = Menu.sectionOf(feature);
		if (section < 0) return;
		selectTab(section);
		open = feature;
	}

	/** The module whose page is showing, or null. */
	public static Feature page() {
		return open;
	}

	/** The middle of a module's card on screen, or null when it is not showing. For the automatic tests. */
	public double[] cardCenter(Feature feature) {
		for (Entry item : items()) {
			if (item.feature() == feature) {
				return new double[]{contentX + item.x() + item.width() / 2, listTop + item.y() - scroller.at() + cardHeight / 2.0};
			}
		}
		return null;
	}

	/** Used by the automatic tests to look further down a page. */
	public static void scrollNext(float amount) {
		startScroll = amount;
	}

	@Override
	protected void init() {
		compact = height < 215;
		panelWidth = Math.min(width - 12, 470);
		panelHeight = Math.min(height - 12, 290);
		panelX = (width - panelWidth) / 2;
		panelY = (height - panelHeight) / 2;
		headerHeight = compact ? 26 : 31;
		tabHeight = compact ? 14 : 17;
		contentX = panelX + 10;
		baseTop = panelY + headerHeight + tabHeight + 5;
		listBottom = panelY + panelHeight - (compact ? 12 : 15);
		cardHeight = compact ? 28 : 34;
		layoutContent();
		if (!heard) {
			heard = true;
			UiSounds.menuOpen();
		}
	}

	private boolean wardrobe() {
		return open == null && search.isEmpty() && tab == Menu.COSMETICS;
	}

	/** A tab that is rows of settings rather than cards. */
	private boolean general() {
		return open == null && search.isEmpty() && (tab == Menu.SETTINGS || tab == Menu.STYLE);
	}

	private void layoutContent() {
		int full = panelX + panelWidth - 9 - contentX;
		previewWidth = wardrobe() ? Math.min(160, full * 2 / 5) : 0;
		contentWidth = previewWidth > 0 ? full - previewWidth - 6 : full;
		listTop = baseTop + (wardrobe() ? FittingRoom.headerHeight(compact) : 0);
	}

	// ------------------------------------------------------------ what is on the page

	/** A card or a group title, with its place in the list. */
	private record Entry(Feature feature, String title, double x, double y, double width) {
	}

	private List<Menu.Group> groups() {
		if (search.isEmpty()) return Menu.SECTIONS.get(tab).groups();
		String wanted = search.toLowerCase(Locale.ROOT);
		List<Feature> found = new ArrayList<>();
		// The first tab holds every module once.
		for (Menu.Section section : Menu.SECTIONS.subList(0, 1)) {
			for (Menu.Group group : section.groups()) {
				for (Feature feature : group.features()) {
					if ((feature.label + " " + feature.description).toLowerCase(Locale.ROOT).contains(wanted)) found.add(feature);
				}
			}
		}
		return List.of(new Menu.Group(found.isEmpty() ? "Nothing matches" : "Found", found));
	}

	/** The group titles and cards, placed from the top of the list. */
	private List<Entry> items() {
		List<Entry> items = new ArrayList<>();
		if (open != null || wardrobe() || general()) return items;
		int columns = Math.clamp((contentWidth + GAP) / 136, 2, 3);
		double cardWidth = (contentWidth - (columns - 1) * GAP) / (double) columns;
		double y = 0;
		for (Menu.Group group : groups()) {
			List<Feature> list = group.features().stream().filter(feature -> !feature.replaced()).toList();
			if (list.isEmpty() && search.isEmpty()) continue;
			items.add(new Entry(null, group.title(), 0, y, contentWidth));
			y += GROUP_TITLE;
			for (int i = 0; i < list.size(); i++) {
				items.add(new Entry(list.get(i), null, (i % columns) * (cardWidth + GAP),
						y + (i / columns) * (cardHeight + GAP), cardWidth));
			}
			y += ((list.size() + columns - 1) / columns) * (cardHeight + GAP) + 2;
		}
		return items;
	}

	/** The setting rows on this page, if it has any. */
	private List<Settings.Setting> rows() {
		if (open != null) return Settings.of(open, this::editHud, this::openWaypoints);
		if (wardrobe()) return Settings.wardrobe(FittingRoom.shown());
		if (general()) return tab == Menu.STYLE ? Settings.style() : Settings.general(this::editHud);
		return List.of();
	}

	/** Where the rows start, from the top of the list. */
	private int rowsTop() {
		return wardrobe() ? FittingRoom.gridHeight(compact, contentWidth) + 6 : 0;
	}

	private int contentHeight() {
		if (open != null || wardrobe() || general()) return rowsTop() + SettingsView.height(rows());
		double bottom = 0;
		for (Entry item : items()) bottom = Math.max(bottom, item.y() + (item.feature() == null ? GROUP_TITLE : cardHeight));
		return (int) bottom;
	}

	private float maxScroll() {
		return Math.max(0, contentHeight() - (listBottom - listTop));
	}

	private float hover(String key, boolean target, float seconds) {
		float value = Ui.approach(hover.getOrDefault(key, 0.0F), target ? 1.0F : 0.0F, seconds, 16);
		hover.put(key, value);
		return value;
	}

	private void editHud() {
		client.setScreen(new HudEditorScreen());
	}

	private void openWaypoints() {
		client.setScreen(new WaypointScreen());
	}

	// ------------------------------------------------------------ drawing

	// Keep the world sharp behind the menu, so the glass has something to bend.
	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		if (client.world == null && !Backdrop.draw(context, 0, 0, mouseX, mouseY)) renderPanoramaBackground(context, deltaTicks);
		// The HUD stays visible as a preview, but steps back.
		context.fillGradient(0, 0, width, height, 0x80080808, 0xA0080808);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		super.render(context, mouseX, mouseY, deltaTicks);

		long now = System.nanoTime();
		float seconds = Math.min(0.1F, (now - lastFrame) / 1.0e9F);
		lastFrame = now;
		float appear = Math.min(1.0F, (now - openedAt) / 2.0e8F);
		float eased = 1.0F - (1.0F - appear) * (1.0F - appear) * (1.0F - appear);

		if (shownTab != tab || shownPage != open) {
			layoutContent();
			boolean back = shownPage != null && open == null && shownTab == tab;
			slideFrom = shownTab < 0 ? 0 : shownTab != tab ? Integer.signum(tab - shownTab) : back ? -1 : 1;
			sinceChange = 0;
			shownTab = tab;
			shownPage = open;
			contentFade = 0.0F;
			listening = null;
			scroller.jump(Math.clamp(back ? gridScroll : startScroll, 0.0F, maxScroll()));
			startScroll = 0.0F;
		}
		contentFade = Math.min(1.0F, contentFade + seconds * 6.0F);
		sinceChange += seconds;
		scroller.update(seconds, maxScroll());

		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate(0.0F, (1.0F - eased) * 10.0F);
		Ui.setAlpha(eased);
		try {
			drawPanel(context, mouseX, mouseY, seconds, eased);
		} finally {
			Ui.setAlpha(1.0F);
			matrices.popMatrix();
		}
	}

	private void drawPanel(DrawContext context, int mouseX, int mouseY, float seconds, float eased) {
		int accent = Ui.accent();
		Ui.glow(context, panelX, panelY, panelWidth, panelHeight, 12, accent, 0.20F);
		int body = Ui.withAlpha(ZenConfig.MENU_COLORS[ZenConfig.menuColorIndex()], (float) ZenConfig.menuOpacity());
		if (Glass.ready()) {
			Ui.liquid(context, panelX, panelY, panelWidth, panelHeight, 11, body);
		} else {
			Ui.shadow(context, panelX, panelY, panelWidth, panelHeight, 11, 6, 0.45F);
			Ui.rrect(context, panelX, panelY, panelWidth, panelHeight, 11, body);
		}
		Ui.ring(context, panelX, panelY, panelWidth, panelHeight, 11, 1, 0x2BFFFFFF);
		Ui.rrect(context, panelX + 1, panelY + headerHeight, panelWidth - 2, 0.5, 0, 0x22FFFFFF);

		drawTabs(context, mouseX, mouseY, seconds);
		drawHeader(context, mouseX, mouseY, seconds);

		float fade = contentFade * contentFade * (3 - 2 * contentFade);
		Ui.setAlpha(eased * fade);
		if (wardrobe()) FittingRoom.drawHeader(context, contentX, baseTop, contentWidth, compact);
		context.enableScissor(contentX - 3, listTop, panelX + panelWidth - 4, listBottom);
		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate((1.0F - fade) * 14.0F * slideFrom, slideFrom == 0 ? (1.0F - fade) * 6.0F : 0.0F);
		drawCards(context, mouseX, mouseY, seconds, accent);
		if (wardrobe()) {
			FittingRoom.drawGrid(context, contentX, listTop - scroller.at(), contentWidth, compact, listTop, listBottom);
		}
		SettingsView.draw(context, rows(), contentX, listTop - scroller.at()er.at() + rowsTop(), contentWidth, listTop, listBottom,
				mouseX, mouseY, listening);
		matrices.popMatrix();
		context.disableScissor();
		Ui.setAlpha(eased);

		drawScrollBar(context);
		if (previewWidth > 0) drawPreview(context);
		drawFooter(context);
	}

	private void drawScrollBar(DrawContext context) {
		float most = maxScroll();
		if (most <= 0) return;
		double track = listBottom - listTop;
		double length = Math.max(12, track * track / (track + most));
		double x = contentX + contentWidth + 2;
		Ui.rrect(context, x, listTop + (track - length) * scroller.at() / most, 2, length, 1, Ui.withAlpha(0xFFFFFF, 0.28F));
	}

	private int previewX() {
		return panelX + panelWidth - 7 - previewWidth;
	}

	private void drawPreview(DrawContext context) {
		int x = previewX();
		int height = listBottom - baseTop;
		Ui.rrect(context, x, baseTop, previewWidth, height, 8, 0x901B1B1B, 0x900A0A0A);
		Ui.ring(context, x, baseTop, previewWidth, height, 8, 1, Ui.withAlpha(0xFFFFFF, 0.12F));
		SkinPreview.Mode mode = FittingRoom.mode();
		context.enableScissor(x + 1, baseTop + 1, x + previewWidth - 1, listBottom - 1);
		SkinPreview.draw(context, x + 1, baseTop + 1, previewWidth - 2, height - 11, mode);
		context.disableScissor();
		String hint = mode == SkinPreview.Mode.TRAIL ? "Trail preview" : mode == SkinPreview.Mode.HIT ? "Hit preview" : "Drag to turn";
		Ui.drawCentered(context, hint, x + previewWidth / 2.0, listBottom - 9, Ui.FAINT, false, 0.65F);
	}

	// ------------------------------------------------------------ tabs

	private double tabX(int index) {
		return panelX + 8 + index * tabWidth();
	}

	private double tabWidth() {
		return (panelWidth - 16) / (double) Menu.SECTIONS.size();
	}

	private int tabTop() {
		return panelY + headerHeight + 2;
	}

	private int tabAt(double mouseX, double mouseY) {
		for (int i = 0; i < Menu.SECTIONS.size(); i++) {
			if (Ui.inside(mouseX, mouseY, tabX(i), tabTop(), tabWidth(), tabHeight)) return i;
		}
		return -1;
	}

	private void drawTabs(DrawContext context, int mouseX, int mouseY, float seconds) {
		Ui.rrect(context, panelX + 7, tabTop(), panelWidth - 14, tabHeight, tabHeight / 2.0, 0x66000000);
		int under = tabAt(mouseX, mouseY);
		float shown = (float) tabX(tab);
		indicatorX = indicatorX < 0 ? shown : Ui.approach(indicatorX, shown, seconds, 18);
		Ui.rrect(context, indicatorX, tabTop() + 1, tabWidth(), tabHeight - 2, (tabHeight - 2) / 2.0, Ui.accent(), Ui.accentDeep());
		float scale = 0.74F;
		for (Menu.Section section : Menu.SECTIONS) {
			scale = Math.min(scale, (float) ((tabWidth() - 3) / Math.max(1.0F, Ui.width(section.label(), true, 1.0F))));
		}
		for (int i = 0; i < Menu.SECTIONS.size(); i++) {
			String label = Menu.SECTIONS.get(i).label();
			float h = hover("tab" + label, under == i, seconds);
			Ui.drawCentered(context, label, tabX(i) + tabWidth() / 2, tabTop() + (tabHeight - 9 * scale) / 2.0 + 0.4,
					i == tab ? 0xFF101010 : Ui.mix(0xFFA8A8A8, 0xFFFFFFFF, h), true, scale);
		}
	}

	private void icon(DrawContext context, Item item, double centerX, double centerY, float scale) {
		icon(context, new ItemStack(item), centerX, centerY, scale);
	}

	private void icon(DrawContext context, ItemStack stack, double centerX, double centerY, float scale) {
		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate((float) centerX, (float) centerY);
		matrices.scale(scale, scale);
		context.drawItem(stack, -8, -8);
		matrices.popMatrix();
	}

	// ------------------------------------------------------------ header and footer

	private int closeX() {
		return panelX + panelWidth - 23;
	}

	private int closeY() {
		return panelY + (headerHeight - 16) / 2;
	}

	private int backX() {
		return panelX + 12;
	}

	private int searchWidth() {
		return Math.min(110, panelWidth / 4 + 10);
	}

	private int searchX() {
		return closeX() - searchWidth() - 6;
	}

	private int switchX() {
		return closeX() - 28;
	}

	private int editWidth() {
		return client.world == null ? 0 : 50;
	}

	private int editX() {
		return searchX() - editWidth() - 5;
	}

	private void drawHeader(DrawContext context, int mouseX, int mouseY, float seconds) {
		float h = hover("close", Ui.inside(mouseX, mouseY, closeX(), closeY(), 16, 16), seconds);
		Ui.rrect(context, closeX(), closeY(), 16, 16, 5, Ui.mix(0x14FFFFFF, 0xB0FF5566, h));
		Ui.drawCentered(context, "\u00D7", closeX() + 8, closeY() + 3.5, Ui.mix(Ui.MUTED, Ui.TEXT, h), false, 1.15F);

		if (open != null) {
			float back = hover("back", Ui.inside(mouseX, mouseY, backX(), closeY(), 16, 16), seconds);
			Ui.rrect(context, backX(), closeY(), 16, 16, 5, Ui.withAlpha(0xFFFFFF, 0.08F + 0.14F * back));
			Ui.drawCentered(context, "\u2039", backX() + 8, closeY() + 3, Ui.TEXT, true, 1.2F);
			icon(context, Icons.of(open), backX() + 29, panelY + headerHeight / 2.0, 0.95F);
			double textX = backX() + 41;
			double titleY = panelY + (compact ? 4.5 : 6);
			Ui.draw(context, open.label, textX, titleY, Ui.TEXT, true, compact ? 0.95F : 1.05F);
			Ui.draw(context, Ui.fit(open.description, false, 0.68F, switchX() - textX - 6), textX, titleY + (compact ? 11 : 12.5),
					Ui.MUTED, false, 0.68F);
			float on = switches.getOrDefault(open, ZenConfig.isOn(open) ? 1.0F : 0.0F);
			on = Ui.approach(on, ZenConfig.isOn(open) ? 1.0F : 0.0F, seconds, 14);
			switches.put(open, on);
			Ui.toggle(context, switchX(), closeY() + 3, 20, 11, on, Ui.accent(), Ui.accentDeep());
			return;
		}

		int mark = compact ? 14 : 18;
		int markX = panelX + 11;
		int markY = panelY + (headerHeight - mark) / 2;
		MainMenu.logo(context, markX, markY, mark);
		double textY = panelY + headerHeight / 2.0 - 4.5;
		double x = markX + mark + 6;
		Ui.draw(context, "YINYANG", x, textY, Ui.TEXT, true, 1.05F);
		x += Ui.width("YINYANG", true, 1.05F) + 8;

		Menu.Section section = Menu.SECTIONS.get(tab);
		long running = section.groups().stream().flatMap(group -> group.features().stream()).filter(ZenConfig::isOn).count();
		String about = !search.isEmpty() ? "Searching every tab" : section.groups().isEmpty() ? section.about() : running + " on";
		double room = (client.world == null ? searchX() : editX()) - x - 6;
		if (room > 24) Ui.draw(context, Ui.fit(about, false, 0.7F, room), x, textY + 2, Ui.FAINT, false, 0.7F);

		if (client.world != null) {
			float over = hover("edit", Ui.inside(mouseX, mouseY, editX(), closeY(), editWidth(), 16), seconds);
			Ui.rrect(context, editX(), closeY(), editWidth(), 16, 6, Ui.mix(0x1AFFFFFF, 0x38FFFFFF, over));
			Ui.ring(context, editX(), closeY(), editWidth(), 16, 6, 1, Ui.withAlpha(Ui.accent(), 0.6F));
			Ui.drawCentered(context, "Edit HUD", editX() + editWidth() / 2.0, closeY() + 4.6, Ui.TEXT, true, 0.74F);
		}

		int sx = searchX();
		int sw = searchWidth();
		Ui.rrect(context, sx, closeY(), sw, 16, 6, searching ? 0x1FFFFFFF : 0x12FFFFFF);
		Ui.ring(context, sx, closeY(), sw, 16, 6, 1, searching ? Ui.accent() : 0x22FFFFFF);
		Glyphs.draw(context, "search", sx + 5, closeY() + 4, 8, Ui.MUTED);
		boolean blink = searching && System.currentTimeMillis() % 1000 < 500;
		String shown = search.isEmpty() && !searching ? "Search" : search + (blink ? "|" : "");
		Ui.draw(context, Ui.fit(shown, false, 0.76F, sw - 22), sx + 17, closeY() + 4.6, search.isEmpty() ? Ui.FAINT : Ui.TEXT, false, 0.76F);
	}

	private void drawFooter(DrawContext context) {
		double y = listBottom + (compact ? 3.5 : 5);
		String hint = listening != null ? "Press a key. Esc clears it."
				: open != null ? "Esc goes back"
				: wardrobe() || general() ? "Scroll for more"
				: "Click a card: on / off   \u2022   \u2022\u2022\u2022 or right click: settings";
		Ui.draw(context, Ui.fit(hint, false, 0.65F, panelX + panelWidth - 10 - contentX), contentX, y, Ui.FAINT, false, 0.65F);
	}

	// ------------------------------------------------------------ cards

	private void drawCards(DrawContext context, int mouseX, int mouseY, float seconds, int accent) {
		boolean listHover = mouseY >= listTop && mouseY < listBottom;
		int order = 0;
		for (Entry item : items()) {
			double x = contentX + item.x();
			double y = listTop + item.y() - scroller.at();
			if (item.feature() == null) {
				String title = item.title().toUpperCase(Locale.ROOT);
				Ui.draw(context, title, x + 1, y + 3, 0xFFAEAEAE, true, 0.64F);
				long count = groups().stream().filter(group -> group.title().equals(item.title()))
						.flatMap(group -> group.features().stream()).filter(feature -> !feature.replaced()).count();
				if (count > 0) Ui.draw(context, Long.toString(count), x + 8 + Ui.width(title, true, 0.64F), y + 3, 0xFF696969, true, 0.64F);
				continue;
			}
			if (y + cardHeight < listTop - 2 || y > listBottom + 2) continue;
			// Each card settles a moment after the one before it.
			float arrive = Math.clamp((sinceChange - Math.min(order++, 12) * 0.018F) / 0.16F, 0.0F, 1.0F);
			y += (1.0F - arrive) * (1.0F - arrive) * 9.0F;
			Feature feature = item.feature();
			double w = item.width();
			boolean over = listHover && Ui.inside(mouseX, mouseY, x, y, w, cardHeight);
			float h = hover("card" + feature.name(), over, seconds);
			float on = switches.getOrDefault(feature, ZenConfig.isOn(feature) ? 1.0F : 0.0F);
			on = Ui.approach(on, ZenConfig.isOn(feature) ? 1.0F : 0.0F, seconds, 14);
			switches.put(feature, on);

			y -= h;
			Ui.rrect(context, x, y, w, cardHeight, 6, Ui.mix(0x0DFFFFFF, 0x18FFFFFF, h));
			Ui.ring(context, x, y, w, cardHeight, 6, 1, Ui.mix(0x12FFFFFF, Ui.withAlpha(accent, 0.55F), h));

			double tile = compact ? 20 : 24;
			double tileY = y + (cardHeight - tile) / 2.0;
			Ui.rrect(context, x + 5, tileY, tile, tile, 5, Ui.mix(0x17FFFFFF, Ui.withAlpha(accent, 0.30F), on));
			icon(context, Icons.of(feature), x + 5 + tile / 2, tileY + tile / 2, compact ? 0.85F : 1.0F);

			double textX = x + tile + 10;
			double room = w - tile - 10 - 39;
			float scale = Math.clamp((float) (room / Math.max(1.0F, Ui.width(feature.label, true, 1.0F))), 0.64F, 0.8F);
			Ui.draw(context, Ui.fit(feature.label, true, scale, room), textX, y + cardHeight / 2.0 - (compact ? 8 : 9),
					Ui.mix(0xFFB6B6B6, 0xFFFFFFFF, on), true, scale);
			String key = Keys.label(feature);
			String below = key != null ? "Key " + key : feature.description;
			Ui.draw(context, Ui.fit(below, false, 0.56F, room), textX, y + cardHeight / 2.0 + (compact ? 2 : 2.5),
					Ui.mix(0xFF6C6C6C, 0xFF9A9A9A, on), false, 0.56F);

			// Three dots open the settings, and the switch says plainly whether it is on.
			boolean onDots = over && overDots(mouseX, mouseY, x, y, w);
			if (onDots) Ui.rrect(context, x + w - 37, y + cardHeight / 2.0 - 6, 12, 12, 4, 0x28FFFFFF);
			int dots = onDots ? Ui.TEXT : Ui.withAlpha(0xFFFFFF, 0.30F + 0.35F * h);
			for (int i = 0; i < 3; i++) Ui.rrect(context, x + w - 35 + i * 3.3, y + cardHeight / 2.0 - 1, 2, 2, 1, dots);
			Ui.toggle(context, x + w - 22, y + cardHeight / 2.0 - 5, 17, 10, on, accent, Ui.accentDeep());
		}
	}

	private static boolean overDots(double mouseX, double mouseY, double x, double y, double width) {
		return Ui.inside(mouseX, mouseY, x + width - 39, y, 16, 34);
	}

	private Entry cardAt(double mouseX, double mouseY) {
		if (mouseY < listTop || mouseY >= listBottom) return null;
		for (Entry item : items()) {
			if (item.feature() != null && Ui.inside(mouseX, mouseY, contentX + item.x(), listTop + item.y() - scroller.at(),
					item.width(), cardHeight)) return item;
		}
		return null;
	}

	private void openPage(Feature feature) {
		gridScroll = scroller.at();
		UiSounds.expand();
		open = feature;
		searching = false;
	}

	// ------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		double mouseX = client.mouse.getScaledX(client.getWindow());
		double mouseY = client.mouse.getScaledY(client.getWindow());
		if (listening != null) {
			listening = null;
			return true;
		}
		if (click.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			Entry card = cardAt(mouseX, mouseY);
			if (card != null) openPage(card.feature());
			return true;
		}
		if (click.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseClicked(click, doubled);

		if (Ui.inside(mouseX, mouseY, closeX(), closeY(), 16, 16)) {
			UiSounds.back();
			close();
			return true;
		}
		if (open == null && client.world != null && Ui.inside(mouseX, mouseY, editX(), closeY(), editWidth(), 16)) {
			UiSounds.click();
			editHud();
			return true;
		}
		int picked = tabAt(mouseX, mouseY);
		if (picked >= 0) {
			if (tab != picked || open != null) UiSounds.tab();
			tab = picked;
			open = null;
			search = "";
			searching = false;
			scroller.jump(0);
			layoutContent();
			return true;
		}
		searching = open == null && Ui.inside(mouseX, mouseY, searchX(), closeY(), searchWidth(), 16);
		if (searching) return true;
		if (open != null) {
			if (Ui.inside(mouseX, mouseY, backX(), closeY(), 16, 16)) {
				open = null;
				UiSounds.back();
				return true;
			}
			if (Ui.inside(mouseX, mouseY, switchX() - 2, closeY(), 32, 16)) {
				ZenConfig.toggle(open);
				UiSounds.toggle(ZenConfig.isOn(open));
				return true;
			}
		}
		if (previewWidth > 0 && Ui.inside(mouseX, mouseY, previewX(), baseTop, previewWidth, listBottom - baseTop)) {
			turning = true;
			turnX = mouseX;
			return true;
		}
		if (wardrobe() && FittingRoom.tapHeader(mouseX, mouseY, contentX, baseTop, contentWidth, compact)) {
			UiSounds.tab();
			scroller.jump(0);
			return true;
		}
		if (mouseY < listTop || mouseY >= listBottom || mouseX < contentX - 3) return super.mouseClicked(click, doubled);

		// A press on a slider's track drags it; anywhere else may scroll.
		double y = listTop - scroller.at()er.at() + rowsTop();
		for (Settings.Setting row : rows()) {
			if (row instanceof Settings.Slider && Ui.inside(mouseX, mouseY, contentX, y, contentWidth, row.height())) {
				dragging = SettingsView.click(rows(), contentX, listTop - scroller.at()er.at() + rowsTop(), contentWidth, mouseX, mouseY).drag();
				if (dragging != null) return true;
			}
			y += row.height() + SettingsView.GAP;
		}
		pressed = true;
		swiped = false;
		pressX = mouseX;
		pressY = mouseY;
		scroller.grab();
		pressScroll = scroller.at();
		return true;
	}

	/** The button went down and came up again without scrolling. */
	private void tap(double mouseX, double mouseY) {
		Entry card = cardAt(mouseX, mouseY);
		if (card != null) {
			double x = contentX + card.x();
			double y = listTop + card.y() - scroller.at();
			if (overDots(mouseX, mouseY, x, y, card.width())) {
				openPage(card.feature());
			} else {
				ZenConfig.toggle(card.feature());
				UiSounds.toggle(ZenConfig.isOn(card.feature()));
			}
			return;
		}
		if (wardrobe() && mouseY < listTop - scroller.at()er.at() + rowsTop()) {
			if (mouseX < contentX + contentWidth) {
				UiSounds.click();
				FittingRoom.tapGrid(mouseX, mouseY, contentX, listTop - scroller.at()er.at(), contentWidth, compact);
			}
			return;
		}
		List<Settings.Setting> rows = rows();
		SettingsView.Hit hit = SettingsView.click(rows, contentX, listTop - scroller.at()er.at() + rowsTop(), contentWidth, mouseX, mouseY);
		listening = hit.listen();
	}

	@Override
	public boolean mouseDragged(Click click, double offsetX, double offsetY) {
		if (turning) {
			double x = client.mouse.getScaledX(client.getWindow());
			SkinPreview.turn((x - turnX) * 3);
			turnX = x;
			return true;
		}
		if (dragging != null) {
			SettingsView.slide(dragging, contentX, contentWidth, client.mouse.getScaledX(client.getWindow()));
			return true;
		}
		if (!pressed) return super.mouseDragged(click, offsetX, offsetY);
		double mouseY = client.mouse.getScaledY(client.getWindow());
		if (Math.abs(mouseY - pressY) > 4) swiped = true;
		if (swiped) {
			scroller.drag(pressScroll - (float) (mouseY - pressY), maxScroll());
		}
		return true;
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (turning) {
			turning = false;
			return true;
		}
		if (dragging != null) {
			dragging = null;
			ZenConfig.save();
			return true;
		}
		if (!pressed) return super.mouseReleased(click);
		pressed = false;
		scroller.release();
		if (!swiped) tap(pressX, pressY);
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (maxScroll() > 0) {
			scroller.wheel(verticalAmount, maxScroll());
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (listening != null) {
			boolean clear = input.isEscape() || input.getKeycode() == GLFW.GLFW_KEY_BACKSPACE
					|| input.getKeycode() == GLFW.GLFW_KEY_DELETE;
			listening.bind().accept(clear ? -1 : input.getKeycode());
			listening = null;
			return true;
		}
		if (searching || !search.isEmpty()) {
			if (input.getKeycode() == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
				search = search.substring(0, search.length() - 1);
				searched();
				return true;
			}
			if (input.isEscape()) {
				search = "";
				searching = false;
				searched();
				return true;
			}
		}
		if (input.isEscape() && open != null) {
			open = null;
			return true;
		}
		return super.keyPressed(input);
	}

	@Override
	public boolean charTyped(CharInput input) {
		if (!searching || listening != null || !input.isValidChar()) return super.charTyped(input);
		if (search.length() < 24) search += input.asString();
		searched();
		return true;
	}

	private void searched() {
		layoutContent();
		scroller.jump(0);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
