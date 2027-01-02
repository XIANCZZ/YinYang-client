package zen.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;

/** Dances and gestures for your own player. Only your screen shows them. */
public final class Emotes {
	public enum Emote {
		WAVE("Wave", 80), CLAP("Clap", 100), DAB("Dab", 50), FLOSS("Floss", 160), SPIN("Spin", 100),
		JACKS("Jumping jacks", 140), BOW("Bow", 50), HEADBANG("Headbang", 140);

		public final String label;
		/** How long it lasts, in ticks. */
		final int length;

		Emote(String label, int length) {
			this.label = label;
			this.length = length;
		}
	}

	private static Emote current;
	private static int startAge;
	private static Perspective before;

	private Emotes() {
	}

	public static Emote current() {
		return current;
	}

	public static void start(Emote emote) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!ZenConfig.isOn(Feature.EMOTES) || client.player == null || Freelook.active()) return;
		if (current == null) before = client.options.getPerspective();
		current = emote;
		startAge = client.player.age;
		client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
	}

	public static void stop() {
		if (current == null) return;
		current = null;
		MinecraftClient client = MinecraftClient.getInstance();
		// Unless you have changed the view yourself since.
		if (client.options.getPerspective() == Perspective.THIRD_PERSON_FRONT) client.options.setPerspective(before);
	}

	/** Anything you do in the game ends the emote. */
	static void tick(MinecraftClient client) {
		if (current == null) return;
		GameOptions keys = client.options;
		if (client.player == null || client.player.isDead() || client.player.hurtTime > 0
				|| !ZenConfig.isOn(Feature.EMOTES) || client.player.age - startAge >= current.length
				|| client.player.age < startAge
				|| keys.forwardKey.isPressed() || keys.backKey.isPressed() || keys.leftKey.isPressed()
				|| keys.rightKey.isPressed() || keys.jumpKey.isPressed() || client.player.isSneaking()
				|| client.currentScreen == null && (keys.attackKey.isPressed() || keys.useKey.isPressed())) stop();
	}

	/** True while this player's model is being posed. */
	public static boolean posing(PlayerEntityRenderState state) {
		MinecraftClient client = MinecraftClient.getInstance();
		return current != null && client.player != null && state.id == client.player.getId();
	}

	/** Moves the limbs, after the game has set them for walking and holding things. */
	public static void pose(BipedEntityModel<?> model, PlayerEntityRenderState state) {
		if (!posing(state)) return;
		Pose pose = poseOf(current, Math.max(0.0F, state.age - startAge) / 20.0F);

		turn(model.head, pose.head);
		turn(model.body, pose.body);
		turn(model.rightArm, pose.rightArm);
		turn(model.leftArm, pose.leftArm);
		turn(model.rightLeg, pose.rightLeg);
		turn(model.leftLeg, pose.leftLeg);
		shift(model.head, pose.upperDown, pose.upperForward);
		shift(model.body, pose.upperDown, pose.upperForward);
		shift(model.rightArm, pose.armDown, pose.armForward);
		shift(model.leftArm, pose.armDown, pose.armForward);
		model.getRootPart().yaw += pose.turn;
		model.getRootPart().originY -= pose.lift;
	}

	private static void turn(ModelPart part, float[] angles) {
		if (angles == null) return;
		part.pitch = angles[0];
		part.yaw = angles[1];
		part.roll = angles[2];
	}

	private static void shift(ModelPart part, float down, float forward) {
		part.originY += down;
		part.originZ -= forward;
	}

	/** Angles in the game's own terms; a limb left null keeps whatever it was doing. */
	static final class Pose {
		float[] head;
		float[] body;
		float[] rightArm;
		float[] leftArm;
		float[] rightLeg;
		float[] leftLeg;
		/** The whole figure: how far round, and how far off the ground in skin pixels. */
		float turn;
		float lift;
		/** How far the top half has moved down and forward, in skin pixels. */
		float upperDown;
		float upperForward;
		float armDown;
		float armForward;
	}

	/** Where every limb is, {@code t} seconds into an emote. */
	static Pose poseOf(Emote emote, float t) {
		Pose pose = new Pose();
		switch (emote) {
			case WAVE -> pose.rightArm = angles(0.0F, 0.0F, 2.5F + sin(t * 9) * 0.35F);
			case CLAP -> {
				float in = 0.1F + 0.5F * (sin(t * 11) + 1) / 2;
				pose.rightArm = angles(-1.35F, -in, 0.0F);
				pose.leftArm = angles(-1.35F, in, 0.0F);
			}
			case DAB -> {
				float k = Math.min(1.0F, t * 5);
				pose.rightArm = angles(-1.7F * k, -1.0F * k, 0.0F);
				pose.leftArm = angles(-0.2F * k, 0.0F, -1.95F * k);
				pose.head = angles(0.5F * k, -0.5F * k, 0.0F);
			}
			case FLOSS -> {
				float side = sin(t * 7);
				float front = sin(t * 3.5F) > 0 ? -0.45F : 0.45F;
				pose.rightArm = angles(front, 0.0F, side * 0.75F + 0.1F);
				pose.leftArm = angles(front, 0.0F, side * 0.75F - 0.1F);
				pose.body = angles(0.0F, 0.0F, -side * 0.1F);
				pose.rightLeg = angles(0.0F, 0.0F, side * 0.08F);
				pose.leftLeg = angles(0.0F, 0.0F, side * 0.08F);
			}
			case SPIN -> {
				pose.turn = t * 7;
				pose.rightArm = angles(0.0F, 0.0F, 1.55F);
				pose.leftArm = angles(0.0F, 0.0F, -1.55F);
			}
			case JACKS -> {
				float k = (1 - (float) Math.cos(t * 8)) / 2;
				pose.rightArm = angles(0.0F, 0.0F, 0.2F + 2.6F * k);
				pose.leftArm = angles(0.0F, 0.0F, -0.2F - 2.6F * k);
				pose.rightLeg = angles(0.0F, 0.0F, 0.4F * k);
				pose.leftLeg = angles(0.0F, 0.0F, -0.4F * k);
				pose.lift = 3.0F * Math.abs(sin(t * 8));
			}
			case BOW -> {
				float k = Math.clamp(Math.min(t * 2.5F, (emote.length / 20.0F - t) * 2.5F), 0.0F, 1.0F);
				float lean = 0.9F * k;
				// The top half tips forward about the hips, not the neck.
				float down = 1 - (float) Math.cos(lean);
				float forward = sin(lean);
				pose.body = angles(lean, 0.0F, 0.0F);
				pose.head = angles(lean, 0.0F, 0.0F);
				pose.rightArm = angles(lean * 0.4F, 0.0F, 0.0F);
				pose.leftArm = angles(lean * 0.4F, 0.0F, 0.0F);
				pose.upperDown = 12 * down;
				pose.upperForward = 12 * forward;
				pose.armDown = 10 * down;
				pose.armForward = 10 * forward;
			}
			case HEADBANG -> {
				pose.head = angles(0.25F + sin(t * 12) * 0.55F, 0.0F, 0.0F);
				pose.rightArm = angles(-2.4F + sin(t * 12) * 0.25F, 0.0F, 0.25F);
				pose.leftArm = angles(-0.9F, 0.5F, 0.0F);
			}
		}
		return pose;
	}

	private static float[] angles(float pitch, float yaw, float roll) {
		return new float[]{pitch, yaw, roll};
	}

	private static float sin(float value) {
		return (float) Math.sin(value);
	}
}
