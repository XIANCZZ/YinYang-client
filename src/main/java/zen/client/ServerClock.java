package zen.client;

import net.minecraft.client.MinecraftClient;

/** Works out the server's tick rate from the time updates it sends about once a second. */
public final class ServerClock {
	private static final double[] samples = new double[5];
	private static int count;
	private static long lastTime;
	private static long lastNanos;
	private static Object world;

	private ServerClock() {
	}

	/** A time update arrived. */
	public static void update(long time) {
		long now = System.nanoTime();
		Object current = MinecraftClient.getInstance().world;
		if (current != world) {
			world = current;
			count = 0;
		} else if (time > lastTime && now > lastNanos) {
			samples[count++ % samples.length] = (time - lastTime) / ((now - lastNanos) / 1.0e9);
		}
		lastTime = time;
		lastNanos = now;
	}

	/** Ticks per second over the last few updates, or -1 before there are any. */
	static double tps() {
		int used = Math.min(count, samples.length);
		if (used == 0 || MinecraftClient.getInstance().world != world) return -1;
		double sum = 0;
		for (int i = 0; i < used; i++) sum += samples[i];
		return sum / used;
	}

	/** Seconds since the server last said anything about the time. */
	static double quietSeconds() {
		MinecraftClient client = MinecraftClient.getInstance();
		// A paused single player game is quiet on purpose.
		if (count == 0 || client.world != world || client.isPaused()) return 0;
		return (System.nanoTime() - lastNanos) / 1.0e9;
	}
}
