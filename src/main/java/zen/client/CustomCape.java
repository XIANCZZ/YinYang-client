package zen.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Your own cape, read from config/zen/cape.png and shrunk to the size of a cape. */
final class CustomCape {
	private static final Path FOLDER = FabricLoader.getInstance().getConfigDir().resolve("zen");
	private static final Path FILE = FOLDER.resolve("cape.png");

	private static int[] pixels;
	private static long loadedStamp = -1;
	private static long checkedAt;

	private CustomCape() {
	}

	static void openFolder() {
		try {
			Files.createDirectories(FOLDER);
			Util.getOperatingSystem().open(FOLDER);
			ZenHud.notice("Put cape.png in this folder");
		} catch (IOException e) {
			System.out.println("[Zen] Could not open the cape folder: " + e);
		}
	}

	/** One square of the cape; a plain checker until there is a picture. */
	static int color(int col, int row) {
		refresh();
		if (pixels == null) return (col / 2 + row / 2) % 2 == 0 ? 0xFF4A5064 : 0xFF2A2F3F;
		return pixels[row * Cosmetics.CAPE_COLS + col];
	}

	/** Looks every two seconds for a new or changed picture. */
	private static void refresh() {
		long now = System.currentTimeMillis();
		if (now - checkedAt < 2000) return;
		checkedAt = now;
		try {
			if (!Files.exists(FILE)) {
				pixels = null;
				loadedStamp = -1;
				return;
			}
			long stamp = Files.getLastModifiedTime(FILE).toMillis();
			if (stamp == loadedStamp) return;
			loadedStamp = stamp;
			try (InputStream in = Files.newInputStream(FILE); NativeImage image = NativeImage.read(in)) {
				pixels = shrink(image);
			}
		} catch (IOException | RuntimeException e) {
			pixels = null;
			System.out.println("[Zen] Could not read cape.png: " + e);
		}
	}

	private static int[] shrink(NativeImage image) {
		int width = image.getWidth();
		int height = image.getHeight();
		double left = 0;
		double top = 0;
		double w = width;
		double h = height;
		// A picture laid out like a real cape (twice as wide as tall) has its outside face near the corner.
		if (width == height * 2 && width >= 64) {
			double unit = width / 64.0;
			left = unit;
			top = unit;
			w = 10 * unit;
			h = 16 * unit;
		}
		int[] result = new int[Cosmetics.CAPE_COLS * Cosmetics.CAPE_ROWS];
		for (int row = 0; row < Cosmetics.CAPE_ROWS; row++) {
			for (int col = 0; col < Cosmetics.CAPE_COLS; col++) {
				long red = 0;
				long green = 0;
				long blue = 0;
				// Sixteen samples a square, so big pictures shrink smoothly.
				for (int sample = 0; sample < 16; sample++) {
					int x = (int) Math.min(width - 1, left + (col + (sample % 4 + 0.5) / 4) * w / Cosmetics.CAPE_COLS);
					int y = (int) Math.min(height - 1, top + (row + (sample / 4 + 0.5) / 4) * h / Cosmetics.CAPE_ROWS);
					int color = image.getColorArgb(x, y);
					red += color >> 16 & 255;
					green += color >> 8 & 255;
					blue += color & 255;
				}
				result[row * Cosmetics.CAPE_COLS + col] = (int) (0xFF000000L | red / 16 << 16 | green / 16 << 8 | blue / 16);
			}
		}
		return result;
	}
}
