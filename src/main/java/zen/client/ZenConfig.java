package zen.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ZenConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("zen.json");
	private static Data data = new Data();

	private static final class Data {
		Map<String, Boolean> features = new HashMap<>();
		double previousGamma = 0.5;
		int theme = 9;
		double hudOpacity = 0.75;
		double zoomStrength = 4.0;
		Map<String, double[]> positions = new HashMap<>();
		/**
		 * Per HUD box: size, background opacity (-1 follows the global one), roundness (-1 global),
		 * background style (-1 global, 3 none), panel colour (-1 global), text colour, label (1 shown).
		 */
		Map<String, double[]> boxStyles = new HashMap<>();
		double roundness = 1.3;
		int glassStyle = 0;
		int background = 10;
		/** Which scenery picture: 0 shows them in turn. */
		int scene = 0;
		boolean ownPictures = true;
		/** 0 in settings saved before the scenery backgrounds came. */
		int menuRevision = 0;
		int backgroundColor = 0;
		int panelColor = 0;
		int menuColor = 0;
		double menuOpacity = 0.93;
		double uiVolume = 0.6;
		/** Which side the HUD editor's panel comes from. */
		boolean editorLeft = false;
		int menuLogo = 0;
		int font = 0;
		double hitboxSize = 1.0;
		int zoomSpeed = 2;
		boolean zoomToggle = false;
		boolean zoomSteady = true;
		boolean zoomCinematic = false;
		boolean freelookToggle = false;
		int freelookCamera = 0;
		int blurStrength = 1;
		int blurStyle = 0;
		int skyStyle = 0;
		int healthLook = 0;
		boolean healthName = true;
		boolean lootGoodOnly = false;
		boolean lootAccent = false;
		boolean lootNames = true;
		double lootHeight = 2.0;
		/** A key of your own for switching a module on and off. */
		Map<String, Integer> binds = new HashMap<>();
		int armorLayout = 0;
		int armorValue = 0;
		boolean potionBars = true;
		boolean keyMouse = true;
		boolean keySpace = true;
		int healthTargets = 1;
		boolean healthOnlyHurt = false;
		double healthSize = 1.0;
		/** Where "Jump back in" goes: a server address, or a world's folder name. */
		String lastServer;
		String lastServerName;
		String lastWorld;
		String lastWorldName;
		int crosshairShape = 0;
		double crosshairSize = 1.0;
		int skyTime = 0;
		double hudScale = 1.0;
		boolean cosmeticaKeyFreed = false;
		int capeStyle = 0;
		int faceStyle = 0;
		int petStyle = 0;
		double wingSize = 0.65;
		double handSize = 0.75;
		double handDrop = 0.03;
		double shieldDrop = 0.15;
		int hitSound = 0;
		int killEffect = 0;
		double itemX = 0;
		double itemY = 0;
		double itemZ = 0;
		int hitColor = 0;
		int minimapZoom = 1;
		boolean evergreenKeyMoved = false;
		double shieldSide = 0.2;
		int auraStyle = 0;
		int wingStyle = 0;
		int hatStyle = 0;
		int haloStyle = 0;
		int trailStyle = 0;
		int hitStyle = 0;
		int hitboxColor = 0;
		int hitboxTargets = 1;
		double hitboxWidth = 2.5;
		/** Saved spots, listed per world or server. */
		Map<String, List<Waypoint>> waypoints = new HashMap<>();
	}

	private ZenConfig() {
	}

	public static void load() {
		if (Files.exists(FILE)) read(FILE);
	}

	private static void read(Path file) {
		try {
			Data loaded = GSON.fromJson(Files.readString(file), Data.class);
			if (loaded != null && loaded.features != null && loaded.positions != null) {
				if (loaded.boxStyles == null) loaded.boxStyles = new HashMap<>();
				if (loaded.binds == null) loaded.binds = new HashMap<>();
				if (loaded.roundness <= 0 || loaded.roundness > 2) loaded.roundness = 1.3;
				if (loaded.waypoints == null) loaded.waypoints = new HashMap<>();
				if (loaded.crosshairSize <= 0) loaded.crosshairSize = 1.0;
				if (loaded.hudScale <= 0) loaded.hudScale = 1.0;
				if (loaded.hitboxWidth <= 0) loaded.hitboxWidth = 2.5;
				if (loaded.hitboxSize <= 0) loaded.hitboxSize = 1.0;
				if (loaded.healthSize <= 0) loaded.healthSize = 1.0;
				// Coming from Zen, switch to black and white once; any later choice is kept.
				if (loaded.menuRevision < 2) {
					loaded.background = 10;
					loaded.theme = 9;
				}
				data = loaded;
			}
		} catch (IOException | RuntimeException e) {
			System.err.println("[Zen] Could not read config, using defaults: " + e);
		}
	}

	public static void save() {
		data.menuRevision = 2;
		try {
			Files.writeString(FILE, GSON.toJson(data));
		} catch (IOException e) {
			System.err.println("[Zen] Could not save config: " + e);
		}
	}

	public static boolean isOn(Feature feature) {
		if (feature.replaced()) return false;
		return data.features.getOrDefault(feature.name(), feature.onByDefault);
	}

	public static void toggle(Feature feature) {
		data.features.put(feature.name(), !isOn(feature));
		save();
	}

	public static void set(Feature feature, boolean on) {
		data.features.put(feature.name(), on);
	}

	/** The saved spots of one world or server. Call {@link #save()} after changing the list. */
	public static List<Waypoint> waypoints(String world) {
		return data.waypoints.computeIfAbsent(world, key -> new ArrayList<>());
	}

	public static int crosshairShape() {
		return Math.floorMod(data.crosshairShape, 4);
	}

	public static void setCrosshairShape(int value) {
		data.crosshairShape = value;
		save();
	}

	public static double crosshairSize() {
		return Math.clamp(data.crosshairSize, 0.6, 2.5);
	}

	public static void setCrosshairSize(double value) {
		data.crosshairSize = Math.clamp(value, 0.6, 2.5);
	}

	private static final long[] SKY_TICKS = {6000L, 12600L, 18000L, 23200L};

	public static int skyChoice() {
		return Math.floorMod(data.skyTime, SKY_TICKS.length);
	}

	/** The time of day shown while "Sky time" is on. */
	public static long skyTicks() {
		return SKY_TICKS[skyChoice()];
	}

	public static void setSkyChoice(int value) {
		data.skyTime = value;
		save();
	}

	public static double[] position(HudBox box) {
		double[] saved = data.positions.get(box.name());
		if (saved != null && saved.length == 2) return saved;
		return new double[]{box.defaultX, box.defaultY};
	}

	/** Not saved to disk until {@link #save()} is called, so dragging stays smooth. */
	public static void setPosition(HudBox box, double x, double y) {
		data.positions.put(box.name(), new double[]{x, y});
	}

	public static void resetPositions() {
		data.positions.clear();
		data.boxStyles.clear();
		save();
	}

	// ---- per box look

	public static final double MIN_SCALE = 0.6;
	public static final double MAX_SCALE = 1.8;

	private static final double[] PLAIN_STYLE = {1.0, -1.0, -1.0, -1.0, -1.0, 0.0, 1.0};

	private static double[] style(HudBox box) {
		double[] style = data.boxStyles.get(box.name());
		if (style == null || style.length != PLAIN_STYLE.length) {
			double[] fresh = PLAIN_STYLE.clone();
			// Looks saved by an older version are shorter.
			if (style != null) System.arraycopy(style, 0, fresh, 0, Math.min(style.length, fresh.length));
			style = fresh;
			data.boxStyles.put(box.name(), style);
		}
		return style;
	}

	public static double boxScale(HudBox box) {
		return Math.clamp(style(box)[0], MIN_SCALE, MAX_SCALE);
	}

	public static void setBoxScale(HudBox box, double value) {
		style(box)[0] = Math.clamp(value, MIN_SCALE, MAX_SCALE);
	}

	public static double boxOpacity(HudBox box) {
		double own = style(box)[1];
		return own < 0 ? hudOpacity() : Math.clamp(own, 0.0, 1.0);
	}

	public static void setBoxOpacity(HudBox box, double value) {
		style(box)[1] = Math.clamp(value, 0.0, 1.0);
	}

	public static double boxRoundness(HudBox box) {
		double own = style(box)[2];
		return own < 0 ? roundness() : Math.clamp(own, 0.0, 2.0);
	}

	public static void setBoxRoundness(HudBox box, double value) {
		style(box)[2] = Math.clamp(value, 0.0, 2.0);
	}

	/** The box's own choice: -1 follows the HUD, 0 to 2 a glass style, 3 no background. */
	public static int boxChoice(HudBox box) {
		return (int) Math.round(style(box)[3]);
	}

	/** Background styles as saved, in the order the menu lists them. 3 has always meant none. */
	public static final String[] STYLE_NAMES = {"Smoke", "Frost", "Tint", "Solid", "Outline", "None"};
	public static final int[] STYLE_CODES = {0, 1, 2, 4, 5, 3};

	/** Where a saved style sits in {@link #STYLE_NAMES}. */
	public static int styleIndex(int code) {
		for (int i = 0; i < STYLE_CODES.length; i++) {
			if (STYLE_CODES[i] == code) return i;
		}
		return 0;
	}

	/** Styles that are painted in the chosen background colour. */
	private static boolean coloured(int code) {
		return code == 2 || code == 4 || code == 5;
	}

	/** What is drawn: one of {@link #STYLE_CODES}. */
	public static int boxGlass(HudBox box) {
		int own = boxChoice(box);
		if (own >= 0) return Math.min(own, 5);
		return isOn(Feature.HUD_BACKGROUND) ? glassStyle() : 3;
	}

	public static void setBoxGlass(HudBox box, int value) {
		style(box)[3] = value;
	}

	/** The box's own tint colour, or -1 when it follows the HUD. */
	public static int boxColorChoice(HudBox box) {
		return (int) Math.round(style(box)[4]);
	}

	/** True when the box's colour is "whatever the accent is". */
	public static boolean boxColorIsAccent(HudBox box) {
		int own = boxColorChoice(box);
		return Math.floorMod(own < 0 ? panelColorIndex() : own, PANEL_COLORS.length) == 0;
	}

	public static int boxColor(HudBox box) {
		int own = boxColorChoice(box);
		int[] colors = panelColors();
		return colors[Math.floorMod(own < 0 ? panelColorIndex() : own, colors.length)];
	}

	/** Picking a colour also turns the box to a style that shows it. */
	public static void setBoxColor(HudBox box, int value) {
		if (!coloured(boxGlass(box))) style(box)[3] = 2;
		style(box)[4] = value;
		save();
	}

	public static final int[] TEXT_COLORS = {0xFFF1F3F8, 0, 0xFF5EEAA8, 0xFFFFD83D, 0xFFFF6B7A, 0xFFFF8FD0, 0xFF5CE1FF, 0xFF101010};

	/** The text colours to choose from; the second is your accent colour. */
	public static int[] textColors() {
		int[] colors = TEXT_COLORS.clone();
		colors[1] = Ui.accent();
		return colors;
	}

	public static int boxTextColor(HudBox box) {
		return Math.floorMod((int) Math.round(style(box)[5]), TEXT_COLORS.length);
	}

	public static void setBoxTextColor(HudBox box, int value) {
		style(box)[5] = value;
		save();
	}

	public static boolean boxLabel(HudBox box) {
		return style(box)[6] > 0.5;
	}

	public static void setBoxLabel(HudBox box, boolean value) {
		style(box)[6] = value ? 1.0 : 0.0;
		save();
	}

	/** Gives every box this one's background, text colour and size. */
	public static void copyBoxLook(HudBox from) {
		double[] look = style(from).clone();
		for (HudBox box : HudBox.values()) data.boxStyles.put(box.name(), look.clone());
		save();
	}

	/** Hands every box back to the HUD settings, so a change there shows everywhere. */
	public static void clearBoxLooks(int index) {
		for (HudBox box : HudBox.values()) {
			if (data.boxStyles.containsKey(box.name())) style(box)[index] = PLAIN_STYLE[index];
		}
		save();
	}

	/** True once you have dragged this box somewhere. */
	public static boolean moved(HudBox box) {
		return data.positions.containsKey(box.name());
	}

	public static void resetBox(HudBox box) {
		data.boxStyles.remove(box.name());
		data.positions.remove(box.name());
		save();
	}

	public static double roundness() {
		return Math.clamp(data.roundness, 0.0, 2.0);
	}

	public static void setRoundness(double value) {
		data.roundness = Math.clamp(value, 0.0, 2.0);
	}

	public static int glassStyle() {
		int code = data.glassStyle;
		return code == 1 || coloured(code) ? code : 0;
	}

	public static void setGlassStyle(int value) {
		data.glassStyle = value;
		save();
	}

	/** Menu background: 0 aurora, 1 sunset, 2 Minecraft's panorama, 3 one colour, 4 none, 5 nebula, 6 waves, 7 synthwave, 8 sakura, 9 scenery, 10 yin yang. */
	public static int background() {
		return Math.floorMod(data.background, 11);
	}

	public static int scene() {
		return Math.floorMod(data.scene, Scenery.NAMES.length);
	}

	public static void setScene(int value) {
		data.scene = value;
		data.background = 9;
		save();
	}

	public static boolean ownPictures() {
		return data.ownPictures;
	}

	public static void setOwnPictures(boolean value) {
		data.ownPictures = value;
		save();
	}

	public static void setBackground(int value) {
		data.background = value;
		save();
	}

	public static double hudOpacity() {
		return Math.clamp(data.hudOpacity, 0.0, 1.0);
	}

	public static void setHudOpacity(double value) {
		data.hudOpacity = Math.clamp(value, 0.0, 1.0);
	}

	/** Size of every HUD box at once, on top of each box's own size. */
	public static double hudScale() {
		return Math.clamp(data.hudScale, 0.6, 1.4);
	}

	public static void setHudScale(double value) {
		data.hudScale = Math.clamp(value, 0.6, 1.4);
	}

	/** An index into {@link Outlines#COLORS}; 1 is the accent colour. */
	public static int hitboxColor() {
		return Math.floorMod(data.hitboxColor, Outlines.COLORS.length);
	}

	public static void setHitboxColor(int value) {
		data.hitboxColor = value;
		save();
	}

	/** 0 players only, 1 players and mobs, 2 everything. */
	public static int hitboxTargets() {
		return Math.floorMod(data.hitboxTargets, 3);
	}

	public static void setHitboxTargets(int value) {
		data.hitboxTargets = value;
		save();
	}

	/** Thickness of the outline. The box itself is always the game's real one. */
	public static double hitboxWidth() {
		return Math.clamp(data.hitboxWidth, 1.0, 6.0);
	}

	public static void setHitboxWidth(double value) {
		data.hitboxWidth = Math.clamp(value, 1.0, 6.0);
	}

	public static double zoomStrength() {
		return Math.clamp(data.zoomStrength, 1.5, 12.0);
	}

	public static void setZoomStrength(double value) {
		data.zoomStrength = Math.clamp(value, 1.5, 12.0);
	}

	public static int theme() {
		return data.theme;
	}

	public static void setTheme(int theme) {
		data.theme = theme;
		save();
	}

	public static double previousGamma() {
		return data.previousGamma;
	}

	public static void setPreviousGamma(double gamma) {
		data.previousGamma = gamma;
		save();
	}

	// ---- menu and panel colours

	public static final int[] BACKGROUND_COLORS = {0xFF161616, 0xFF000000, 0xFF2A1854, 0xFF10372C, 0xFF3D1220, 0xFF0F3A57, 0xFF3A404D};

	public static int backgroundColorIndex() {
		return Math.floorMod(data.backgroundColor, BACKGROUND_COLORS.length);
	}

	public static void setBackgroundColor(int value) {
		data.backgroundColor = value;
		data.background = 3;
		save();
	}

	/** Colours for the "Tint" HUD panel. The first entry stands for the accent colour. */
	private static final int[] PANEL_COLORS = {0, 0xFF000000, 0xFF2448A8, 0xFF1F7A55, 0xFF9C2740, 0xFF5B33B0, 0xFFDDE6F5,
			0xFFE0782A, 0xFFD9B62C, 0xFFE0559B, 0xFF1D97A8, 0xFF3A3F4C};

	public static int panelColorIndex() {
		return Math.floorMod(data.panelColor, PANEL_COLORS.length);
	}

	public static int[] panelColors() {
		int[] colors = PANEL_COLORS.clone();
		colors[0] = Ui.accent();
		return colors;
	}

	public static void setPanelColor(int value) {
		data.panelColor = value;
		if (!coloured(data.glassStyle)) data.glassStyle = 2;
		set(Feature.HUD_BACKGROUND, true);
		save();
	}

	// ---- the menu window itself

	/** Colours the mod menu can be painted in. */
	public static final int[] MENU_COLORS = {0xFF101010, 0xFF000000, 0xFF101830, 0xFF1C1230, 0xFF0E2420, 0xFF2A1018, 0xFF24262E};

	public static int menuColorIndex() {
		return Math.floorMod(data.menuColor, MENU_COLORS.length);
	}

	public static void setMenuColor(int value) {
		data.menuColor = value;
		save();
	}

	/** How solid the mod menu is. */
	public static double menuOpacity() {
		return Math.clamp(data.menuOpacity, 0.4, 1.0);
	}

	public static void setMenuOpacity(double value) {
		data.menuOpacity = Math.clamp(value, 0.4, 1.0);
	}

	public static double uiVolume() {
		return Math.clamp(data.uiVolume, 0.0, 1.0);
	}

	public static void setUiVolume(double value) {
		data.uiVolume = Math.clamp(value, 0.0, 1.0);
	}

	public static boolean editorLeft() {
		return data.editorLeft;
	}

	public static void setEditorLeft(boolean left) {
		data.editorLeft = left;
		save();
	}

	/** 0 the Zen logo, 1 the Minecraft logo. */
	public static int menuLogo() {
		return Math.floorMod(data.menuLogo, 2);
	}

	public static void setMenuLogo(int value) {
		data.menuLogo = value;
		save();
	}

	/** Which of {@link Ui#FONT_NAMES} the menu and HUD are written in. */
	public static int font() {
		return Math.floorMod(data.font, Ui.FONT_NAMES.length);
	}

	public static void setFont(int value) {
		data.font = value;
		save();
	}

	// ---- hitboxes, zoom, freelook, blur, health bars

	/** How large the outline is drawn. Where hits land never changes. */
	public static double hitboxSize() {
		return Math.clamp(data.hitboxSize, 1.0, 1.5);
	}

	public static void setHitboxSize(double value) {
		data.hitboxSize = Math.clamp(value, 1.0, 1.5);
	}

	public static int zoomSpeed() {
		return Math.floorMod(data.zoomSpeed, 4);
	}

	public static void setZoomSpeed(int value) {
		data.zoomSpeed = value;
		save();
	}

	public static boolean zoomToggle() {
		return data.zoomToggle;
	}

	public static void setZoomToggle(boolean value) {
		data.zoomToggle = value;
		save();
	}

	public static boolean zoomSteady() {
		return data.zoomSteady;
	}

	public static void setZoomSteady(boolean value) {
		data.zoomSteady = value;
		save();
	}

	public static boolean zoomCinematic() {
		return data.zoomCinematic;
	}

	public static void setZoomCinematic(boolean value) {
		data.zoomCinematic = value;
		save();
	}

	public static boolean freelookToggle() {
		return data.freelookToggle;
	}

	public static void setFreelookToggle(boolean value) {
		data.freelookToggle = value;
		save();
	}

	/** 0 behind, 1 in front, 2 first person. */
	public static int freelookCamera() {
		return Math.floorMod(data.freelookCamera, 3);
	}

	public static void setFreelookCamera(int value) {
		data.freelookCamera = value;
		save();
	}

	/** 0 follows the camera, 1 leaves trails. */
	public static int blurStyle() {
		return Math.floorMod(data.blurStyle, 2);
	}

	public static void setBlurStyle(int value) {
		data.blurStyle = value;
		save();
	}

	public static int skyStyle() {
		return Math.floorMod(data.skyStyle, CustomSky.NAMES.length);
	}

	public static void setSkyStyle(int value) {
		data.skyStyle = value;
		save();
	}

	public static int blurStrength() {
		return Math.floorMod(data.blurStrength, 4);
	}

	public static void setBlurStrength(int value) {
		data.blurStrength = value;
		save();
	}

	/** 0 bar, 1 hearts, 2 number. */
	public static int healthStyle() {
		return Math.floorMod(data.healthLook, 3);
	}

	public static void setHealthStyle(int value) {
		data.healthLook = value;
		save();
	}

	public static boolean healthName() {
		return data.healthName;
	}

	public static void setHealthName(boolean value) {
		data.healthName = value;
		save();
	}

	// ---- loot beams

	public static boolean lootGoodOnly() {
		return data.lootGoodOnly;
	}

	public static void setLootGoodOnly(boolean value) {
		data.lootGoodOnly = value;
		save();
	}

	public static boolean lootAccent() {
		return data.lootAccent;
	}

	public static void setLootAccent(boolean value) {
		data.lootAccent = value;
		save();
	}

	public static boolean lootNames() {
		return data.lootNames;
	}

	public static void setLootNames(boolean value) {
		data.lootNames = value;
		save();
	}

	public static double lootHeight() {
		return Math.clamp(data.lootHeight, 0.8, 4.0);
	}

	public static void setLootHeight(double value) {
		data.lootHeight = Math.clamp(value, 0.8, 4.0);
		save();
	}

	// ---- keys for modules

	/** The key that switches this module, or -1. */
	public static int bind(Feature feature) {
		return data.binds.getOrDefault(feature.name(), -1);
	}

	public static void setBind(Feature feature, int key) {
		if (key < 0) data.binds.remove(feature.name());
		else data.binds.put(feature.name(), key);
		save();
	}

	// ---- how the bigger HUD pieces look

	/** 0 a column, 1 a row. */
	public static int armorLayout() {
		return Math.floorMod(data.armorLayout, 2);
	}

	public static void setArmorLayout(int value) {
		data.armorLayout = value;
		save();
	}

	/** 0 uses left, 1 percent. */
	public static int armorValue() {
		return Math.floorMod(data.armorValue, 2);
	}

	public static void setArmorValue(int value) {
		data.armorValue = value;
		save();
	}

	public static boolean potionBars() {
		return data.potionBars;
	}

	public static void setPotionBars(boolean value) {
		data.potionBars = value;
		save();
	}

	public static boolean keyMouse() {
		return data.keyMouse;
	}

	public static void setKeyMouse(boolean value) {
		data.keyMouse = value;
		save();
	}

	public static boolean keySpace() {
		return data.keySpace;
	}

	public static void setKeySpace(boolean value) {
		data.keySpace = value;
		save();
	}

	/** 0 players only, 1 players and mobs. */
	public static int healthTargets() {
		return Math.floorMod(data.healthTargets, 2);
	}

	public static void setHealthTargets(int value) {
		data.healthTargets = value;
		save();
	}

	public static boolean healthOnlyHurt() {
		return data.healthOnlyHurt;
	}

	public static void setHealthOnlyHurt(boolean value) {
		data.healthOnlyHurt = value;
		save();
	}

	public static double healthSize() {
		return Math.clamp(data.healthSize, 0.6, 1.6);
	}

	public static void setHealthSize(double value) {
		data.healthSize = Math.clamp(value, 0.6, 1.6);
	}

	// ---- cosmetics

	public static int capeStyle() {
		return Math.floorMod(data.capeStyle, Cosmetics.CAPES.length);
	}

	public static void setCapeStyle(int value) {
		data.capeStyle = value;
		save();
	}

	public static int wingStyle() {
		return Math.floorMod(data.wingStyle, Cosmetics.WINGS.length);
	}

	public static void setWingStyle(int value) {
		data.wingStyle = value;
		save();
	}

	public static int hatStyle() {
		return Math.floorMod(data.hatStyle, Cosmetics.HATS.length);
	}

	public static void setHatStyle(int value) {
		data.hatStyle = value;
		save();
	}

	public static int haloStyle() {
		return Math.floorMod(data.haloStyle, Cosmetics.HALOS.length);
	}

	public static void setHaloStyle(int value) {
		data.haloStyle = value;
		save();
	}

	public static int trailStyle() {
		return Math.floorMod(data.trailStyle, Cosmetics.TRAILS.length);
	}

	public static void setTrailStyle(int value) {
		data.trailStyle = value;
		save();
	}

	public static int hitStyle() {
		return Math.floorMod(data.hitStyle, Cosmetics.HITS.length);
	}

	public static void setHitStyle(int value) {
		data.hitStyle = value;
		save();
	}

	public static int faceStyle() {
		return Math.floorMod(data.faceStyle, Cosmetics.FACES.length);
	}

	public static void setFaceStyle(int value) {
		data.faceStyle = value;
		save();
	}

	public static double shieldSide() {
		return Math.clamp(data.shieldSide, 0.05, 0.4);
	}

	public static void setShieldSide(double value) {
		data.shieldSide = Math.clamp(value, 0.05, 0.4);
	}

	public static int auraStyle() {
		return Math.floorMod(data.auraStyle, Cosmetics.AURAS.length);
	}

	public static void setAuraStyle(int value) {
		data.auraStyle = value;
		save();
	}

	public static int petStyle() {
		return Math.floorMod(data.petStyle, Cosmetics.PETS.length);
	}

	public static void setPetStyle(int value) {
		data.petStyle = value;
		save();
	}

	public static double wingSize() {
		return Math.clamp(data.wingSize, 0.4, 1.2);
	}

	public static void setWingSize(double value) {
		data.wingSize = value;
	}

	public static double handSize() {
		return Math.clamp(data.handSize, 0.3, 1.0);
	}

	public static void setHandSize(double value) {
		data.handSize = value;
	}

	public static double handDrop() {
		return Math.clamp(data.handDrop, 0.0, 0.3);
	}

	public static void setHandDrop(double value) {
		data.handDrop = value;
	}

	public static double shieldDrop() {
		return Math.clamp(data.shieldDrop, 0.05, 0.35);
	}

	public static void setShieldDrop(double value) {
		data.shieldDrop = value;
	}

	public static int killEffect() {
		return Math.floorMod(data.killEffect, Combat.KILL_EFFECTS.length);
	}

	public static void setKillEffect(int value) {
		data.killEffect = value;
		save();
	}

	public static double itemX() {
		return Math.clamp(data.itemX, -0.5, 0.5);
	}

	public static void setItemX(double value) {
		data.itemX = value;
	}

	public static double itemY() {
		return Math.clamp(data.itemY, -0.5, 0.5);
	}

	public static void setItemY(double value) {
		data.itemY = value;
	}

	public static double itemZ() {
		return Math.clamp(data.itemZ, -0.5, 0.5);
	}

	public static void setItemZ(double value) {
		data.itemZ = value;
	}

	public static int hitSound() {
		return Math.floorMod(data.hitSound, Combat.SOUNDS.length);
	}

	public static void setHitSound(int value) {
		data.hitSound = value;
		save();
	}

	public static int hitColor() {
		return Math.floorMod(data.hitColor, Combat.HIT_COLORS.length);
	}

	public static void setHitColor(int value) {
		data.hitColor = value;
		save();
	}

	public static int minimapZoom() {
		return Math.floorMod(data.minimapZoom, 3);
	}

	public static void setMinimapZoom(int value) {
		data.minimapZoom = value;
		save();
	}

	public static boolean evergreenKeyMoved() {
		return data.evergreenKeyMoved;
	}

	public static void setEvergreenKeyMoved() {
		data.evergreenKeyMoved = true;
		save();
	}

	// ---- your own saved setups

	private static Path setup(int slot) {
		return FILE.resolveSibling("zen-setup-" + (slot + 1) + ".json");
	}

	/** Everything you have chosen, without your waypoints. */
	public static boolean saveSetup(int slot) {
		try {
			com.google.gson.JsonObject copy = GSON.toJsonTree(data).getAsJsonObject();
			copy.remove("waypoints");
			Files.writeString(setup(slot), GSON.toJson(copy));
			return true;
		} catch (IOException e) {
			System.err.println("[Zen] Could not save setup: " + e);
			return false;
		}
	}

	/** False when nothing was saved in this slot. */
	public static boolean loadSetup(int slot) {
		if (!Files.exists(setup(slot))) return false;
		Data current = data;
		read(setup(slot));
		if (data == current) return false;
		data.waypoints = current.waypoints;
		data.lastServer = current.lastServer;
		data.lastServerName = current.lastServerName;
		data.lastWorld = current.lastWorld;
		data.lastWorldName = current.lastWorldName;
		save();
		return true;
	}

	public static boolean cosmeticaKeyFreed() {
		return data.cosmeticaKeyFreed;
	}

	public static void setCosmeticaKeyFreed() {
		data.cosmeticaKeyFreed = true;
		save();
	}

	// ---- jump back in

	public static String lastServer() {
		return data.lastServer;
	}

	public static String lastServerName() {
		return data.lastServerName;
	}

	public static String lastWorld() {
		return data.lastWorld;
	}

	public static String lastWorldName() {
		return data.lastWorldName;
	}

	public static void rememberServer(String name, String address) {
		data.lastServer = address;
		data.lastServerName = name;
		data.lastWorld = null;
		data.lastWorldName = null;
		save();
	}

	public static void rememberWorld(String folder, String name) {
		data.lastWorld = folder;
		data.lastWorldName = name;
		data.lastServer = null;
		data.lastServerName = null;
		save();
	}

	public static void forgetLast() {
		data.lastWorld = null;
		data.lastWorldName = null;
		data.lastServer = null;
		data.lastServerName = null;
		save();
	}
}
