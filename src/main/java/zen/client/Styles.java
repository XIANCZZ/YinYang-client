package zen.client;

import net.minecraft.client.gui.DrawContext;

/** The menu backgrounds you can pick from, each with a small picture of itself. */
final class Styles {
	static final String[] BACKGROUNDS = {"Yin Yang", "Aurora", "Sunset", "Nebula", "Waves", "Synthwave", "Sakura", "Scenery",
			"My picture", "Vanilla", "Colour", "None"};
	/** What each one is saved as; see {@link ZenConfig#background()}. */
	private static final int[] CODES = {10, 0, 1, 5, 6, 7, 8, Backdrop.SCENERY, Backdrop.SCENERY, 2, 3, 4};
	private static final int SCENERY_TILE = 7;
	private static final int OWN_TILE = 8;

	/** Top and bottom colour of each picture. */
	private static final int[][] SHADES = {
			{0xFF1A1A1A, 0xFF050505},
			{0xFF123A4A, 0xFF2A1650},
			{0xFFFF9E5E, 0xFF5B2352},
			{0xFF3B1D6E, 0xFF0A0620},
			{0xFF1F6FA8, 0xFF08223F},
			{0xFF3A0F5C, 0xFFE0449C},
			{0xFFFFC3DA, 0xFF9C4C78},
			{0xFF9BC8F0, 0xFF3E6B3A},
			{0xFF5A6070, 0xFF30343F},
			{0xFF7FB0FF, 0xFF4E7A3A},
			{0xFF000000, 0xFF000000},
			{0xFF22242A, 0xFF22242A},
	};

	private Styles() {
	}

	static int chosenBackground() {
		int code = ZenConfig.background();
		if (code == Backdrop.SCENERY) return ZenConfig.ownPictures() ? OWN_TILE : SCENERY_TILE;
		for (int i = 0; i < CODES.length; i++) {
			if (CODES[i] == code) return i;
		}
		return 0;
	}

	static void chooseBackground(int index) {
		if (index == SCENERY_TILE || index == OWN_TILE) ZenConfig.setOwnPictures(index == OWN_TILE);
		ZenConfig.setBackground(CODES[index]);
		if (index == OWN_TILE) ZenHud.notice("Put a picture in the folder below");
	}

	static void swatch(DrawContext context, int index, double x, double y, double width, double height) {
		int top = SHADES[index][0];
		int bottom = SHADES[index][1];
		if (CODES[index] == 3) {
			top = ZenConfig.BACKGROUND_COLORS[ZenConfig.backgroundColorIndex()];
			bottom = top;
		}
		Ui.rrect(context, x, y, width, height, 3, top, bottom);
		double cx = x + width / 2;
		double cy = y + height / 2;
		double r = Math.min(width, height) * 0.36;
		if (index == 0) {
			MainMenu.logo(context, (int) Math.round(cx - r * 1.3), (int) Math.round(cy - r * 1.3), (int) Math.round(r * 2.6));
		} else if (index == OWN_TILE) {
			Ui.drawCentered(context, "+", cx, cy - 6, Ui.TEXT, true, 1.4F);
		} else if (index == BACKGROUNDS.length - 1) {
			Ui.drawCentered(context, "\u00D7", cx, cy - 6, Ui.FAINT, false, 1.4F);
		}
	}
}
