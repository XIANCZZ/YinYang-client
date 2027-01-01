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

	/** The biggest your picture is kept at. */
	private static final int MOST_WIDE = 160;
	private static final int MOST_TALL = 256;

	private static int[] pixels;
	private static int wide;
	private static int tall;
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

	/** The colour at a place across (0 to 1) and down; a plain checker until there is a picture. */
	static int color(double u, double v) {
		refresh();
		if (pixels == null) return ((int) (u * 8) + (int) (v * 12)) % 2 == 0 ? 0xFF4A5064 : 0xFF2A2F3F;
		int x = Math.min(wide - 1, (int) (u * wide));
		int y = Math.min(tall - 1, (int) (v * tall));
		return pixels[y * wide + x];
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

	/** Cuts out the cape's face and shrinks it only when it is bigger than it needs to be. */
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
		wide = Math.max(1, Math.min(MOST_WIDE, (int) Math.round(w)));
		tall = Math.max(1, Math.min(MOST_TALL, (int) Math.round(h)));
		int[] result = new int[wide * tall];
		for (int row = 0; row < tall; row++) {
			for (int col = 0; col < wide; col++) {
				long red = 0;
				long green = 0;
				long blue = 0;
				// Several samples a dot, so big pictures shrink smoothly.
				for (int sample = 0; sample < 16; sample++) {
					int x = (int) Math.min(width - 1, left + (col + (sample % 4 + 0.5) / 4) * w / wide);
					int y = (int) Math.min(height - 1, top + (row + (sample / 4 + 0.5) / 4) * h / tall);
					int color = image.getColorArgb(x, y);
					red += color >> 16 & 255;
					green += color >> 8 & 255;
					blue += color & 255;
				}
				result[row * wide + col] = (int) (0xFF000000L | red / 16 << 16 | green / 16 << 8 | blue / 16);
			}
		}
		return result;
	}
}
