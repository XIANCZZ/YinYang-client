package zen.client;

/** Counts for the switches that save work. */
public final class Savers {
	private static final int PARTICLES_PER_TICK = 80;
	private static int particles;

	private Savers() {
	}

	static void tick() {
		particles = 0;
	}

	/** True when this tick has already started as many particles as it may. */
	public static boolean tooManyParticles() {
		return ZenConfig.isOn(Feature.PARTICLE_LIMIT) && ++particles > PARTICLES_PER_TICK;
	}
}
