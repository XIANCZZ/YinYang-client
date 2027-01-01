package zen.client;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/** Small white line icons for the menus, tinted as they are drawn. See assets/zen/licenses. */
final class Glyphs {
	private static final int SOURCE = 64;

	private Glyphs() {
	}

	static void draw(DrawContext context, String name, double x, double y, double size, int color) {
		var matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate((float) x, (float) y);
		matrices.scale((float) (size / SOURCE), (float) (size / SOURCE));
		context.drawTexture(RenderPipelines.GUI_TEXTURED, Identifier.of("zen", "textures/gui/icons/" + name + ".png"),
				0, 0, 0, 0, SOURCE, SOURCE, SOURCE, SOURCE, Ui.fade(color));
		matrices.popMatrix();
	}
}
