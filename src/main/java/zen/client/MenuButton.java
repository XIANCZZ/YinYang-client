package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;

/** The buttons of the Zen main menu, one look for each place they sit. */
public class MenuButton extends ClickableWidget {
	enum Kind {
		CONTINUE, TILE, SEGMENT, ROUND, ACCOUNT
	}

	private static final int TEXT = 0xFFF1EDED;
	private static final int SOFT = 0xFF989898;

	private final Kind kind;
	private final Runnable action;
	private String icon;
	private String detail;
	private boolean danger;
	private float glow;
	private long lastFrame = System.nanoTime();

	MenuButton(Kind kind, int x, int y, int width, int height, String label, Runnable action) {
		super(x, y, width, height, Text.literal(label));
		this.kind = kind;
		this.action = action;
	}

	/** One of the line icons. */
	MenuButton icon(String value) {
		icon = value;
		return this;
	}

	/** The server or world to continue, or the account's name. */
	MenuButton detail(String value) {
		detail = value;
		return this;
	}

	/** Lights up red, for Quit. */
	MenuButton danger() {
		danger = true;
		return this;
	}

	@Override
	protected void renderWidget(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		long now = System.nanoTime();
		float seconds = Math.min(0.1F, (now - lastFrame) / 1.0e9F);
		lastFrame = now;
		glow = Ui.approach(glow, isSelected() ? 1.0F : 0.0F, seconds, 14);

		float appear = MainMenu.appear();
		Ui.setAlpha(appear);
		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate(0.0F, (1.0F - appear) * 8);
		switch (kind) {
			case CONTINUE -> card(context);
			case TILE -> tile(context);
			case SEGMENT -> segment(context);
			case ROUND -> round(context);
			case ACCOUNT -> account(context);
		}
		matrices.popMatrix();
		Ui.setAlpha(1.0F);
	}

	private int light() {
		return danger ? 0xFFFF6B7A : Ui.accent();
	}

	/** A dark pane with a thin rim that takes your colour under the pointer. */
	private void pane(DrawContext context, double radius) {
		int x = getX();
		int y = getY();
		Ui.rrect(context, x, y, width, height, radius, Ui.mix(0xB80C0C0C, 0xD4141414, glow));
		Ui.rrect(context, x, y, width, height, radius, Ui.mix(0x0CFFFFFF, Ui.withAlpha(light(), 0.22F), glow),
				Ui.mix(0x05FFFFFF, Ui.withAlpha(light(), 0.08F), glow));
		Ui.ring(context, x, y, width, height, radius, 1, Ui.mix(0x30FFFFFF, Ui.withAlpha(light(), 0.95F), glow));
	}

	private void card(DrawContext context) {
		int x = getX();
		int y = getY();
		pane(context, Math.min(10, height / 2.0));
		int pad = height >= 30 ? 6 : 4;
		int box = height - pad * 2;
		Ui.rrect(context, x + pad, y + pad, box, box, 6, Ui.withAlpha(Ui.accent(), 0.25F));
		MainMenu.logo(context, x + pad + 2, y + pad + 2, box - 4);

		int playHeight = box;
		int playWidth = Math.round(Ui.width("Play", true, 0.85F)) + 28;
		int playX = x + width - pad - playWidth;
		Ui.rrect(context, playX, y + pad, playWidth, playHeight, Math.min(8, playHeight / 2.0),
				Ui.mix(Ui.accent(), 0xFFFFFFFF, 0.2F * glow), Ui.mix(Ui.accentDeep(), Ui.accent(), glow));
		Glyphs.draw(context, "play", playX + 8, y + height / 2.0 - 4, 8, 0xFF101010);
		Ui.draw(context, "Play", playX + 20, y + height / 2.0 - 4, 0xFF101010, true, 0.85F);

		int textX = x + pad + box + 8;
		double room = playX - textX - 6;
		if (height >= 25) {
			Ui.draw(context, "CONTINUE", textX, y + height / 2.0 - 9, SOFT, true, 0.6F);
			Ui.draw(context, Ui.fit(detail, true, 0.88F, room), textX, y + height / 2.0, TEXT, true, 0.88F);
		} else {
			Ui.draw(context, Ui.fit(detail, true, 0.82F, room), textX, y + height / 2.0 - 4, TEXT, true, 0.82F);
		}
	}

	private void tile(DrawContext context) {
		int x = getX();
		int y = getY();
		pane(context, Math.min(10, height / 2.0));
		int size = height >= 28 ? 12 : height >= 19 ? 10 : 8;
		int left = height >= 19 ? 10 : 7;
		int color = Ui.mix(TEXT, 0xFFFFFFFF, glow);
		Glyphs.draw(context, icon, x + left, y + (height - size) / 2.0, size, color);
		float scale = height >= 28 ? 1.0F : height >= 19 ? 0.9F : 0.76F;
		Ui.draw(context, Ui.fit(getMessage().getString(), true, scale, width - left * 2 - size - 16),
				x + left + size + 7, y + (height - 8.5 * scale) / 2.0, color, true, scale);
		Glyphs.draw(context, "chev_r", x + width - left - 8 + 2 * glow, y + height / 2.0 - 4, 8,
				Ui.mix(0x80FFFFFF, light(), glow));
	}

	private void segment(DrawContext context) {
		int x = getX();
		int y = getY();
		if (glow > 0.01F) Ui.rrect(context, x, y, width, height, Math.min(8, height / 2.0), Ui.withAlpha(0xFFFFFF, 0.16F * glow));
		int size = height >= 20 ? 11 : 9;
		int color = Ui.mix(0xFFE3E3E3, 0xFFFFFFFF, glow);
		String label = getMessage().getString();
		float scale = Math.min(height >= 20 ? 0.85F : 0.74F, (width - size - 10) / Math.max(1.0F, Ui.width(label, true, 1.0F)));
		double wide = size + 4 + Ui.width(label, true, scale);
		double left = x + (width - wide) / 2.0;
		Glyphs.draw(context, icon, left, y + (height - size) / 2.0, size, Ui.mix(color, Ui.accent(), glow));
		Ui.draw(context, label, left + size + 4, y + (height - 8.5 * scale) / 2.0, color, true, scale);
	}

	private void round(DrawContext context) {
		int x = getX();
		int y = getY();
		pane(context, width / 2.0);
		int size = Math.round(width * 0.58F);
		Glyphs.draw(context, icon, x + (width - size) / 2.0, y + (height - size) / 2.0, size, Ui.mix(0xFFE3E3E3, 0xFFFFFFFF, glow));
	}

	private void account(DrawContext context) {
		int x = getX();
		int y = getY();
		pane(context, 9);
		int head = height - 10;
		PlayerSkinDrawer.draw(context, SkinPreview.ownSkin(MinecraftClient.getInstance()), x + 5, y + 5, head);
		int textX = x + 5 + head + 7;
		Ui.draw(context, detail, textX, y + height / 2.0 - 9, TEXT, true, 0.85F);
		Ui.draw(context, "Wardrobe", textX, y + height / 2.0 + 2, SOFT, false, 0.68F);
		Glyphs.draw(context, "chev_u", x + width - 13, y + height / 2.0 - 4, 8, 0xC0FFFFFF);
	}

	@Override
	public void onClick(Click click, boolean doubled) {
		action.run();
	}

	@Override
	protected void appendClickableNarrations(NarrationMessageBuilder builder) {
		appendDefaultNarrations(builder);
	}
}
