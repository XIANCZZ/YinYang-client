package zen.client;

import net.minecraft.client.gui.DrawContext;

import java.util.List;

/** Draws setting rows one under another and turns clicks on them into changes. */
final class SettingsView {
	static final int GAP = 2;
	private static final double DOT = 11;

	/** What a click did. */
	record Hit(Settings.Slider drag, Settings.Key listen) {
		static final Hit NOTHING = new Hit(null, null);
	}

	private SettingsView() {
	}

	static int height(List<Settings.Setting> rows) {
		int total = 0;
		for (Settings.Setting row : rows) total += row.height() + GAP;
		return Math.max(0, total - GAP);
	}

	private static double controlWidth(double width) {
		return Math.min(150, width * 0.56);
	}

	private static double controlX(double x, double width) {
		return x + width - controlWidth(width) - 5;
	}

	private static boolean stepped(Settings.Choice choice) {
		return choice.options().length > 3 && choice.selected().getAsInt() >= 0;
	}

	static void draw(DrawContext context, List<Settings.Setting> rows, double x, double top, double width,
					 double visibleTop, double visibleBottom, double mouseX, double mouseY, Settings.Key listening) {
		double y = top;
		for (Settings.Setting row : rows) {
			int height = row.height();
			if (y + height >= visibleTop && y <= visibleBottom) {
				boolean over = mouseY >= visibleTop && mouseY < visibleBottom && Ui.inside(mouseX, mouseY, x, y, width, height);
				draw(context, row, x, y, width, over, listening != null && row instanceof Settings.Key key
						&& key.label().equals(listening.label()));
			}
			y += height + GAP;
		}
	}

	private static void draw(DrawContext context, Settings.Setting row, double x, double y, double width, boolean over,
							 boolean listening) {
		if (row instanceof Settings.Tiles tiles) {
			double wide = (width - (tiles.across() - 1) * 3) / tiles.across();
			int chosen = tiles.selected().getAsInt();
			for (int i = 0; i < tiles.count(); i++) {
				double tx = x + (i % tiles.across()) * (wide + 3);
				double ty = y + (i / tiles.across()) * (tiles.tile() + 3);
				Ui.rrect(context, tx, ty, wide, tiles.tile(), 5, Ui.withAlpha(0xFFFFFF, i == chosen ? 0.14F : 0.055F));
				tiles.drawer().draw(context, i, tx, ty, wide, tiles.tile());
				Ui.ring(context, tx, ty, wide, tiles.tile(), 5, i == chosen ? 2 : 1,
						i == chosen ? Ui.accent() : Ui.withAlpha(0xFFFFFF, 0.12F));
			}
			return;
		}
		if (row instanceof Settings.Header header) {
			String text = header.label().toUpperCase();
			Ui.draw(context, text, x + 2, y + 5, Ui.accent(), true, 0.66F);
			double after = x + 8 + Ui.width(text, true, 0.66F);
			Ui.rrect(context, after, y + 8, x + width - after, 0.6, 0.3, Ui.withAlpha(0xFFFFFF, 0.12F));
			return;
		}
		int height = row.height();
		Ui.rrect(context, x, y, width, height, 5, Ui.withAlpha(0xFFFFFF, over ? 0.09F : 0.055F));
		if (row instanceof Settings.Sample sample) {
			sample.drawer().draw(context, x, y, width, height);
			return;
		}
		double cx = controlX(x, width);
		double cw = controlWidth(width);
		// Long names shrink a little before they are cut, for narrow panels.
		float scale = Math.clamp((float) ((cx - x - 10) / Math.max(1.0F, Ui.width(row.label(), false, 1.0F))), 0.62F, 0.8F);
		Ui.draw(context, Ui.fit(row.label(), false, scale, cx - x - 10), x + 7, y + 5, Ui.TEXT, false, scale);

		switch (row) {
			case Settings.Toggle toggle -> Ui.toggle(context, x + width - 27, y + 3, 22, 11,
					toggle.get().getAsBoolean() ? 1.0F : 0.0F, Ui.accent(), Ui.accentDeep());
			case Settings.Slider slider -> {
				double track = cw - 32;
				double fraction = Math.clamp(slider.fraction().getAsDouble(), 0.0, 1.0);
				Ui.rrect(context, cx, y + 7, track, 3, 1.5, 0x66000000);
				Ui.rrect(context, cx, y + 7, Math.max(3, track * fraction), 3, 1.5, Ui.accent(), Ui.accentDeep());
				Ui.rrect(context, cx + (track - 8) * fraction, y + 4.5, 8, 8, 4, 0xFFFFFFFF, 0xFFDEDEDE);
				Ui.drawRight(context, slider.value().get(), x + width - 6, y + 5, Ui.MUTED, true, 0.72F);
			}
			case Settings.Choice choice -> {
				int selected = choice.selected().getAsInt();
				if (stepped(choice)) {
					Ui.rrect(context, cx, y + 2, cw, height - 4, (height - 4) / 2.0, Ui.withAlpha(0xFFFFFF, 0.07F));
					Ui.drawCentered(context, "\u2039", cx + 8, y + 3.6, Ui.accent(), true, 1.0F);
					Ui.drawCentered(context, "\u203A", cx + cw - 8, y + 3.6, Ui.accent(), true, 1.0F);
					Ui.drawCentered(context, Ui.fit(choice.options()[selected], true, 0.76F, cw - 28), cx + cw / 2, y + 5, Ui.TEXT, true, 0.76F);
				} else {
					Ui.segmented(context, cx, y + 2, cw, height - 4, choice.options(), selected, Ui.accent(), Ui.accentDeep());
				}
			}
			case Settings.Colors colors -> {
				int[] values = colors.colors().get();
				int selected = colors.selected().getAsInt();
				double size = dotSize(values.length, cw);
				double pitch = dotPitch(values.length, cw, size);
				double left = x + width - 6 - (pitch * (values.length - 1) + size);
				for (int i = 0; i < values.length; i++) {
					double dot = left + i * pitch;
					double dy = y + (height - size) / 2;
					if (i == selected) Ui.ring(context, dot - 2, dy - 2, size + 4, size + 4, (size + 4) / 2, 2, 0xFFFFFFFF);
					Ui.rrect(context, dot, dy, size, size, size / 2, values[i]);
					Ui.ring(context, dot, dy, size, size, size / 2, 1, Ui.withAlpha(0xFFFFFF, 0.35F));
				}
			}
			case Settings.Key key -> {
				String text = listening ? "Press a key\u2026" : key.value().get();
				double wide = Math.min(cw, Math.max(40, Ui.width(text, true, 0.76F) + 16));
				double left = x + width - 5 - wide;
				Ui.rrect(context, left, y + 2, wide, height - 4, 4,
						listening ? Ui.withAlpha(Ui.accent(), 0.35F) : Ui.withAlpha(0xFFFFFF, 0.09F));
				Ui.ring(context, left, y + 2, wide, height - 4, 4, 1,
						listening ? Ui.accent() : Ui.withAlpha(0xFFFFFF, 0.20F));
				Ui.drawCentered(context, Ui.fit(text, true, 0.76F, wide - 4), left + wide / 2, y + 5, Ui.TEXT, true, 0.76F);
			}
			case Settings.Action action -> {
				double left = x + width - 49;
				Ui.rrect(context, left, y + 2, 44, height - 4, (height - 4) / 2.0,
						over ? Ui.accent() : Ui.withAlpha(Ui.accent(), 0.22F), over ? Ui.accentDeep() : Ui.withAlpha(Ui.accentDeep(), 0.22F));
				Ui.drawCentered(context, action.button(), left + 22, y + 5, over ? 0xFF101010 : Ui.TEXT, true, 0.74F);
			}
			default -> {
			}
		}
	}

	private static double dotSize(int count, double width) {
		return Math.min(DOT, (width - (count - 1) * 2.0) / count);
	}

	private static double dotPitch(int count, double width, double size) {
		return count < 2 ? 0 : Math.min(size + 5, (width - size) / (count - 1));
	}

	/** A click at this point of the list; rows run from {@code top}. */
	static Hit click(List<Settings.Setting> rows, double x, double top, double width, double mouseX, double mouseY) {
		double y = top;
		for (Settings.Setting row : rows) {
			if (Ui.inside(mouseX, mouseY, x, y, width, row.height())) {
				if (row instanceof Settings.Tiles tiles) {
					clickTile(tiles, x, y, width, mouseX, mouseY);
					return Hit.NOTHING;
				}
				return click(row, x, width, mouseX);
			}
			y += row.height() + GAP;
		}
		return Hit.NOTHING;
	}

	private static void clickTile(Settings.Tiles tiles, double x, double y, double width, double mouseX, double mouseY) {
		double wide = (width - (tiles.across() - 1) * 3) / tiles.across();
		for (int i = 0; i < tiles.count(); i++) {
			if (Ui.inside(mouseX, mouseY, x + (i % tiles.across()) * (wide + 3), y + (i / tiles.across()) * (tiles.tile() + 3),
					wide, tiles.tile())) {
				tiles.choose().accept(i);
				UiSounds.click();
				return;
			}
		}
	}

	private static Hit click(Settings.Setting row, double x, double width, double mouseX) {
		double cx = controlX(x, width);
		double cw = controlWidth(width);
		switch (row) {
			case Settings.Toggle toggle -> {
				boolean on = !toggle.get().getAsBoolean();
				toggle.set().accept(on);
				UiSounds.toggle(on);
			}
			case Settings.Slider slider -> {
				if (mouseX >= cx - 6 && mouseX <= cx + cw - 24) {
					slide(slider, x, width, mouseX);
					return new Hit(slider, null);
				}
			}
			case Settings.Choice choice -> {
				int count = choice.options().length;
				if (stepped(choice)) {
					// The left arrow goes back; anywhere else goes on.
					int step = mouseX >= cx && mouseX < cx + cw / 3 ? -1 : 1;
					choice.choose().accept(Math.floorMod(choice.selected().getAsInt() + step, count));
					UiSounds.click();
				} else if (mouseX >= cx && mouseX < cx + cw) {
					UiSounds.click();
					choice.choose().accept((int) Math.clamp((mouseX - cx) / (cw / count), 0, count - 1));
				}
			}
			case Settings.Colors colors -> {
				int count = colors.colors().get().length;
				double size = dotSize(count, cw);
				double pitch = dotPitch(count, cw, size);
				double left = x + width - 6 - (pitch * (count - 1) + size);
				int index = (int) Math.floor((mouseX - left + (pitch - size) / 2) / pitch);
				if (index >= 0 && index < count) {
					colors.choose().accept(index);
					UiSounds.click();
				}
			}
			case Settings.Key key -> {
				UiSounds.click();
				return new Hit(null, key);
			}
			case Settings.Action action -> {
				UiSounds.click();
				action.run().run();
			}
			default -> {
			}
		}
		return Hit.NOTHING;
	}

	static void slide(Settings.Slider slider, double x, double width, double mouseX) {
		double track = controlWidth(width) - 32;
		double before = slider.fraction().getAsDouble();
		slider.set().accept(Math.clamp((mouseX - controlX(x, width) - 4) / (track - 8), 0.0, 1.0));
		if (Math.abs(slider.fraction().getAsDouble() - before) > 0.005) UiSounds.slider();
	}
}
