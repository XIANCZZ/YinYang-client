package zen.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.Vec3d;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** The Wear tab: pick a kind of cosmetic along the top, then tap a picture to put it on. */
public final class FittingRoom {
	private record Slot(String label, Feature feature, String[] names, IntSupplier get, IntConsumer set) {
	}

	private static final Slot[] SLOTS = {
			new Slot("Cape", Feature.CAPE, Cosmetics.CAPES, ZenConfig::capeStyle, ZenConfig::setCapeStyle),
			new Slot("Wings", Feature.WINGS, Cosmetics.WINGS, ZenConfig::wingStyle, ZenConfig::setWingStyle),
			new Slot("Hat", Feature.HAT, Cosmetics.HATS, ZenConfig::hatStyle, ZenConfig::setHatStyle),
			new Slot("Face", Feature.FACE, Cosmetics.FACES, ZenConfig::faceStyle, ZenConfig::setFaceStyle),
			new Slot("Pet", Feature.PET, Cosmetics.PETS, ZenConfig::petStyle, ZenConfig::setPetStyle),
			new Slot("Halo", Feature.HALO, Cosmetics.HALOS, ZenConfig::haloStyle, ZenConfig::setHaloStyle),
			new Slot("Trail", Feature.TRAIL, Cosmetics.TRAILS, ZenConfig::trailStyle, ZenConfig::setTrailStyle),
			new Slot("On hit", Feature.HIT_EFFECT, Cosmetics.HITS, ZenConfig::hitStyle, ZenConfig::setHitStyle),
			new Slot("Aura", Feature.AURA, Cosmetics.AURAS, ZenConfig::auraStyle, ZenConfig::setAuraStyle),
	};
	private static int across(double width) {
		return width >= 220 ? 4 : 3;
	}
	private static final int GAP = 4;

	private static int slot;

	private FittingRoom() {
	}

	/** Whether the preview should walk, strike or just stand. */
	static SkinPreview.Mode mode() {
		Feature feature = SLOTS[slot].feature();
		return feature == Feature.TRAIL ? SkinPreview.Mode.TRAIL
				: feature == Feature.HIT_EFFECT ? SkinPreview.Mode.HIT : SkinPreview.Mode.WEAR;
	}

	/** The cosmetic whose pictures are showing. */
	static Feature shown() {
		return SLOTS[slot].feature();
	}

	/** Used by the automatic tests to look at each kind. */
	public static void show(int index) {
		slot = Math.floorMod(index, SLOTS.length);
	}

	private static int chipHeight(boolean compact) {
		return compact ? 11 : 13;
	}

	/** The room the buttons above the pictures take. */
	static int headerHeight(boolean compact) {
		int rows = kindRows() + (CosmeticaBridge.installed() ? 1 : 0);
		return rows * (chipHeight(compact) + 2) + 3;
	}

	/** Rows of kind buttons, four across. */
	private static int kindRows() {
		return (SLOTS.length + 3) / 4;
	}

	private static int tileHeight(boolean compact) {
		return compact ? 38 : 48;
	}

	static int gridHeight(boolean compact, double width) {
		int across = across(width);
		int rows = (SLOTS[slot].names().length + 1 + across - 1) / across;
		return rows * (tileHeight(compact) + GAP) - GAP;
	}

	static void drawHeader(DrawContext context, double x, double y, double width, boolean compact) {
		int height = chipHeight(compact);
		double chip = (width - 3 * 2) / 4.0;
		for (int i = 0; i < SLOTS.length; i++) {
			double cx = x + (i % 4) * (chip + 2);
			double cy = y + (i / 4) * (height + 2);
			boolean chosen = i == slot;
			if (chosen) Ui.rrect(context, cx, cy, chip, height, 4, Ui.accent(), Ui.accentDeep());
			else Ui.rrect(context, cx, cy, chip, height, 4, Ui.withAlpha(0xFFFFFF, 0.07F));
			Ui.drawCentered(context, SLOTS[i].label(), cx + chip / 2, cy + (height - 6) / 2.0 - 0.2,
					chosen ? 0xFF101010 : Ui.MUTED, true, 0.7F);
		}
		if (CosmeticaBridge.installed()) {
			double cy = y + kindRows() * (height + 2);
			Ui.rrect(context, x, cy, width, height, 4, Ui.withAlpha(0xFFFFFF, 0.05F));
			Ui.ring(context, x, cy, width, height, 4, 1, Ui.withAlpha(Ui.accent(), 0.6F));
			Ui.drawCentered(context, "Open Cosmetica wardrobe", x + width / 2, cy + (height - 6) / 2.0 - 0.2, Ui.TEXT, true, 0.68F);
		}
	}

	/** Returns true when the press was on one of the buttons above the pictures. */
	static boolean tapHeader(double mouseX, double mouseY, double x, double y, double width, boolean compact) {
		int height = chipHeight(compact);
		double chip = (width - 3 * 2) / 4.0;
		for (int i = 0; i < SLOTS.length; i++) {
			if (Ui.inside(mouseX, mouseY, x + (i % 4) * (chip + 2), y + (i / 4) * (height + 2), chip, height)) {
				slot = i;
				return true;
			}
		}
		if (CosmeticaBridge.installed() && Ui.inside(mouseX, mouseY, x, y + kindRows() * (height + 2), width, height)) {
			CosmeticaBridge.open();
			return true;
		}
		return false;
	}

	/** Picture 0 takes the cosmetic off; the rest are its designs. */
	static void drawGrid(DrawContext context, double x, double top, double width, boolean compact,
						 double visibleTop, double visibleBottom) {
		Slot current = SLOTS[slot];
		int worn = ZenConfig.isOn(current.feature()) ? current.get().getAsInt() + 1 : 0;
		int across = across(width);
		double tile = (width - (across - 1) * GAP) / across;
		int height = tileHeight(compact);

		for (int i = 0; i <= current.names().length; i++) {
			double tx = x + (i % across) * (tile + GAP);
			double ty = top + (i / across) * (height + GAP);
			if (ty + height < visibleTop || ty > visibleBottom) continue;

			boolean chosen = i == worn;
			Ui.rrect(context, tx, ty, tile, height, 6, Ui.withAlpha(0xFFFFFF, 0.08F), Ui.withAlpha(0xFFFFFF, 0.04F));
			if (chosen) Ui.rrect(context, tx, ty, tile, height, 6, Ui.withAlpha(Ui.accent(), 0.10F), Ui.withAlpha(Ui.accentDeep(), 0.28F));
			Ui.ring(context, tx, ty, tile, height, 6, 1, chosen ? Ui.accent() : Ui.withAlpha(0xFFFFFF, 0.10F));

			double artHeight = height - 14;
			if (i == 0) {
				Ui.drawCentered(context, "\u00D7", tx + tile / 2, ty + 3 + artHeight / 2 - 5, Ui.FAINT, false, 1.4F);
			} else {
				picture(context, slot, i - 1, tx + 3, ty + 3, tile - 6, artHeight);
			}
			String name = i == 0 ? "None" : current.names()[i - 1];
			float scale = Math.max(0.55F, Math.min(0.68F, (float) ((tile - 4) / Math.max(1.0F, Ui.width(name, true, 1.0F)))));
			Ui.drawCentered(context, Ui.fit(name, true, scale, tile - 3), tx + tile / 2, ty + height - 9,
					chosen ? Ui.TEXT : Ui.MUTED, true, scale);
		}
	}

	static void tapGrid(double mouseX, double mouseY, double x, double top, double width, boolean compact) {
		Slot current = SLOTS[slot];
		int across = across(width);
		double tile = (width - (across - 1) * GAP) / across;
		int height = tileHeight(compact);
		for (int i = 0; i <= current.names().length; i++) {
			if (!Ui.inside(mouseX, mouseY, x + (i % across) * (tile + GAP), top + (i / across) * (height + GAP), tile, height)) continue;
			if (i > 0) current.set().accept(i - 1);
			ZenConfig.set(current.feature(), i > 0);
			ZenConfig.save();
			return;
		}
	}

	private static void picture(DrawContext context, int kind, int style, double x, double y, double width, double height) {
		Cosmetics.Frame body = new Cosmetics.Frame(Vec3d.ZERO, 0, 0, 0);
		double time = Cosmetics.now();
		switch (kind) {
			case 0 -> {
				// A cape hangs flat here, with its pattern moving: one small block per square.
				double cell = Math.min(width / Cosmetics.CAPE_COLS, height / Cosmetics.CAPE_ROWS);
				double left = x + (width - cell * Cosmetics.CAPE_COLS) / 2;
				double top = y + (height - cell * Cosmetics.CAPE_ROWS) / 2;
				for (int row = 0; row < Cosmetics.CAPE_ROWS; row++) {
					int from = 0;
					int color = Cosmetics.capeColor(style, 0, row, time);
					for (int col = 1; col <= Cosmetics.CAPE_COLS; col++) {
						int next = col < Cosmetics.CAPE_COLS ? Cosmetics.capeColor(style, col, row, time) : 0;
						if (col < Cosmetics.CAPE_COLS && next == color) continue;
						Ui.rrect(context, left + from * cell, top + row * cell, (col - from) * cell, row < Cosmetics.CAPE_ROWS - 1 ? cell + 0.6 : cell, 0, color);
						from = col;
						color = next;
					}
				}
			}
			case 1 -> SkinPreview.picture(context, x, y, width, height, 180, 0, surface -> Cosmetics.wings(surface, body, style, 0, 0.3));
			case 2 -> SkinPreview.picture(context, x, y, width, height, 28, 20, surface -> Cosmetics.hat(surface, body, style));
			case 3 -> SkinPreview.picture(context, x, y, width, height, 15, 6, surface -> Cosmetics.face(surface, body, style));
			case 4 -> SkinPreview.picture(context, x, y, width, height, 20, 14, surface -> Cosmetics.pet(surface, body, style));
			case 5 -> SkinPreview.picture(context, x, y, width, height, 0, 32, surface -> Cosmetics.halo(surface, body, style, 2.0));
			// The same shapes you get in the world, moving.
			case 6 -> SkinPreview.stage(context, x, y, width, height, 1.3, surface -> Effects.previewTrail(surface,
					new Vec3d(0.55, -0.35, 0), new Vec3d(-0.8, 0, 0), new Vec3d(1, 0, 0), time, style, 1.6));
			case 8 -> SkinPreview.stage(context, x, y, width, height, 1.6, surface -> Effects.aura(surface,
					new Vec3d(0, -1.0, 0), new Vec3d(1, 0, 0), time, style, 1.4));
			default -> SkinPreview.stage(context, x, y, width, height, 1.5, surface -> Effects.previewHit(surface,
					Vec3d.ZERO, new Vec3d(1, 0, 0), 0.14 + 0.08 * Math.sin(time * 4), style, 1.7));
		}
	}
}
