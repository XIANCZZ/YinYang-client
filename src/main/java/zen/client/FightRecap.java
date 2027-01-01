package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;

/**
 * Adds up a fight and prints it in your own chat once it has been quiet for a while. Damage is
 * what your game sees, so a server that hides health makes it read low.
 */
final class FightRecap {
	private static final long QUIET = 8000;

	private static long startedAt;
	private static long lastAt;
	private static int hits;
	private static float dealt;
	private static float taken;
	private static float health = -1;

	private FightRecap() {
	}

	static void swung() {
		long now = System.currentTimeMillis();
		if (hits == 0) {
			startedAt = now;
			dealt = 0;
			taken = 0;
		}
		hits++;
		lastAt = now;
	}

	static void dealt(float amount) {
		if (hits > 0) dealt += amount;
	}

	static void reset() {
		hits = 0;
		health = -1;
	}

	static void tick(MinecraftClient client, PlayerEntity player) {
		float now = player.getHealth() + player.getAbsorptionAmount();
		if (hits > 0 && health >= 0 && now < health) {
			taken += health - now;
			lastAt = System.currentTimeMillis();
		}
		health = now;
		if (hits == 0 || (player.isAlive() && System.currentTimeMillis() - lastAt < QUIET)) return;

		// A couple of stray swings is not a fight.
		if (hits >= 3 && ZenConfig.isOn(Feature.FIGHT_RECAP)) {
			String text = String.format("Fight: %d s, %d hits, dealt %.1f, took %.1f",
					Math.max(1, (lastAt - startedAt) / 1000), hits, dealt, taken);
			client.inGameHud.getChatHud().addMessage(Text.literal(text).styled(style -> style.withColor(0x8A93A8)));
		}
		hits = 0;
	}
}
