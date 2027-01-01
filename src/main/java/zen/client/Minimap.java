package zen.client;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import org.joml.Matrix3x2fStack;

/** The ground around you from above, north up. It shows land and your waypoints, never players or mobs. */
final class Minimap {
	private static final int SIZE = 64;
	private static final Identifier ID = Identifier.of("zen", "minimap");
	/** Blocks per pixel for each zoom: near, normal, far. */
	private static final double[] SPAN = {0.75, 1.0, 2.0};

	private static NativeImageBackedTexture texture;
	private static long sampledAt;

	private Minimap() {
	}

	static void render(DrawContext context, MinecraftClient client) {
		if (client.world == null || client.player == null) return;
		if (texture == null) {
			texture = new NativeImageBackedTexture("zen minimap", SIZE, SIZE, true);
			client.getTextureManager().registerTexture(ID, texture);
		}
		long now = System.currentTimeMillis();
		if (now - sampledAt > 400) {
			sampledAt = now;
			sample(client);
		}

		HudBox box = HudBox.MINIMAP;
		double[] at = ZenHud.place(context, box, box.width, box.height);
		int x = (int) Math.round(at[0]);
		int y = (int) Math.round(at[1]);
		Ui.glass(context, x, y, box.width, box.height, 6);
		context.drawTexture(RenderPipelines.GUI_TEXTURED, ID, x + 3, y + 3, 0, 0, SIZE, SIZE, SIZE, SIZE);

		double span = SPAN[ZenConfig.minimapZoom()];
		double middleX = x + 3 + SIZE / 2.0;
		double middleY = y + 3 + SIZE / 2.0;
		if (ZenConfig.isOn(Feature.WAYPOINTS)) {
			for (Waypoint point : Waypoints.all()) {
				if (!point.shown || !Waypoints.here(point)) continue;
				double dx = Math.clamp((point.x - client.player.getX()) / span, -30, 30);
				double dz = Math.clamp((point.z - client.player.getZ()) / span, -30, 30);
				Ui.rrect(context, middleX + dx - 2, middleY + dz - 2, 4, 4, 2, point.color);
			}
		}
		// You, pointing the way you face.
		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate((float) middleX, (float) middleY);
		matrices.rotate((float) Math.toRadians(client.player.getYaw() + 180.0F));
		for (int i = 0; i < 6; i++) {
			Ui.rrect(context, -(i + 2) / 2.0, -4 + i, i + 2, 1, 0, 0xFFFFFFFF);
		}
		matrices.popMatrix();
		Ui.draw(context, "N", middleX - 2.5, y + 4, Ui.TEXT, true, 0.75F, true);
	}

	private static void sample(MinecraftClient client) {
		ClientWorld world = client.world;
		NativeImage image = texture.getImage();
		if (image == null) return;
		double span = SPAN[ZenConfig.minimapZoom()];
		boolean roofed = world.getDimension().hasCeiling();
		int playerY = client.player.getBlockY();
		BlockPos.Mutable pos = new BlockPos.Mutable();
		int[] north = new int[SIZE];
		for (int row = -1; row < SIZE; row++) {
			for (int col = 0; col < SIZE; col++) {
				int bx = (int) Math.floor(client.player.getX() + (col - SIZE / 2) * span);
				int bz = (int) Math.floor(client.player.getZ() + (row - SIZE / 2) * span);
				int top;
				if (roofed) {
					// Under a roof, show the floor around your own height.
					top = playerY + 2;
					pos.set(bx, top, bz);
					while (top > playerY - 24 && world.getBlockState(pos).isAir()) pos.setY(--top);
				} else {
					top = world.getTopY(Heightmap.Type.WORLD_SURFACE, bx, bz) - 1;
				}
				if (row >= 0) {
					pos.set(bx, top, bz);
					BlockState state = world.getBlockState(pos);
					int rgb = state.getMapColor(world, pos).color;
					// Slopes are lighter going up and darker going down.
					float shade = top > north[col] ? 1.12F : top < north[col] ? 0.78F : 0.94F;
					int red = Math.min(255, (int) ((rgb >> 16 & 255) * shade));
					int green = Math.min(255, (int) ((rgb >> 8 & 255) * shade));
					int blue = Math.min(255, (int) ((rgb & 255) * shade));
					image.setColorArgb(col, row, rgb == 0 ? 0xFF0E0E0E : 0xFF000000 | red << 16 | green << 8 | blue);
				}
				north[col] = top;
			}
		}
		texture.upload();
	}
}
