package zen.client;

import java.util.EnumSet;
import java.util.Set;

/** One tap HUD setups. Only what is drawn on screen changes; quality of life and visuals stay. */
final class Presets {
	private Presets() {
	}

	static void apply(int index) {
		Set<Feature> wanted = switch (index) {
			case 1 -> EnumSet.of(Feature.FPS, Feature.COORDS);
			case 2 -> EnumSet.of(Feature.FPS, Feature.PING, Feature.CPS, Feature.KEYSTROKES, Feature.ARMOR, Feature.POTIONS,
					Feature.ITEM_COUNTS, Feature.LOW_ARMOR, Feature.HEALTH_BARS, Feature.POTION_COUNT, Feature.REACH, Feature.COMBO, Feature.LOW_HEALTH,
					Feature.HITBOXES, Feature.DAMAGE_NUMBERS, Feature.TOTEM_POPS, Feature.EFFECT_WARNING, Feature.ATTACK_COOLDOWN, Feature.ITEM_COOLDOWN,
					Feature.HIT_MARKER, Feature.TOTEM_WARNING, Feature.TARGET_HUD, Feature.FIGHT_RECAP);
			case 3 -> EnumSet.of(Feature.FPS, Feature.COORDS, Feature.CLOCK, Feature.DAY, Feature.BIOME, Feature.LIGHT,
					Feature.ARMOR, Feature.POTIONS, Feature.DEATH, Feature.LOW_ARMOR, Feature.LOW_HEALTH,
					Feature.SATURATION, Feature.PICKUPS);
			default -> null;
		};
		for (Feature feature : Feature.values()) {
			if (feature.category != Feature.Category.HUD && feature.category != Feature.Category.INFO
					&& feature.category != Feature.Category.PVP) continue;
			ZenConfig.set(feature, wanted == null ? feature.onByDefault : wanted.contains(feature));
		}
		ZenConfig.save();
	}
}
