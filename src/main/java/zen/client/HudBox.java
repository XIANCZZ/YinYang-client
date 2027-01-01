package zen.client;

/**
 * A draggable part of the HUD, each with its own place and look. Positions are fractions of the
 * free screen space. The text lines start stacked in a column and come away when dragged.
 */
public enum HudBox {
	// The first column of text, at the top left.
	FPS("FPS", Feature.FPS, 0),
	PING("Ping", Feature.PING, 0),
	CPS("CPS", Feature.CPS, 0),
	COORDS("Coords", Feature.COORDS, 0),
	REACH("Reach", Feature.REACH, 0),
	BLOCKS("Block counter", Feature.BLOCK_COUNT, 0),
	SATURATION("Saturation", Feature.SATURATION, 0),
	ROTATION("Rotation", Feature.ROTATION, 0),
	FALL("Fall distance", Feature.FALL, 0),
	HEIGHT("Build limit", Feature.HEIGHT_LIMIT, 0),
	// The second column, half way down.
	CLOCK("Clock", Feature.CLOCK, 1),
	DAY("Day counter", Feature.DAY, 1),
	BIOME("Biome", Feature.BIOME, 1),
	SPEED("Speed", Feature.SPEED, 1),
	SERVER("Server IP", Feature.SERVER, 1),
	DATE("Date", Feature.DATE, 1),
	PLAYERS("Players online", Feature.PLAYERS, 1),
	DEATHS("Deaths", Feature.DEATHS, 1),
	TRAVELLED("Distance", Feature.TRAVELLED, 1),
	DEATH("Death point", Feature.DEATH, 1),
	SESSION("Session timer", Feature.SESSION, 1),
	LIGHT("Light level", Feature.LIGHT, 1),
	NETHER("Portal coords", Feature.NETHER, 1),
	MEMORY("Memory", Feature.MEMORY, 1),
	TPS("Server TPS", Feature.TPS, 1),
	LAG("Lag warning", Feature.LAG_WARNING, 1),
	LOOKING("Looking at", Feature.LOOKING_AT, 1),
	ENTITIES("Entity count", Feature.ENTITIES, 1),
	BORDER("World border", Feature.BORDER, 1),

	SPRINT("Sprint status", Feature.SPRINT_STATUS, 0.0, 0.93, 104, 13),
	POTIONS("Potions", Feature.POTIONS, 1.0, 0.45, 110, 60),
	GRAPH("FPS graph", Feature.FPS_GRAPH, 0.5, 0.17, 96, 40),
	COMPASS("Compass", Feature.COMPASS, 0.5, 0.0, 160, 30),
	KEYSTROKES("Keystrokes", Feature.KEYSTROKES, 1.0, 0.0, 64, 80),
	ARMOR("Armor", Feature.ARMOR, 1.0, 1.0, 50, 96),
	ITEMS("Item counts", Feature.ITEM_COUNTS, 0.86, 1.0, 68, 76),
	INVENTORY("Inventory", Feature.INVENTORY, 0.5, 0.76, 160, 58),
	PICKUPS("Pickup log", Feature.PICKUPS, 0.0, 0.74, 100, 54),
	MINIMAP("Minimap", Feature.MINIMAP, 0.78, 0.0, 70, 70),
	TARGET("Target panel", Feature.TARGET_HUD, 0.5, 0.64, 128, 46);

	public final String label;
	public final Feature feature;
	/** Which text column it starts in, or -1 for a box of its own. */
	public final int stack;
	public final double defaultX;
	public final double defaultY;
	public final int width;
	public final int height;

	/** Where it was last drawn, in screen pixels: left, top, width and height. */
	private final double[] drawn = new double[4];
	private long drawnAt;

	HudBox(String label, Feature feature, int stack) {
		this(label, feature, stack, 0.0, stack == 0 ? 0.0 : 0.5, 76, 13);
	}

	HudBox(String label, Feature feature, double defaultX, double defaultY, int width, int height) {
		this(label, feature, -1, defaultX, defaultY, width, height);
	}

	HudBox(String label, Feature feature, int stack, double defaultX, double defaultY, int width, int height) {
		this.label = label;
		this.feature = feature;
		this.stack = stack;
		this.defaultX = defaultX;
		this.defaultY = defaultY;
		this.width = width;
		this.height = height;
	}

	/** True for the one line "label and value" boxes. */
	public boolean isText() {
		return stack >= 0 || this == SPRINT;
	}

	/** The box that draws this module, or null when it has none of its own. */
	public static HudBox of(Feature feature) {
		if (feature == Feature.POTION_COUNT) return ITEMS;
		for (HudBox box : values()) {
			if (box.feature == feature) return box;
		}
		return null;
	}

	/** True while something it shows is switched on. */
	public boolean enabled() {
		return ZenConfig.isOn(feature) || (this == ITEMS && ZenConfig.isOn(Feature.POTION_COUNT));
	}

	/** True when EvergreenHUD draws what this box would hold. */
	public boolean replaced() {
		return feature.replaced();
	}

	public static final int MARGIN = 3;
	/** Boxes are drawn a bit under full size so they leave the screen clear. */
	private static final double COMPACT = 0.85;

	/** Your size setting, shrunk a little on very small screens so the boxes do not pile up. */
	public double scale() {
		double screen = net.minecraft.client.MinecraftClient.getInstance().getWindow().getScaledHeight();
		double fit = Math.clamp(screen / 240.0, 0.73, 1.0);
		return ZenConfig.boxScale(this) * ZenConfig.hudScale() * fit * COMPACT;
	}

	/**
	 * Where the left edge of a box of this width goes, in screen pixels. It stays against the side
	 * it is nearest to, whatever its width.
	 */
	public double placeX(int screenWidth, double boxWidth) {
		return MARGIN + ZenConfig.position(this)[0] * Math.max(0, screenWidth - boxWidth - 2 * MARGIN);
	}

	public double placeY(int screenHeight, double boxHeight) {
		return MARGIN + ZenConfig.position(this)[1] * Math.max(0, screenHeight - boxHeight - 2 * MARGIN);
	}

	/** Remembers where it was drawn, for the HUD editor. Screen pixels. */
	public void drawnAt(double x, double y, double w, double h) {
		drawn[0] = x;
		drawn[1] = y;
		drawn[2] = w;
		drawn[3] = h;
		drawnAt = System.currentTimeMillis();
	}

	/** True when it was on screen a moment ago. */
	public boolean shownNow() {
		return System.currentTimeMillis() - drawnAt < 300;
	}

	/** Its place on screen now; a box with nothing to show gets its usual size. */
	public double[] bounds(int screenWidth, int screenHeight) {
		if (shownNow()) return drawn.clone();
		double w = width * scale();
		double h = height * scale();
		return new double[]{placeX(screenWidth, w), placeY(screenHeight, h), w, h};
	}

	/** Puts the top left corner of a box this big at this point of the screen. */
	public void moveTo(double x, double y, double boxWidth, double boxHeight, int screenWidth, int screenHeight) {
		double fx = (x - MARGIN) / Math.max(1, screenWidth - boxWidth - 2 * MARGIN);
		double fy = (y - MARGIN) / Math.max(1, screenHeight - boxHeight - 2 * MARGIN);
		ZenConfig.setPosition(this, Math.clamp(fx, 0.0, 1.0), Math.clamp(fy, 0.0, 1.0));
	}
}
