package zen.client;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.EnumMap;
import java.util.Map;

/** The item shown on each module's tile in the menu. */
final class Icons {
	private static final Map<Feature, ItemStack> CACHE = new EnumMap<>(Feature.class);

	private Icons() {
	}

	static ItemStack of(Feature feature) {
		return CACHE.computeIfAbsent(feature, key -> new ItemStack(item(key)));
	}

	private static Item item(Feature feature) {
		return switch (feature) {
			case CRYSTAL_OPTIMIZER -> Items.END_CRYSTAL;
			case ANCHOR_OPTIMIZER -> Items.RESPAWN_ANCHOR;
			case MACE_SMASH -> Items.MACE;
			case PEARL_TRACKER -> Items.ENDER_PEARL;
			case SHIELD_STATUS -> Items.SHIELD;
			case SHIELD_BREAK -> Items.IRON_AXE;
			case CUSTOM_SKY -> Items.NETHER_STAR;
			case EMOTES -> Items.JUKEBOX;
			case MENU_FPS -> Items.PAINTING;
			case BACKGROUND_FPS -> Items.RED_BED;
			case FAR_CLUTTER -> Items.BUNDLE;
			case PARTICLE_LIMIT -> Items.GUNPOWDER;
			case NO_VIEW_BOB -> Items.SADDLE;
			case NO_PUMPKIN -> Items.PUMPKIN;
			case SIDE_SHIELD -> Items.SHIELD;
			case ITEM_PHYSICS -> Items.ANVIL;
			case NO_TOTEM_ANIMATION -> Items.TOTEM_OF_UNDYING;
			case AURA -> Items.END_CRYSTAL;
			case MINIMAP -> Items.MAP;
			case ITEM_POSITION -> Items.ITEM_FRAME;
			case TPS -> Items.OBSERVER;
			case LAG_WARNING -> Items.COBWEB;
			case LOOKING_AT -> Items.SPYGLASS;
			case ENTITIES -> Items.EGG;
			case BORDER -> Items.BARRIER;
			case KILL_EFFECT -> Items.TOTEM_OF_UNDYING;
			case FIGHT_RECAP -> Items.IRON_SWORD;
			case HEIGHT_LIMIT -> Items.LADDER;
			case COPY_COORDS -> Items.MAP;
			case COORD_GUARD -> Items.IRON_DOOR;
			case NO_BREAK_PARTICLES -> Items.COBBLESTONE;
			case SPRINT_STATUS -> Items.LEATHER_BOOTS;
			case NAME_ALERT -> Items.BELL;
			case SHULKER_PEEK -> Items.SHULKER_BOX;
			case SMALL_HANDS -> Items.STICK;
			case LOW_SHIELD -> Items.IRON_NUGGET;
			case HIT_COLOR -> Items.REDSTONE_BLOCK;
			case DAMAGE_NUMBERS -> Items.NETHERITE_SWORD;
			case HIT_SOUND -> Items.JUKEBOX;
			case TOTEM_POPS -> Items.ENCHANTED_GOLDEN_APPLE;
			case EFFECT_WARNING -> Items.GLISTERING_MELON_SLICE;
			case FACE -> Items.CARVED_PUMPKIN;
			case PET -> Items.SLIME_BALL;
			case ATTACK_COOLDOWN -> Items.DIAMOND_AXE;
			case ITEM_COOLDOWN -> Items.ENDER_PEARL;
			case HIT_MARKER -> Items.ARROW;
			case TNT_TIMER -> Items.TNT;
			case NAME_TAG -> Items.NAME_TAG;
			case NAME_BADGE -> Items.GOLDEN_HELMET;
			case AUTO_GG -> Items.WRITABLE_BOOK;
			case TOTEM_WARNING -> Items.BELL;
			case DATE -> Items.MAP;
			case DEATHS -> Items.BONE;
			case TRAVELLED -> Items.MINECART;
			case BLOCK_COUNT -> Items.BRICKS;
			case PLAYERS -> Items.PLAYER_HEAD;
			case CAPE -> Items.RED_BANNER;
			case WINGS -> Items.ELYTRA;
			case HALO -> Items.GLOWSTONE_DUST;
			case HAT -> Items.GOLDEN_HELMET;
			case TRAIL -> Items.FIREWORK_ROCKET;
			case HIT_EFFECT -> Items.NETHER_STAR;
			case FPS -> Items.REDSTONE;
			case FPS_GRAPH -> Items.COMPARATOR;
			case COORDS -> Items.FILLED_MAP;
			case PING -> Items.LIGHTNING_ROD;
			case KEYSTROKES -> Items.NOTE_BLOCK;
			case CPS -> Items.WOODEN_SWORD;
			case CLOCK -> Items.CLOCK;
			case DAY -> Items.BOOK;
			case BIOME -> Items.GRASS_BLOCK;
			case SPEED -> Items.SUGAR;
			case SERVER -> Items.BEACON;
			case MEMORY -> Items.CHEST;
			case DEATH -> Items.SKELETON_SKULL;
			case SESSION -> Items.REPEATER;
			case LIGHT -> Items.TORCH;
			case NETHER -> Items.OBSIDIAN;
			case ROTATION -> Items.COMPASS;
			case FALL -> Items.FEATHER;
			case ZOOM -> Items.SPYGLASS;
			case SCROLL_ZOOM -> Items.AMETHYST_SHARD;
			case FULLBRIGHT -> Items.GLOWSTONE;
			case LOOT_BEAMS -> Items.BEACON;
			case TOGGLE_SPRINT -> Items.GOLDEN_BOOTS;
			case TOGGLE_SNEAK -> Items.LEATHER_BOOTS;
			case FREELOOK -> Items.ENDER_EYE;
			case UI_SOUNDS -> Items.NOTE_BLOCK;
			case LIQUID_GLASS -> Items.GLASS;
			case MAIN_MENU -> Items.PAINTING;
			case LOW_FIRE -> Items.CAMPFIRE;
			case NO_HURT_CAM -> Items.SHIELD;
			case CLEAR_WEATHER -> Items.WATER_BUCKET;
			case ALWAYS_DAY -> Items.SUNFLOWER;
			case CROSSHAIR -> Items.TARGET;
			case HUD_BACKGROUND -> Items.GLASS_PANE;
			case RAINBOW -> Items.PINK_DYE;
			case COMPASS -> Items.RECOVERY_COMPASS;
			case BLOCK_OUTLINE -> Items.SCAFFOLDING;
			case HIDE_SCOREBOARD -> Items.OAK_SIGN;
			case HIDE_BOSSBAR -> Items.DRAGON_HEAD;
			case ARMOR -> Items.IRON_CHESTPLATE;
			case POTIONS -> Items.POTION;
			case ITEM_COUNTS -> Items.TOTEM_OF_UNDYING;
			case SATURATION -> Items.COOKED_BEEF;
			case LOW_ARMOR -> Items.IRON_HELMET;
			case HEALTH_BARS -> Items.GOLDEN_CARROT;
			case POTION_COUNT -> Items.BREWING_STAND;
			case REACH -> Items.BOW;
			case INVENTORY -> Items.ENDER_CHEST;
			case PICKUPS -> Items.HOPPER;
			case WAYPOINTS -> Items.LODESTONE;
			case CHAT_TIME -> Items.PAPER;
			case CHAT_STACK -> Items.WRITABLE_BOOK;
			case RECONNECT -> Items.RESPAWN_ANCHOR;
			case HITBOXES -> Items.ARMOR_STAND;
			case CHUNK_BORDERS -> Items.IRON_BARS;
			case COMBO -> Items.BLAZE_POWDER;
			case LOW_HEALTH -> Items.APPLE;
			case HITBOX_EYE -> Items.REDSTONE_TORCH;
			case HITBOX_LOOK -> Items.LAPIS_LAZULI;
			case HITBOX_TARGET -> Items.ORANGE_DYE;
			case HITBOX_HURT -> Items.PURPLE_DYE;
			case MOTION_BLUR -> Items.PHANTOM_MEMBRANE;
		};
	}
}
