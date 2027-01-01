package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Capes as real pictures on the graphics card, sharp at any distance. Each is repainted now and
 * then so that its design keeps moving.
 */
final class CapeArt {
	/** The cape you wear. */
	static final int WIDTH = 128;
	static final int HEIGHT = 256;
	/** The little ones in the wardrobe. */
	static final int TILE_WIDTH = 48;
	static final int TILE_HEIGHT = 96;

	private static final class Sheet {
		final Identifier id;
		final NativeImageBackedTexture texture;
		int style = -1;
		long paintedAt;

		Sheet(String name, int width, int height) {
			id = Identifier.of("zen", "cosmetics/" + name);
			texture = new NativeImageBackedTexture(() -> "zen " + name, new NativeImage(width, height, false));
			MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
		}

		Identifier show(int wanted, long every) {
			long now = System.currentTimeMillis();
			NativeImage image = texture.getImage();
			if (image != null && (wanted != style || now - paintedAt >= every)) {
				style = wanted;
				paintedAt = now;
				paint(image, wanted);
				texture.upload();
			}
			return id;
		}
	}

	private static Sheet worn;
	private static final Sheet[] tiles = new Sheet[Cosmetics.CAPES.length];

	private CapeArt() {
	}

	static Identifier worn(int style) {
		if (worn == null) worn = new Sheet("cape", WIDTH, HEIGHT);
		return worn.show(style, 60);
	}

	static Identifier tile(int style) {
		if (tiles[style] == null) tiles[style] = new Sheet("cape_tile_" + style, TILE_WIDTH, TILE_HEIGHT);
		return tiles[style].show(style, 200);
	}

	private static void paint(NativeImage image, int style) {
		int width = image.getWidth();
		int height = image.getHeight();
		double time = Cosmetics.now();
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				image.setColorArgb(x, y, Cosmetics.capeColor(style, x, y, width, height, time) | 0xFF000000);
			}
		}
	}
}
