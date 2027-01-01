package zen.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.LogoDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

import java.util.function.Consumer;

/**
 * The Zen title screen, laid out like Velo Client's (MIT, see assets/zen/licenses): the logo, a
 * "continue" card, two big buttons, a bar of smaller ones, options and quit, and a row of icons,
 * all in one centred column, with your account in the corner.
 */
public final class MainMenu {
	static final Identifier LOGO_FILL = Identifier.of("zen", "textures/gui/logo_fill.png");
	static final Identifier LOGO_MARK = Identifier.of("zen", "textures/gui/logo_mark.png");
	static final Identifier LOGO_DOT = Identifier.of("zen", "textures/gui/logo_dot.png");
	private static LogoDrawer minecraftLogo;
	private static long openedAt = System.nanoTime();
	private static Screen shown;

	private MainMenu() {
	}

	/** Where everything goes, worked out from the screen size. */
	private record Layout(boolean large, boolean tiny, boolean words, int x, int width, int top,
						  int logo, int brand, int card, int row, int bar, int option, int icon, int gap,
						  int cardY, int rowY, int barY, int optionY, int iconY) {
		static Layout of(int screenWidth, int screenHeight) {
			boolean large = screenHeight >= 320;
			boolean tiny = screenHeight < 215;
			int width = Math.min(screenWidth - 24, Math.clamp(Math.round(screenWidth * 0.52F), 236, large ? 380 : 320));
			int gap = large ? 7 : tiny ? 3 : 5;
			int logo = large ? 30 : tiny ? 18 : 22;
			int card = Hooks.lastPlace() == null ? 0 : large ? 34 : tiny ? 22 : 27;
			int row = large ? 30 : tiny ? 19 : 23;
			int bar = large ? 26 : tiny ? 16 : 20;
			int option = large ? 25 : tiny ? 16 : 20;
			int icon = large ? 20 : tiny ? 13 : 16;
			int pill = large ? 30 : 24;
			int reserve = tiny ? 4 : pill + 16;
			// On a tiny screen the name sits beside the logo, not under it.
			boolean words = !tiny;
			int under = words ? 6 + (large ? 16 : 11) : 0;
			int after = large ? 16 : tiny ? 4 : 10;
			int body = (card > 0 ? card + gap + 2 : 0) + row + gap + bar + gap + option + gap + 2 + icon;
			if (words && logo + under + after + body > screenHeight - reserve - 8) {
				words = false;
				under = 0;
			}
			int brand = logo + under + after;
			int total = brand + body;
			int top = Math.round((screenHeight - total) / 2.0F - screenHeight * 0.03F);
			top = Math.max(4, Math.min(top, screenHeight - reserve - total));
			int cardY = top + brand;
			int rowY = cardY + (card > 0 ? card + gap + 2 : 0);
			int optionY = rowY + row + gap;
			int barY = optionY + option + gap;
			int iconY = barY + bar + gap + 2;
			return new Layout(large, tiny, words, (screenWidth - width) / 2, width, top, logo, brand,
					card, row, bar, option, icon, gap, cardY, rowY, barY, optionY, iconY);
		}
	}

	public static void build(Screen screen, Consumer<MenuButton> add) {
		MinecraftClient client = MinecraftClient.getInstance();
		Layout at = Layout.of(screen.width, screen.height);
		// Changing the window's size must not play the entrance again.
		if (shown != screen) {
			shown = screen;
			openedAt = System.nanoTime();
		}

		if (at.card() > 0) {
			add.accept(new MenuButton(MenuButton.Kind.CONTINUE, at.x(), at.cardY(), at.width(), at.card(), "Jump back in",
					() -> Hooks.jumpBack(client, screen)).detail(Hooks.lastPlace()));
		}
		int half = (at.width() - at.gap()) / 2;
		add.accept(new MenuButton(MenuButton.Kind.TILE, at.x(), at.rowY(), half, at.row(), "Singleplayer",
				() -> client.setScreen(new SelectWorldScreen(screen))).icon("user"));
		add.accept(new MenuButton(MenuButton.Kind.TILE, at.x() + at.width() - half, at.rowY(), half, at.row(), "Multiplayer",
				() -> client.setScreen(new MultiplayerScreen(screen))).icon("users"));

		String[] names = {"YinYang mods", "Cosmetics", "Realms", "Packs"};
		String[] icons = {"mods", "shirt", "home", "layers"};
		Runnable[] actions = {
				() -> client.setScreen(new ZenScreen()),
				() -> openSection(client, Menu.COSMETICS),
				() -> client.setScreen(new RealmsMainScreen(screen)),
				() -> client.setScreen(new PackScreen(client.getResourcePackManager(), manager -> {
					client.options.refreshResourcePacks(manager);
					client.setScreen(screen);
				}, client.getResourcePackDir(), Text.translatable("resourcePack.title")))};
		double part = (at.width() - 4) / (double) names.length;
		for (int i = 0; i < names.length; i++) {
			int left = at.x() + 2 + (int) Math.round(i * part);
			int right = at.x() + 2 + (int) Math.round((i + 1) * part);
			add.accept(new MenuButton(MenuButton.Kind.SEGMENT, left, at.barY() + 2, right - left, at.bar() - 4, names[i],
					actions[i]).icon(icons[i]));
		}

		add.accept(new MenuButton(MenuButton.Kind.TILE, at.x(), at.optionY(), half, at.option(), "Options",
				() -> client.setScreen(new OptionsScreen(screen, client.options))).icon("sliders"));
		add.accept(new MenuButton(MenuButton.Kind.TILE, at.x() + at.width() - half, at.optionY(), half, at.option(), "Quit",
				client::scheduleStop).icon("logout").danger());

		String[] rounds = {"Next background", "Language", "Accessibility", "YinYang settings"};
		String[] marks = {"reload", "language", "accessibility", "settings"};
		Runnable[] does = {
				() -> {
					if (ZenConfig.background() == Backdrop.SCENERY) Scenery.next();
					else ZenConfig.setBackground(Backdrop.SCENERY);
				},
				() -> client.setScreen(new LanguageOptionsScreen(screen, client.options, client.getLanguageManager())),
				() -> client.setScreen(new AccessibilityOptionsScreen(screen, client.options)),
				() -> openSection(client, Menu.SETTINGS)};
		int spread = rounds.length * at.icon() + (rounds.length - 1) * (at.gap() + 1);
		int x = (screen.width - spread) / 2;
		for (int i = 0; i < rounds.length; i++) {
			add.accept(new MenuButton(MenuButton.Kind.ROUND, x + i * (at.icon() + at.gap() + 1), at.iconY(), at.icon(), at.icon(),
					rounds[i], does[i]).icon(marks[i]));
		}

		// Your account in the corner, where the screen is tall enough to have a corner to spare.
		if (!at.tiny()) {
			int height = at.large() ? 30 : 24;
			String name = client.getSession().getUsername();
			int width = Math.round(height + 22 + Math.max(Ui.width(name, true, 0.85F), Ui.width("Wardrobe", false, 0.68F)));
			add.accept(new MenuButton(MenuButton.Kind.ACCOUNT, at.large() ? 14 : 10, screen.height - height - (at.large() ? 12 : 8),
					width, height, "Account", () -> openSection(client, Menu.COSMETICS)).detail(name));
		}
	}

	private static String version(String mod) {
		return FabricLoader.getInstance().getModContainer(mod)
				.map(found -> found.getMetadata().getVersion().getFriendlyString()).orElse("");
	}

	private static void openSection(MinecraftClient client, int section) {
		ZenScreen.selectTab(section);
		client.setScreen(new ZenScreen());
	}

	/** How far the entrance has got, from 0 to 1. */
	static float appear() {
		float open = Math.min(1.0F, (System.nanoTime() - openedAt) / 4.5e8F);
		return 1.0F - (1.0F - open) * (1.0F - open) * (1.0F - open);
	}

	/** Puts up the chosen background; returns false if the screen should draw the normal panorama. */
	public static boolean background(Screen screen, DrawContext context, int mouseX, int mouseY) {
		return Backdrop.draw(context, 0, 0, mouseX, mouseY);
	}

	/** Everything on the title screen except the buttons. */
	public static void render(Screen screen, DrawContext context, boolean ownBackground) {
		int width = screen.width;
		int height = screen.height;
		Layout at = Layout.of(width, height);
		float eased = appear();

		// A little shade, so white writing reads over a bright sky.
		context.fill(0, 0, width, height, ownBackground ? 0x30050505 : 0x50050505);
		context.fillGradient(0, height * 3 / 5, width, height, 0x00030303, 0x90030303);

		Ui.setAlpha(eased);
		float rise = (1.0F - eased) * 8;
		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate(0.0F, rise);

		if (ZenConfig.menuLogo() == 1) minecraftLogo(context, at, width, eased);
		else zenLogo(context, at, width);

		// The bar the four small buttons sit in.
		double radius = Math.min(10, at.bar() / 2.0);
		Ui.rrect(context, at.x(), at.barY(), at.width(), at.bar(), radius, 0xB80C0C0C);
		Ui.ring(context, at.x(), at.barY(), at.width(), at.bar(), radius, 1, 0x2BFFFFFF);
		matrices.popMatrix();

		String line = "MINECRAFT " + version("minecraft") + " \u00B7 YINYANG " + version("zen");
		if (!at.tiny()) {
			Ui.drawRight(context, line, width - 6, height - 20, 0xB0FFFFFF, true, 0.6F);
			Ui.drawRight(context, "Not affiliated with Mojang or Microsoft", width - 6, height - 11, 0x70FFFFFF, false, 0.6F);
		}
		Ui.setAlpha(1.0F);
	}

	/** The yin yang: a black disc, its light half and a rim. Drawn by tools/logo.py. */
	static void logo(DrawContext context, int x, int y, int size) {
		context.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO_FILL, x, y, 0, 0, size, size, size, size, Ui.fade(0xFF0A0A0A));
		context.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO_MARK, x, y, 0, 0, size, size, size, size, Ui.fade(Ui.accent()));
		context.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO_DOT, x, y, 0, 0, size, size, size, size, Ui.fade(Ui.accent()));
	}

	private static void zenLogo(DrawContext context, Layout at, int screenWidth) {
		int size = at.logo();
		if (at.words()) {
			logo(context, (screenWidth - size) / 2, at.top(), size);
			Ui.drawCentered(context, "YINYANG CLIENT", screenWidth / 2.0, at.top() + size + 6, Ui.TEXT, true, at.large() ? 1.7F : 1.25F);
		} else {
			float scale = at.tiny() ? 1.0F : 1.3F;
			float wide = size + 5 + Ui.width("YINYANG CLIENT", true, scale);
			int x = Math.round((screenWidth - wide) / 2);
			logo(context, x, at.top(), size);
			Ui.draw(context, "YINYANG CLIENT", x + size + 5, at.top() + (size - 9 * scale) / 2.0, Ui.TEXT, true, scale);
		}
	}

	private static void minecraftLogo(DrawContext context, Layout at, int screenWidth, float alpha) {
		if (minecraftLogo == null) minecraftLogo = new LogoDrawer(false);
		// The game's logo is 256 wide and about 44 tall; it is shrunk into the space above the buttons.
		float scale = Math.min(at.width() / 256.0F, (at.brand() - 2) / 52.0F);
		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate(screenWidth / 2.0F, at.top());
		matrices.scale(scale, scale);
		// A width of zero centres the logo on the point moved to above.
		minecraftLogo.draw(context, 0, alpha, 0);
		matrices.popMatrix();
	}
}
