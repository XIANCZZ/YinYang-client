package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** What can be changed: the rows of each module's page, the Settings section and the wardrobe. */
final class Settings {
	sealed interface Setting {
		String label();

		default int height() {
			return 17;
		}
	}

	record Header(String label) implements Setting {
		@Override
		public int height() {
			return 14;
		}
	}

	record Toggle(String label, BooleanSupplier get, Consumer<Boolean> set) implements Setting {
	}

	/** Fraction runs from 0 to 1 along the track. */
	record Slider(String label, DoubleSupplier fraction, DoubleConsumer set, Supplier<String> value) implements Setting {
	}

	/** Up to three options sit side by side; more are stepped through with arrows. */
	record Choice(String label, String[] options, IntSupplier selected, IntConsumer choose) implements Setting {
	}

	record Colors(String label, Supplier<int[]> colors, IntSupplier selected, IntConsumer choose) implements Setting {
	}

	/** A key; choosing -1 clears it. */
	record Key(String label, Supplier<String> value, IntConsumer bind) implements Setting {
	}

	record Action(String label, String button, Runnable run) implements Setting {
	}

	interface Drawer {
		void draw(DrawContext context, double x, double y, double width, double height);
	}

	/** A look at what the other rows change. */
	record Sample(int height, Drawer drawer) implements Setting {
		@Override
		public String label() {
			return "";
		}
	}

	interface TileDrawer {
		void draw(DrawContext context, int index, double x, double y, double width, double height);
	}

	/** Pictures to pick from, a few across. */
	record Tiles(int count, int across, int tile, IntSupplier selected, IntConsumer choose, TileDrawer drawer)
			implements Setting {
		@Override
		public String label() {
			return "";
		}

		@Override
		public int height() {
			return (count + across - 1) / across * (tile + 3) - 3;
		}
	}

	private Settings() {
	}

	private static Slider slider(String label, double min, double max, DoubleSupplier get, DoubleConsumer set,
								 Supplier<String> value) {
		return new Slider(label, () -> (get.getAsDouble() - min) / (max - min),
				fraction -> set.accept(min + fraction * (max - min)), value);
	}

	private static Toggle module(String label, Feature feature) {
		return new Toggle(label, () -> ZenConfig.isOn(feature), on -> {
			ZenConfig.set(feature, on);
			ZenConfig.save();
		});
	}

	private static String percent(double value) {
		return Math.round(value * 100) + "%";
	}

	private static boolean inWorld() {
		return MinecraftClient.getInstance().world != null;
	}

	/** The page of one module. {@code move} opens the HUD editor, {@code waypoints} the waypoint list. */
	static List<Setting> of(Feature feature, Runnable move, Runnable waypoints) {
		List<Setting> list = new ArrayList<>();
		KeyBinding binding = Keys.of(feature);
		if (binding != null) {
			String label = feature == Feature.ZOOM || feature == Feature.FREELOOK ? "Key"
					: feature == Feature.WAYPOINTS || feature == Feature.EMOTES ? "Open key"
					: feature == Feature.COPY_COORDS ? "Copy key" : "Toggle key";
			list.add(new Key(label, () -> Keys.name(binding), code -> Keys.set(binding, code)));
		} else {
			list.add(new Key("Toggle key", () -> Keys.name(ZenConfig.bind(feature)), code -> ZenConfig.setBind(feature, code)));
		}

		switch (feature) {
			case MINIMAP -> list.add(new Choice("Zoom", new String[]{"Near", "Normal", "Far"}, ZenConfig::minimapZoom,
					ZenConfig::setMinimapZoom));
			case ZOOM -> {
				list.add(new Choice("Key works by", new String[]{"Hold", "Toggle"}, () -> ZenConfig.zoomToggle() ? 1 : 0,
						index -> ZenConfig.setZoomToggle(index == 1)));
				list.add(slider("Strength", 1.5, 12.0, ZenConfig::zoomStrength, ZenConfig::setZoomStrength,
						() -> String.format("%.1fx", ZenConfig.zoomStrength())));
				list.add(new Choice("Speed", new String[]{"Instant", "Fast", "Smooth", "Slow"}, ZenConfig::zoomSpeed,
						ZenConfig::setZoomSpeed));
				list.add(module("Scroll to adjust", Feature.SCROLL_ZOOM));
				list.add(new Toggle("Steady aim", ZenConfig::zoomSteady, ZenConfig::setZoomSteady));
				list.add(new Toggle("Cinematic camera", ZenConfig::zoomCinematic, ZenConfig::setZoomCinematic));
			}
			case FREELOOK -> {
				list.add(new Choice("Key works by", new String[]{"Hold", "Toggle"}, () -> ZenConfig.freelookToggle() ? 1 : 0,
						index -> ZenConfig.setFreelookToggle(index == 1)));
				list.add(new Choice("Camera", new String[]{"Behind", "Front", "Own eyes"}, ZenConfig::freelookCamera,
						ZenConfig::setFreelookCamera));
			}
			case TOGGLE_SPRINT, TOGGLE_SNEAK -> list.add(module("Show status on screen", Feature.SPRINT_STATUS));
			case WAYPOINTS -> {
				if (inWorld()) list.add(new Action("Your saved spots", "Open", waypoints));
			}
			case HIT_COLOR -> list.add(new Colors("Colour", () -> Combat.HIT_COLORS, ZenConfig::hitColor, ZenConfig::setHitColor));
			case CUSTOM_SKY -> list.add(new Choice("Sky", CustomSky.NAMES, ZenConfig::skyStyle, ZenConfig::setSkyStyle));
			case MOTION_BLUR -> {
				list.add(new Choice("Style", new String[]{"Camera", "Trail"}, ZenConfig::blurStyle, ZenConfig::setBlurStyle));
				list.add(new Choice("Strength", new String[]{"Light", "Medium", "Strong", "Max"},
						ZenConfig::blurStrength, ZenConfig::setBlurStrength));
			}
			case CROSSHAIR -> {
				list.add(new Choice("Shape", new String[]{"Dot", "Plus", "Circle", "Square"}, ZenConfig::crosshairShape,
						ZenConfig::setCrosshairShape));
				list.add(slider("Size", 0.6, 2.5, ZenConfig::crosshairSize, ZenConfig::setCrosshairSize,
						() -> percent(ZenConfig.crosshairSize())));
			}
			case ALWAYS_DAY -> list.add(new Choice("Time of day", new String[]{"Noon", "Sunset", "Night", "Dawn"},
					ZenConfig::skyChoice, ZenConfig::setSkyChoice));
			case SMALL_HANDS -> {
				list.add(slider("Hand size", 0.3, 1.0, ZenConfig::handSize, ZenConfig::setHandSize,
						() -> percent(ZenConfig.handSize())));
				list.add(slider("Lower by", 0.0, 0.3, ZenConfig::handDrop, ZenConfig::setHandDrop,
						() -> percent(ZenConfig.handDrop() / 0.3)));
			}
			case LOW_SHIELD -> list.add(slider("Lower by", 0.05, 0.35, ZenConfig::shieldDrop, ZenConfig::setShieldDrop,
					() -> percent(ZenConfig.shieldDrop() / 0.35)));
			case SIDE_SHIELD -> list.add(slider("Move by", 0.05, 0.4, ZenConfig::shieldSide, ZenConfig::setShieldSide,
					() -> percent(ZenConfig.shieldSide() / 0.4)));
			case KILL_EFFECT -> list.add(new Choice("Effect", Combat.KILL_EFFECTS, ZenConfig::killEffect, ZenConfig::setKillEffect));
			case ITEM_POSITION -> {
				list.add(slider("Left or right", -0.5, 0.5, ZenConfig::itemX, ZenConfig::setItemX,
						() -> percent(ZenConfig.itemX() * 2)));
				list.add(slider("Down or up", -0.5, 0.5, ZenConfig::itemY, ZenConfig::setItemY,
						() -> percent(ZenConfig.itemY() * 2)));
				list.add(slider("Near or far", -0.5, 0.5, ZenConfig::itemZ, ZenConfig::setItemZ,
						() -> percent(-ZenConfig.itemZ() * 2)));
			}
			case HIT_SOUND -> list.add(new Choice("Sound", Combat.SOUNDS, ZenConfig::hitSound, index -> {
				ZenConfig.setHitSound(index);
				Combat.playHit(MinecraftClient.getInstance());
			}));
			case HEALTH_BARS -> {
				list.add(new Sample(46, (context, x, y, width, height) ->
						HealthBars.preview(context, x + width / 2, y + height - 5, (float) Math.min(1.5, ZenConfig.healthSize() * 1.2))));
				list.add(new Choice("Style", new String[]{"Bar", "Hearts", "Number"}, ZenConfig::healthStyle,
						ZenConfig::setHealthStyle));
				list.add(slider("Size", 0.6, 1.6, ZenConfig::healthSize, ZenConfig::setHealthSize,
						() -> percent(ZenConfig.healthSize())));
				list.add(new Toggle("Show names", ZenConfig::healthName, ZenConfig::setHealthName));
				list.add(new Choice("Show on", new String[]{"Players", "+ Mobs"}, ZenConfig::healthTargets,
						ZenConfig::setHealthTargets));
				list.add(new Toggle("Only when hurt", ZenConfig::healthOnlyHurt, ZenConfig::setHealthOnlyHurt));
			}
			case HITBOXES -> {
				list.add(slider("Box size (look only)", 1.0, 1.5, ZenConfig::hitboxSize, ZenConfig::setHitboxSize,
						() -> percent(ZenConfig.hitboxSize())));
				list.add(slider("Line thickness", 1.0, 6.0, ZenConfig::hitboxWidth, ZenConfig::setHitboxWidth,
						() -> String.format("%.1f", ZenConfig.hitboxWidth())));
				list.add(new Colors("Colour", Outlines::colors, ZenConfig::hitboxColor, ZenConfig::setHitboxColor));
				list.add(new Choice("Draw on", new String[]{"Players", "+ Mobs", "Everything"}, ZenConfig::hitboxTargets,
						ZenConfig::setHitboxTargets));
				list.add(module("Red eye line", Feature.HITBOX_EYE));
				list.add(module("Blue look ray", Feature.HITBOX_LOOK));
				list.add(module("Reach colours", Feature.HITBOX_TARGET));
				list.add(module("Hit flash", Feature.HITBOX_HURT));
			}
			case KEYSTROKES -> {
				list.add(new Toggle("Mouse buttons", ZenConfig::keyMouse, ZenConfig::setKeyMouse));
				list.add(new Toggle("Space bar", ZenConfig::keySpace, ZenConfig::setKeySpace));
			}
			case ARMOR -> {
				list.add(new Choice("Layout", new String[]{"Column", "Row"}, ZenConfig::armorLayout, ZenConfig::setArmorLayout));
				list.add(new Choice("Durability", new String[]{"Uses left", "Percent"}, ZenConfig::armorValue,
						ZenConfig::setArmorValue));
			}
			case POTIONS -> list.add(new Toggle("Time bars", ZenConfig::potionBars, ZenConfig::setPotionBars));
			case LOOT_BEAMS -> {
				list.add(new Choice("Show on", new String[]{"Everything", "Good loot"}, () -> ZenConfig.lootGoodOnly() ? 1 : 0,
						index -> ZenConfig.setLootGoodOnly(index == 1)));
				list.add(new Choice("Colour", new String[]{"By value", "Accent"}, () -> ZenConfig.lootAccent() ? 1 : 0,
						index -> ZenConfig.setLootAccent(index == 1)));
				list.add(slider("Height", 0.8, 4.0, ZenConfig::lootHeight, ZenConfig::setLootHeight,
						() -> String.format("%.1f blocks", ZenConfig.lootHeight())));
				list.add(new Toggle("Item names", ZenConfig::lootNames, ZenConfig::setLootNames));
			}
			default -> {
			}
		}

		HudBox box = HudBox.of(feature);
		if (box != null && !box.replaced()) look(list, box, move);
		return list;
	}

	/** The look rows of one box, for the HUD editor's panel. */
	static List<Setting> box(HudBox box) {
		List<Setting> list = new ArrayList<>();
		look(list, box, null);
		return list;
	}

	/** The rows every HUD box has. */
	private static void look(List<Setting> list, HudBox box, Runnable move) {
		list.add(new Header("Look on screen"));
		if (box.isText()) {
			list.add(new Sample(24, (context, x, y, width, height) -> {
				ZenHud.Line line = ZenHud.sample(box);
				double wide = ZenHud.lineWidth(box, line);
				Ui.beginBox(box);
				try {
					ZenHud.drawLine(context, box, line, x + (width - wide) / 2, y + (height - 13) / 2, wide);
				} finally {
					Ui.endBox();
				}
			}));
		}
		String[] styles = new String[ZenConfig.STYLE_NAMES.length + 1];
		styles[0] = "Same as HUD";
		System.arraycopy(ZenConfig.STYLE_NAMES, 0, styles, 1, ZenConfig.STYLE_NAMES.length);
		list.add(new Choice("Background", styles,
				() -> ZenConfig.boxChoice(box) < 0 ? 0 : ZenConfig.styleIndex(ZenConfig.boxChoice(box)) + 1, index -> {
			ZenConfig.setBoxGlass(box, index == 0 ? -1 : ZenConfig.STYLE_CODES[index - 1]);
			ZenConfig.save();
		}));
		list.add(new Colors("Colour", ZenConfig::panelColors, () -> ZenConfig.boxColorChoice(box),
				index -> ZenConfig.setBoxColor(box, index)));
		list.add(slider("Strength", 0.0, 1.0, () -> ZenConfig.boxOpacity(box),
				value -> ZenConfig.setBoxOpacity(box, value), () -> percent(ZenConfig.boxOpacity(box))));
		list.add(slider("Size", ZenConfig.MIN_SCALE, ZenConfig.MAX_SCALE, () -> ZenConfig.boxScale(box),
				value -> ZenConfig.setBoxScale(box, value), () -> percent(ZenConfig.boxScale(box))));
		list.add(slider("Corners", 0.0, 2.0, () -> ZenConfig.boxRoundness(box),
				value -> ZenConfig.setBoxRoundness(box, value), () -> percent(ZenConfig.boxRoundness(box) / 2)));
		list.add(new Colors("Text colour", ZenConfig::textColors, () -> ZenConfig.boxTextColor(box),
				index -> ZenConfig.setBoxTextColor(box, index)));
		if (box.isText() && box != HudBox.SPRINT) {
			list.add(new Toggle("Show label", () -> ZenConfig.boxLabel(box), on -> ZenConfig.setBoxLabel(box, on)));
		}
		if (move != null && inWorld()) list.add(new Action("Position", "Move", move));
		list.add(new Action("Copy to all", "Apply", () -> {
			ZenConfig.copyBoxLook(box);
			ZenHud.notice("Look copied to every box");
		}));
		list.add(new Action("Reset this box", "Reset", () -> ZenConfig.resetBox(box)));
	}

	/** The Style section: font, backgrounds and colours. */
	static List<Setting> style() {
		List<Setting> list = new ArrayList<>();
		list.add(new Header("Font"));
		list.add(new Tiles(Ui.FONT_NAMES.length, 5, 30, ZenConfig::font, ZenConfig::setFont,
				(context, index, x, y, width, height) -> {
					float scale = Math.min(1.1F, (float) ((width - 6) / Math.max(1.0F, Ui.widthIn(index, "Aa Bb 123", 1.0F))));
					Ui.drawIn(context, index, "Aa Bb 123", x + width / 2, y + 5, Ui.TEXT, scale);
					label(context, Ui.FONT_NAMES[index], x, y, width, height);
				}));

		list.add(new Header("Menu background"));
		list.add(new Tiles(Styles.BACKGROUNDS.length, 4, 36, Styles::chosenBackground, Styles::chooseBackground,
				(context, index, x, y, width, height) -> {
					Styles.swatch(context, index, x + 3, y + 3, width - 6, height - 14);
					label(context, Styles.BACKGROUNDS[index], x, y, width, height);
				}));
		list.add(new Choice("Scene", Scenery.NAMES,
				ZenConfig::scene, ZenConfig::setScene));
		list.add(new Action("Your own picture: put it here", "Open",
				() -> net.minecraft.util.Util.getOperatingSystem().open(Scenery.makeFolder())));
		list.add(new Colors("Plain colour", () -> ZenConfig.BACKGROUND_COLORS,
				() -> ZenConfig.background() == 3 ? ZenConfig.backgroundColorIndex() : -1, ZenConfig::setBackgroundColor));
		list.add(module("YinYang main menu", Feature.MAIN_MENU));
		list.add(new Choice("Logo", new String[]{"YinYang", "Minecraft"}, ZenConfig::menuLogo, ZenConfig::setMenuLogo));

		list.add(new Header("This menu"));
		int[] themes = new int[Ui.THEMES.length];
		for (int i = 0; i < themes.length; i++) themes[i] = Ui.THEMES[i][0];
		list.add(new Colors("Accent colour", () -> themes, ZenConfig::theme, ZenConfig::setTheme));
		list.add(new Colors("Menu colour", () -> ZenConfig.MENU_COLORS, ZenConfig::menuColorIndex, ZenConfig::setMenuColor));
		list.add(slider("Menu solidness", 0.4, 1.0, ZenConfig::menuOpacity, ZenConfig::setMenuOpacity,
				() -> percent(ZenConfig.menuOpacity())));
		list.add(module("Rainbow accent", Feature.RAINBOW));
		list.add(module("Liquid glass", Feature.LIQUID_GLASS));
		list.add(slider("Corners", 0.0, 2.0, ZenConfig::roundness, ZenConfig::setRoundness,
				() -> percent(ZenConfig.roundness() / 2)));

		list.add(new Header("HUD background"));
		hudBackground(list);
		return list;
	}

	private static void label(DrawContext context, String name, double x, double y, double width, double height) {
		float scale = Math.clamp((float) ((width - 4) / Math.max(1.0F, Ui.width(name, true, 1.0F))), 0.5F, 0.66F);
		Ui.drawCentered(context, Ui.fit(name, true, scale, width - 3), x + width / 2, y + height - 9, Ui.MUTED, true, scale);
	}

	/** The panels behind every HUD box. */
	private static void hudBackground(List<Setting> list) {
		list.add(new Choice("Style", ZenConfig.STYLE_NAMES,
				() -> ZenConfig.styleIndex(ZenConfig.isOn(Feature.HUD_BACKGROUND) ? ZenConfig.glassStyle() : 3), index -> {
			int code = ZenConfig.STYLE_CODES[index];
			ZenConfig.set(Feature.HUD_BACKGROUND, code != 3);
			if (code != 3) ZenConfig.setGlassStyle(code);
			ZenConfig.clearBoxLooks(3);
		}));
		list.add(new Colors("Colour", ZenConfig::panelColors,
				() -> ZenConfig.glassStyle() >= 2 && ZenConfig.isOn(Feature.HUD_BACKGROUND) ? ZenConfig.panelColorIndex() : -1,
				index -> {
					ZenConfig.setPanelColor(index);
					ZenConfig.clearBoxLooks(3);
					ZenConfig.clearBoxLooks(4);
				}));
		list.add(slider("Strength", 0.0, 1.0, ZenConfig::hudOpacity, value -> {
			ZenConfig.setHudOpacity(value);
			ZenConfig.clearBoxLooks(1);
		}, () -> percent(ZenConfig.hudOpacity())));
	}

	/** The Settings section. */
	static List<Setting> general(Runnable move) {
		List<Setting> list = new ArrayList<>();
		list.add(new Header("HUD"));
		list.add(slider("Size", 0.6, 1.4, ZenConfig::hudScale, ZenConfig::setHudScale, () -> percent(ZenConfig.hudScale())));
		list.add(new Choice("Preset", new String[]{"Default", "Minimal", "PvP", "Survival"}, () -> -1, index -> {
			Presets.apply(index);
			ZenHud.notice("HUD preset applied");
		}));
		if (inWorld()) list.add(new Action("Positions", "Move", move));
		list.add(new Action("Reset places and looks", "Reset", () -> {
			ZenConfig.resetPositions();
			ZenHud.notice("HUD reset");
		}));

		list.add(new Header("Sound"));
		list.add(module("Interface sounds", Feature.UI_SOUNDS));
		list.add(slider("Volume", 0.0, 1.0, ZenConfig::uiVolume, ZenConfig::setUiVolume, () -> percent(ZenConfig.uiVolume())));

		list.add(new Header("Keys"));
		for (Keys.Own own : Keys.own()) {
			list.add(new Key(own.label(), () -> Keys.name(own.binding()), code -> Keys.set(own.binding(), code)));
		}

		list.add(new Header("Performance"));
		list.add(new Choice("FPS boost", Performance.NAMES, () -> -1, Performance::apply));

		list.add(new Header("Your setups"));
		list.add(new Choice("Save to slot", new String[]{"1", "2", "3"}, () -> -1,
				slot -> ZenHud.notice(ZenConfig.saveSetup(slot) ? "Saved to slot " + (slot + 1) : "Could not save")));
		list.add(new Choice("Load slot", new String[]{"1", "2", "3"}, () -> -1,
				slot -> ZenHud.notice(ZenConfig.loadSetup(slot) ? "Loaded slot " + (slot + 1) : "Slot " + (slot + 1) + " is empty")));
		return list;
	}

	/** The rows under the wardrobe's pictures. */
	static List<Setting> wardrobe(Feature shown) {
		List<Setting> list = new ArrayList<>();
		if (shown == Feature.WINGS) {
			list.add(slider("Wing size", 0.4, 1.2, ZenConfig::wingSize, ZenConfig::setWingSize,
					() -> percent(ZenConfig.wingSize())));
		}
		if (shown == Feature.CAPE) list.add(new Action("Your own cape.png", "Folder", CustomCape::openFolder));
		return list;
	}
}
