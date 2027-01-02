package zen.client;

/** A list position that glides to where it is sent and keeps coasting after a flick. */
final class Scroller {
	/** How far one notch of the wheel goes. */
	private static final float NOTCH = 30.0F;

	private float at;
	private float target;
	private float speed;
	private boolean held;
	private float heldAt;
	private long heldTime;

	/** Where the list is drawn. */
	float at() {
		return at;
	}

	void jump(float to) {
		at = to;
		target = to;
		speed = 0;
		held = false;
	}

	void wheel(double notches, float most) {
		speed = 0;
		target = Math.clamp(target - (float) notches * NOTCH, 0.0F, most);
	}

	/** The list is grabbed, so it stops where it is. */
	void grab() {
		held = true;
		speed = 0;
		target = at;
		heldAt = at;
		heldTime = System.nanoTime();
	}

	void drag(float to, float most) {
		to = Math.clamp(to, 0.0F, most);
		long now = System.nanoTime();
		float seconds = Math.max(0.008F, (now - heldTime) / 1.0e9F);
		speed = speed * 0.4F + (to - heldAt) / seconds * 0.6F;
		heldAt = to;
		heldTime = now;
		at = to;
		target = to;
	}

	void release() {
		held = false;
		// A finger that rested before lifting does not throw the list.
		if (System.nanoTime() - heldTime > 90_000_000L) speed = 0;
	}

	void update(float seconds, float most) {
		if (!held && speed != 0) {
			target += speed * seconds;
			speed *= (float) Math.exp(-4.5F * seconds);
			if (Math.abs(speed) < 8 || target <= 0 || target >= most) speed = 0;
		}
		target = Math.clamp(target, 0.0F, most);
		at = Ui.approach(at, target, seconds, 14);
		if (Math.abs(at - target) < 0.2F) at = target;
	}
}
