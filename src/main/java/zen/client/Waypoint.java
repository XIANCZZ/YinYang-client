package zen.client;

/** A saved spot. Kept as a plain class so it loads cleanly from the config file. */
public class Waypoint {
	public String name;
	public double x;
	public double y;
	public double z;
	public String dimension;
	public int color;
	public boolean shown = true;

	public Waypoint() {
	}

	public Waypoint(String name, double x, double y, double z, String dimension, int color) {
		this.name = name;
		this.x = x;
		this.y = y;
		this.z = z;
		this.dimension = dimension;
		this.color = color;
	}
}
