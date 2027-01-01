package zen.client;

/** What item physics needs to remember about a dropped item between reading it and drawing it. */
public interface FlatItem {
	void zen$remember(boolean resting, boolean block, int seed);

	boolean zen$resting();

	boolean zen$block();

	int zen$seed();
}
