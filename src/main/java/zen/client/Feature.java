package zen.client;

public enum Feature {
	MINIMAP(Category.HUD, "Minimap", false, "Land around you, seen from above. Never shows players"),
	FPS(Category.HUD, "FPS", true, "Frames per second, colored by speed"),
	FPS_GRAPH(Category.HUD, "FPS graph", false, "Live graph of your frame rate"),
	COORDS(Category.HUD, "Coords", true, "Your position and facing"),
	PING(Category.HUD, "Ping", true, "Delay to the server, colored"),
	INVENTORY(Category.HUD, "Inventory", false, "Your backpack, always on screen"),
	PICKUPS(Category.HUD, "Pickup log", true, "Shows items as you collect them"),
	KEYSTROKES(Category.HUD, "Keystrokes", true, "Shows the keys you press"),
	CPS(Category.HUD, "CPS", true, "Clicks per second"),
	SPRINT_STATUS(Category.HUD, "Sprint status", true, "Says when you are sprinting or sneaking"),
	CLOCK(Category.INFO, "Clock", false, "Real world time"),
	DAY(Category.INFO, "Day counter", false, "In game day number"),
	BIOME(Category.INFO, "Biome", false, "Biome you are standing in"),
	SPEED(Category.INFO, "Speed", false, "Blocks per second"),
	SERVER(Category.INFO, "Server IP", false, "Current server address"),
	MEMORY(Category.INFO, "Memory", false, "RAM used by the game"),
	DEATH(Category.INFO, "Death point", false, "Where you last died"),
	SESSION(Category.INFO, "Session timer", false, "How long you have been playing"),
	LIGHT(Category.INFO, "Light level", false, "Light where you stand"),
	NETHER(Category.INFO, "Portal coords", false, "Matching Nether or Overworld spot"),
	ROTATION(Category.INFO, "Rotation", false, "Yaw and pitch you are facing"),
	FALL(Category.INFO, "Fall distance", false, "Blocks you have fallen"),
	NAME_ALERT(Category.QOL, "Name alert", true, "Pings when chat says your name"),
	SHULKER_PEEK(Category.QOL, "Shulker peek", true, "Hover a shulker box to see inside"),
	WAYPOINTS(Category.QOL, "Waypoints", true, "Save spots and see them on screen"),
	CHAT_TIME(Category.QOL, "Chat time", false, "Time stamp on every chat line"),
	CHAT_STACK(Category.QOL, "Stack chat", true, "Repeated messages become one line"),
	RECONNECT(Category.QOL, "Reconnect", true, "Rejoin button after a disconnect"),
	ZOOM(Category.QOL, "Zoom", true, "Zoom in smoothly, like a spyglass"),
	SCROLL_ZOOM(Category.QOL, "Scroll zoom", true, "Scroll while zooming to adjust"),
	FULLBRIGHT(Category.QOL, "Fullbright", false, "See clearly in the dark"),
	TOGGLE_SPRINT(Category.QOL, "Toggle sprint", false, "Keep sprinting without holding the key"),
	TOGGLE_SNEAK(Category.QOL, "Toggle sneak", false, "Keep sneaking without holding the key"),
	FREELOOK(Category.QOL, "Freelook", true, "Look around without turning"),
	SMALL_HANDS(Category.VISUAL, "Small hands", false, "Smaller, lower hands and items"),
	LOW_SHIELD(Category.VISUAL, "Low shield", false, "Your shield covers less of the screen"),
	LOOT_BEAMS(Category.VISUAL, "Loot beams", true, "Light and a name over dropped items"),
	HIT_COLOR(Category.VISUAL, "Hit colour", false, "Your own colour when something is hurt"),
	UI_SOUNDS(Category.VISUAL, "Interface sounds", true, "Soft clicks in menus and the HUD editor"),
	LIQUID_GLASS(Category.VISUAL, "Liquid glass", true, "Real blur and bending behind panels"),
	MAIN_MENU(Category.VISUAL, "YinYang main menu", true, "Custom title screen"),
	LOW_FIRE(Category.VISUAL, "Low fire", false, "Lowers the fire overlay"),
	NO_HURT_CAM(Category.VISUAL, "No hurt shake", false, "No camera tilt when hit"),
	CLEAR_WEATHER(Category.VISUAL, "Clear weather", false, "Hides rain and snow"),
	ALWAYS_DAY(Category.VISUAL, "Sky time", false, "Pick the time of day, only you see it"),
	CROSSHAIR(Category.VISUAL, "Crosshair", false, "Custom shape, turns red on a target"),
	MOTION_BLUR(Category.VISUAL, "Motion blur", false, "Soft blur when the camera moves"),
	CHUNK_BORDERS(Category.VISUAL, "Chunk borders", false, "Lines where chunks meet"),
	HUD_BACKGROUND(Category.VISUAL, "HUD panels", true, "Rounded panels behind the HUD"),
	RAINBOW(Category.VISUAL, "Rainbow accent", false, "Cycles the accent color"),
	COMPASS(Category.VISUAL, "Compass", false, "Heading strip at the top"),
	BLOCK_OUTLINE(Category.VISUAL, "Block outline", false, "Outline in your accent color"),
	HIDE_SCOREBOARD(Category.VISUAL, "Hide scoreboard", false, "Removes the sidebar scoreboard"),
	HIDE_BOSSBAR(Category.VISUAL, "Hide boss bars", false, "Removes boss health bars"),
	ARMOR(Category.PVP, "Armor", true, "Durability of gear you wear"),
	POTIONS(Category.PVP, "Potions", true, "Time left on effects"),
	ITEM_COUNTS(Category.PVP, "Item counts", true, "Totems, gapples, pearls, arrows"),
	SATURATION(Category.PVP, "Saturation", false, "Hidden hunger value"),
	LOW_ARMOR(Category.PVP, "Armor warning", true, "Alert below 10% durability"),
	HEALTH_BARS(Category.PVP, "Health bars", true, "Health over mobs and players in sight"),
	POTION_COUNT(Category.PVP, "Potion counter", true, "Potions you carry, counted by type"),
	REACH(Category.PVP, "Reach", true, "Distance to the target you aim at"),
	COMBO(Category.PVP, "Combo", true, "Counts hits in a row"),
	LOW_HEALTH(Category.PVP, "Health glow", true, "Red screen edges when nearly dead"),
	ATTACK_COOLDOWN(Category.PVP, "Attack meter", false, "Bar under the crosshair until your hit is full"),
	ITEM_COOLDOWN(Category.PVP, "Cooldown timer", true, "Recharge of the held pearl or shield"),
	HIT_MARKER(Category.PVP, "Hit marker", false, "Small cross when your hit lands"),
	TNT_TIMER(Category.PVP, "TNT timer", true, "Seconds left over lit TNT"),
	CRYSTAL_OPTIMIZER(Category.PVP, "Crystal optimizer", false, "Removes a crystal as you hit it. Some servers ban this"),
	ANCHOR_OPTIMIZER(Category.PVP, "Anchor optimizer", false, "Clears an anchor as you set it off. Some servers ban this"),
	MACE_SMASH(Category.PVP, "Mace smash", false, "Extra damage your fall adds to a mace hit"),
	PEARL_TRACKER(Category.PVP, "Pearl tracker", false, "Pearl cooldown and a marker on your thrown pearl"),
	SHIELD_STATUS(Category.PVP, "Shield status", false, "Your shield, and when your target's is up"),
	SHIELD_BREAK(Category.PVP, "Shield break alert", false, "Says when a shield is knocked down"),
	CUSTOM_SKY(Category.VISUAL, "Custom sky", false, "Galaxy, aurora and more in the Overworld"),
	EMOTES(Category.QOL, "Emotes", true, "Emote wheel on a key. Only you see them"),
	NAME_TAG(Category.VISUAL, "Own name tag", true, "Your name over your head in third person"),
	NAME_BADGE(Category.VISUAL, "Name logo", true, "The YinYang logo beside your name, only you see it"),
	AUTO_GG(Category.QOL, "Auto GG", false, "Says gg when a match ends"),
	TOTEM_WARNING(Category.PVP, "Totem warning", false, "Alert when a carried totem is not in hand"),
	DATE(Category.INFO, "Date", false, "Today's date"),
	DEATHS(Category.INFO, "Deaths", false, "Times you died this session"),
	TRAVELLED(Category.INFO, "Distance", false, "Blocks travelled this session"),
	BLOCK_COUNT(Category.PVP, "Block counter", false, "Blocks of the kind you are holding"),
	PLAYERS(Category.INFO, "Players online", false, "How many are on the server"),
	CAPE(Category.COSMETIC, "Cape", false, "Only you see it, in third person"),
	WINGS(Category.COSMETIC, "Wings", false, "Flapping wings, only you see them"),
	HALO(Category.COSMETIC, "Halo", false, "A glowing ring over your head"),
	HAT(Category.COSMETIC, "Hat", false, "Hats, ears, horns and more"),
	TRAIL(Category.COSMETIC, "Trail", false, "Particles behind you when you move"),
	FACE(Category.COSMETIC, "Face", false, "Glasses and masks"),
	PET(Category.COSMETIC, "Pet", false, "A small buddy beside you"),
	HIT_EFFECT(Category.COSMETIC, "Hit particles", false, "Extra particles when your hit lands"),
	DAMAGE_NUMBERS(Category.PVP, "Damage numbers", true, "Shows how much your hits took"),
	HIT_SOUND(Category.PVP, "Hit sound", false, "A sound when your hit lands"),
	TOTEM_POPS(Category.PVP, "Totem pops", true, "Counts the totems each player used"),
	EFFECT_WARNING(Category.PVP, "Effect warning", true, "Tells you when an effect is running out"),
	FIGHT_RECAP(Category.PVP, "Fight recap", true, "Hits and damage in chat after a fight, only you see it"),
	HEIGHT_LIMIT(Category.PVP, "Build limit", false, "Blocks left when you are near the top of the world"),
	COPY_COORDS(Category.QOL, "Copy coords", true, "A key that copies your position"),
	COORD_GUARD(Category.QOL, "Coords guard", false, "Holds a message that gives away where you are"),
	NO_BREAK_PARTICLES(Category.VISUAL, "No break particles", false, "Hides the bits when a block breaks"),
	ITEM_POSITION(Category.VISUAL, "Held item position", false, "Move what is in your hands around the screen"),
	TPS(Category.INFO, "Server TPS", false, "How fast the server is ticking, worked out on your side"),
	LAG_WARNING(Category.INFO, "Lag warning", true, "Says when the server has stopped answering"),
	LOOKING_AT(Category.INFO, "Looking at", false, "Name of the block under your crosshair"),
	ENTITIES(Category.INFO, "Entity count", false, "Entities your game has loaded"),
	BORDER(Category.INFO, "World border", false, "Blocks left when the border is close"),
	KILL_EFFECT(Category.PVP, "Kill effect", false, "A burst when what you hit dies, only you see it"),
	MENU_FPS(Category.QOL, "Calm menus", false, "60 FPS on menus outside a world, so your computer stays cool"),
	BACKGROUND_FPS(Category.QOL, "Rest when away", false, "30 FPS while you are in another window"),
	FAR_CLUTTER(Category.VISUAL, "Hide far clutter", false, "Stops drawing items, orbs and frames far away"),
	PARTICLE_LIMIT(Category.VISUAL, "Particle limit", false, "Caps how many new particles start at once"),
	NO_VIEW_BOB(Category.VISUAL, "No view bob", false, "Keeps the camera still while you walk"),
	NO_PUMPKIN(Category.VISUAL, "No pumpkin blur", false, "Clears the view while wearing a pumpkin"),
	SIDE_SHIELD(Category.VISUAL, "Side shield", false, "Moves your shield out toward the edge"),
	ITEM_PHYSICS(Category.VISUAL, "Item physics", false, "Dropped items lie flat instead of spinning"),
	NO_TOTEM_ANIMATION(Category.PVP, "No totem flash", false, "Skips the big totem that covers your view"),
	AURA(Category.COSMETIC, "Aura", false, "Lights that circle around you"),
	HITBOXES(Category.HITBOX, "Hitboxes", false, "Outlines around players and mobs"),
	HITBOX_EYE(Category.HITBOX, "Red eye line", true, "The line at eye height"),
	HITBOX_LOOK(Category.HITBOX, "Blue look ray", true, "Where each one is looking"),
	HITBOX_TARGET(Category.HITBOX, "Reach colours", true, "Orange in reach, red when aimed at"),
	HITBOX_HURT(Category.HITBOX, "Hit flash", true, "Purple for a moment after damage");

	public enum Category {
		HUD("HUD"), INFO("Info"), QOL("QoL"), VISUAL("Visuals"), PVP("PvP"), COSMETIC("Cosmetics"), HITBOX("Hitbox");

		public final String label;

		Category(String label) {
			this.label = label;
		}
	}

	/** Zen's versions of these step aside when EvergreenHUD is installed. */
	private static final java.util.Set<String> EVERGREEN = java.util.Set.of(
			"FPS", "COORDS", "PING", "INVENTORY", "KEYSTROKES", "CPS", "CLOCK", "DAY", "BIOME", "SPEED", "SERVER",
			"MEMORY", "SESSION", "ROTATION", "ARMOR", "POTIONS", "ITEM_COUNTS", "POTION_COUNT", "SATURATION",
			"REACH", "COMBO", "COMPASS");

	static boolean evergreen() {
		return Boolean.getBoolean("zen.pretendEvergreen")
				|| net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("evergreenhud");
	}

	/** True when another installed mod is drawing this instead of Zen. */
	public boolean replaced() {
		return EVERGREEN.contains(name()) && evergreen();
	}

	public final Category category;
	public final String label;
	public final boolean onByDefault;
	public final String description;

	Feature(Category category, String label, boolean onByDefault, String description) {
		this.category = category;
		this.label = label;
		this.onByDefault = onByDefault;
		this.description = description;
	}
}
