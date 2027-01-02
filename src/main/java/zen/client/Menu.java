package zen.client;

import java.util.ArrayList;
import java.util.List;

import static zen.client.Feature.*;

/** Where each module lives in the menu: a few sections, each split into named groups. */
final class Menu {
	record Group(String title, List<Feature> features) {
	}

	/** A section with no groups has a page of its own. */
	record Section(String label, String icon, String about, List<Group> groups) {
	}

	private static final List<Section> PARTS = List.of(
			new Section("HUD", "hud", "What is on your screen", List.of(
					new Group("Basics", List.of(FPS, PING, CPS, COORDS, KEYSTROKES, COMPASS, MINIMAP, FPS_GRAPH)),
					new Group("Gear and items", List.of(ARMOR, POTIONS, ITEM_COUNTS, POTION_COUNT, INVENTORY, PICKUPS)),
					new Group("Information", List.of(CLOCK, DATE, DAY, BIOME, LIGHT, SPEED, ROTATION, FALL, NETHER, DEATH,
							DEATHS, TRAVELLED, SESSION, SERVER, PLAYERS, MEMORY,
							TPS, LAG_WARNING, LOOKING_AT, ENTITIES, BORDER)))),
			new Section("PvP", "pvp", "Help in a fight", List.of(
					new Group("Weapons", List.of(CRYSTAL_OPTIMIZER, ANCHOR_OPTIMIZER, MACE_SMASH, PEARL_TRACKER,
							SHIELD_STATUS, SHIELD_BREAK)),
					new Group("Fighting", List.of(HEALTH_BARS, HITBOXES, DAMAGE_NUMBERS, REACH, COMBO, HIT_SOUND, HIT_MARKER,
							ATTACK_COOLDOWN, ITEM_COOLDOWN, TNT_TIMER,
							FIGHT_RECAP, KILL_EFFECT, NO_TOTEM_ANIMATION)),
					new Group("Warnings", List.of(LOW_ARMOR, LOW_HEALTH, TOTEM_WARNING, TOTEM_POPS, EFFECT_WARNING,
							BLOCK_COUNT, SATURATION, HEIGHT_LIMIT)))),
			new Section("Visual", "rendering", "How the game looks", List.of(
					new Group("Your view", List.of(CROSSHAIR, HIT_COLOR, SMALL_HANDS, LOW_SHIELD, LOW_FIRE, NO_HURT_CAM,
							MOTION_BLUR, NAME_TAG, NAME_BADGE, ITEM_POSITION, SIDE_SHIELD, NO_VIEW_BOB, NO_PUMPKIN)),
					new Group("World", List.of(CUSTOM_SKY, FULLBRIGHT, LOOT_BEAMS, CLEAR_WEATHER, ALWAYS_DAY, BLOCK_OUTLINE, CHUNK_BORDERS,
							HIDE_SCOREBOARD, HIDE_BOSSBAR, NO_BREAK_PARTICLES, ITEM_PHYSICS)),
					new Group("Speed", List.of(MENU_FPS, BACKGROUND_FPS, FAR_CLUTTER, PARTICLE_LIMIT)))),
			new Section("Utility", "utility", "Moving, camera and chat", List.of(
					new Group("Movement and camera", List.of(TOGGLE_SPRINT, TOGGLE_SNEAK, SPRINT_STATUS, ZOOM, FREELOOK, EMOTES)),
					new Group("Chat and tools", List.of(WAYPOINTS, SHULKER_PEEK, NAME_ALERT, CHAT_TIME, CHAT_STACK, AUTO_GG, RECONNECT, COPY_COORDS, COORD_GUARD)))),
			new Section("Cosmetics", "shirt", "Only you see these", List.of()),
			new Section("Style", "rendering", "Font, backgrounds and colours", List.of()),
			new Section("Settings", "settings", "Keys, speed and setups", List.of()));

	/** The tabs along the top: everything at once, then one part at a time. */
	static final List<Section> SECTIONS = all();

	static final int COSMETICS = 5;
	static final int STYLE = 6;
	static final int SETTINGS = 7;

	private static List<Section> all() {
		List<Group> groups = new ArrayList<>();
		for (Section section : PARTS) {
			for (Group group : section.groups()) {
				groups.add(new Group(section.label() + "  \u00B7  " + group.title(), group.features()));
			}
		}
		List<Section> sections = new ArrayList<>();
		sections.add(new Section("All", "settings", "Every module", groups));
		sections.addAll(PARTS);
		return List.copyOf(sections);
	}

	private Menu() {
	}

	/** The section holding a module, or -1. */
	static int sectionOf(Feature feature) {
		// "All" is skipped, so this is the part it belongs to.
		for (int i = 1; i < SECTIONS.size(); i++) {
			for (Group group : SECTIONS.get(i).groups()) {
				if (group.features().contains(feature)) return i;
			}
		}
		return -1;
	}
}
