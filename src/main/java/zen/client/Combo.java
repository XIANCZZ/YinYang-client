package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

/** Hits landed in a row. It ends when you are hit, or after a few seconds without a hit. */
public final class Combo {
	private static final long TIMEOUT = 3000;

	private static int hits;
	private static long lastHit;
	private static LivingEntity swungAt;
	private static int swungTicks;
	private static long landedAt;

	/** True for a moment after one of your hits lands. */
	static boolean justLanded() {
		return System.currentTimeMillis() - landedAt < 250;
	}

	private Combo() {
	}

	static int hits() {
		return System.currentTimeMillis() - lastHit > TIMEOUT ? 0 : hits;
	}

	/** You swung at something. It counts once the target shows it was hurt. */
	static void attack(Entity entity) {
		if (entity instanceof LivingEntity living && living.hurtTime == 0) {
			swungAt = living;
			swungTicks = 0;
		}
	}

	static void tick(MinecraftClient client) {
		if (client.player == null || client.player.hurtTime > 0) {
			hits = 0;
			swungAt = null;
			return;
		}
		if (swungAt == null) return;
		if (swungAt.hurtTime > 0) {
			hits = hits() + 1;
			lastHit = System.currentTimeMillis();
			landedAt = lastHit;
			Effects.hit(client, swungAt);
			Combat.landed(client);
			swungAt = null;
		} else if (++swungTicks > 20) {
			swungAt = null; // never landed
		}
	}
}
