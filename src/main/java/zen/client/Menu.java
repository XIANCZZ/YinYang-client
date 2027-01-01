package zen.client;

import java.util.List;

import static zen.client.Feature.*;

/** Where each module lives in the menu: a few sections, each split into named groups. */
final class Menu {
	record Group(String title, List<Feature> features) {
	}

	/** A section with no groups has a page of its own. */
	record Section(String label, String icon, String about, List<Group> groups) {
	}

	static final List<Section> SECTIONS = List.of(
			new Section("HUD", "hud", "What is on your screen", List.of(
					new Group("Basics", List.of(FPS, PING, CPS, COORDS, KEYSTROKES, COMPASS, MINIMAP, FPS_GRAPH)),
					new Group("Gear and items", List.of(ARMOR, POTIONS, ITEM_COUNTS, POTION_COUNT, INVENTORY, PICKUPS)),
					new Group("Information", List.of(CLOCK, DATE, DAY, BIOME, LIGHT, SPEED, ROTATION, FALL, NETHER, DEATH,
							DEATHS, TRAVELLED, SESSION, SERVER, PLAYERS, MEMORY,
							TPS, LAG_WARNING, LOOKING_AT, ENTITIES, BORDER)))),
			new Section("PvP", "pvp", "Help in a fight", List.of(
					new Group("Fighting", List.of(HEALTH_BARS, HITBOXES, DAMAGE_NUMBERS, REACH, COMBO, HIT_SOUND, HIT_MARKER,
							ATTACK_COOLDOWN, ITEM_COOLDOWN, TNT_TIMER,
							TARGET_HUD, FIGHT_RECAP, KILL_EFFECT, NO_TOTEM_ANIMATION)),
					new Group("Warnings", List.of(LOW_ARMOR, LOW_HEALTH, TOTEM_WARNING, TOTEM_POPS, EFFECT_WARNING,
							BLOCK_COUNT, SATURATION, HEIGHT_LIMIT)))),
			new Section("Visuals", "rendering", "How the game looks", List.of(
					new Group("Your view", List.of(CROSSHAIR, HIT_COLOR, SMALL_HANDS, LOW_SHIELD, LOW_FIRE, NO_HURT_CAM,
							MOTION_BLUR, NAME_TAG, NAME_BADGE, ITEM_POSITION, SIDE_SHIELD, NO_VIEW_BOB, NO_PUMPKIN)),
					new Group("World", List.of(FULLBRIGHT, LOOT_BEAMS, CLEAR_WEATHER, ALWAYS_DAY, BLOCK_OUTLINE, CHUNK_BORDERS,
							HIDE_SCOREBOARD, HIDE_BOSSBAR, NO_BREAK_PARTICLES, ITEM_PHYSICS)),
					new Group("Speed", List.of(MENU_FPS, BACKGROUND_FPS, FAR_CLUTTER, PARTICLE_LIMIT)))),
			new Section("Utility", "utility", "Moving, camera and chat", List.of(
					new Group("Movement and camera", List.of(TOGGLE_SPRINT, TOGGLE_SNEAK, SPRINT_STATUS, ZOOM, FREELOOK)),
					new Group("Chat and tools", List.of(WAYPOINTS, SHULKER_PEEK, NAME_ALERT, CHAT_TIME, CHAT_STACK, AUTO_GG, RECONNECT, COPY_COORDS, COORD_GUARD)))),
			new Section("Cosmetics", "shirt", "Only you see these", List.of()),
			new Section("Settings", "settings", "Colours, menu, keys and setups", List.of()));

	static final int COSMETICS = 4;
	static final int SETTINGS = 5;

	private Menu() {
	}

	/** The section holding a module, or -1. */
	static int sectionOf(Feature feature) {
		for (int i = 0; i < SECTIONS.size(); i++) {
			for (Group group : SECTIONS.get(i).groups()) {
				if (group.features().contains(feature)) return i;
			}
		}
		return -1;
	}
}
