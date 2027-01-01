package zen.client;

import java.util.ArrayDeque;
import java.util.Deque;

/** Counts clicks made during the last second. */
public final class ClickCounter {
	public static final ClickCounter LEFT = new ClickCounter();
	public static final ClickCounter RIGHT = new ClickCounter();

	private final Deque<Long> clicks = new ArrayDeque<>();

	public void click() {
		clicks.addLast(System.currentTimeMillis());
		prune();
	}

	public int perSecond() {
		prune();
		return clicks.size();
	}

	private void prune() {
		long cutoff = System.currentTimeMillis() - 1000;
		while (!clicks.isEmpty() && clicks.peekFirst() < cutoff) clicks.removeFirst();
	}
}
