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

	/** Moves the limbs, after the game has set them for walking and holding things. */
	public static void pose(BipedEntityModel<?> model, PlayerEntityRenderState state) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (current == null || client.player == null || state.id != client.player.getId()) return;
		float t = Math.max(0.0F, state.age - startAge) / 20.0F;

		ModelPart head = model.head;
		ModelPart body = model.body;
		ModelPart rightArm = model.rightArm;
		ModelPart leftArm = model.leftArm;
		ModelPart rightLeg = model.rightLeg;
		ModelPart leftLeg = model.leftLeg;
		ModelPart all = model.getRootPart();

		switch (current) {
			case WAVE -> arm(rightArm, 0.0F, 0.0F, 2.5F + sin(t * 9) * 0.35F);
			case CLAP -> {
				float in = 0.1F + 0.5F * (sin(t * 11) + 1) / 2;
				arm(rightArm, -1.35F, -in, 0.0F);
				arm(leftArm, -1.35F, in, 0.0F);
			}
			case DAB -> {
				float k = Math.min(1.0F, t * 5);
				arm(rightArm, -1.7F * k, -1.0F * k, 0.0F);
				arm(leftArm, -0.2F * k, 0.0F, -1.95F * k);
				head.pitch = 0.5F * k;
				head.yaw = -0.5F * k;
			}
			case FLOSS -> {
				float side = sin(t * 7);
				float front = sin(t * 3.5F) > 0 ? -0.45F : 0.45F;
				arm(rightArm, front, 0.0F, side * 0.75F + 0.1F);
				arm(leftArm, front, 0.0F, side * 0.75F - 0.1F);
				body.roll = -side * 0.1F;
				rightLeg.roll = side * 0.08F;
				leftLeg.roll = side * 0.08F;
			}
			case SPIN -> {
				all.yaw += t * 7;
				arm(rightArm, 0.0F, 0.0F, 1.55F);
				arm(leftArm, 0.0F, 0.0F, -1.55F);
			}
			case JACKS -> {
				float k = (1 - (float) Math.cos(t * 8)) / 2;
				arm(rightArm, 0.0F, 0.0F, 0.2F + 2.6F * k);
				arm(leftArm, 0.0F, 0.0F, -0.2F - 2.6F * k);
				rightLeg.roll = 0.4F * k;
				leftLeg.roll = -0.4F * k;
				all.originY -= 3.0F * Math.abs(sin(t * 8));
			}
			case BOW -> {
				float k = Math.clamp(Math.min(t * 2.5F, (current.length / 20.0F - t) * 2.5F), 0.0F, 1.0F);
				float lean = 0.9F * k;
				// The top half tips forward about the hips, not the neck.
				float down = 1 - (float) Math.cos(lean);
				float forward = sin(lean);
				body.pitch = lean;
				body.originY += 12 * down;
				body.originZ -= 12 * forward;
				head.pitch = lean;
				head.originY += 12 * down;
				head.originZ -= 12 * forward;
				for (ModelPart part : new ModelPart[]{rightArm, leftArm}) {
					arm(part, lean * 0.4F, 0.0F, 0.0F);
					part.originY += 10 * down;
					part.originZ -= 10 * forward;
				}
			}
			case HEADBANG -> {
				head.pitch = 0.25F + sin(t * 12) * 0.55F;
				arm(rightArm, -2.4F + sin(t * 12) * 0.25F, 0.0F, 0.25F);
				arm(leftArm, -0.9F, 0.5F, 0.0F);
			}
		}
	}

	private static void arm(ModelPart part, float pitch, float yaw, float roll) {
		part.pitch = pitch;
		part.yaw = yaw;
		part.roll = roll;
	}

	private static float sin(float value) {
		return (float) Math.sin(value);
	}
}
