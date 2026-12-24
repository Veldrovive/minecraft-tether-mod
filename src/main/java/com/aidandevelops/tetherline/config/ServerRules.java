package com.aidandevelops.tetherline.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;

import com.google.gson.annotations.SerializedName;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.core.TetherRules;

/**
 * What a server decides for everyone on it. A dedicated server has them in {@code config/tetherline-server.json}; in a
 * player's own world, also when it is open to others, they come from that player's settings.
 *
 * @param linkDistance     in blocks
 * @param smallestLoop     no link closes a loop of fewer poles
 * @param polesCastLight   whether players may have poles light up their surroundings; it is their own setting if so
 * @param tethersPerPlayer the most poles someone can have standing, in all dimensions together; 0 for any number
 * @param whoMayRemove     also decides who may switch a pole between tether and anchor
 */
public record ServerRules(int linkDistance, int linksPerPole, int smallestLoop, boolean polesCastLight,
		int tethersPerPlayer, RemovePermission whoMayRemove) {
	public static final Range LINK_DISTANCE = new Range(8, 48, 1);
	public static final Range LINKS_PER_POLE = new Range(1, 8, 1);
	public static final Range SMALLEST_LOOP = new Range(TetherRules.MIN_SMALLEST_LOOP, TetherRules.MAX_SMALLEST_LOOP, 1);
	private static final Range TETHERS_PER_PLAYER = new Range(0, 1_000_000, 1);

	public enum RemovePermission {
		@SerializedName("anyone")
		ANYONE,
		@SerializedName("placer_and_operators")
		PLACER_AND_OPERATORS
	}

	/** The file as it is, with the defaults for what is not in it. */
	private static final class Content {
		int linkDistance = (int) TetherRules.DEFAULT.linkDistance();
		int linksPerPole = TetherRules.DEFAULT.maxLinksPerPole();
		int smallestLoop = TetherRules.DEFAULT.smallestLoop();
		boolean polesCastLight = true;
		int tethersPerPlayer = 0;
		RemovePermission whoMayRemove = RemovePermission.ANYONE;
	}

	/** Always gives usable rules. If there is no file yet, writes one with the defaults, to be edited. */
	public static ServerRules read(Path file) {
		Content content = JsonFile.read(file, Content.class);
		if (content == null) {
			content = new Content();
			if (!Files.exists(file)) {
				JsonFile.write(file, content);
			}
		}
		// Gson makes null of a permission it does not know.
		return new ServerRules(LINK_DISTANCE.clamp(content.linkDistance), LINKS_PER_POLE.clamp(content.linksPerPole),
				SMALLEST_LOOP.clamp(content.smallestLoop), content.polesCastLight,
				TETHERS_PER_PLAYER.clamp(content.tethersPerPlayer),
				Objects.requireNonNullElse(content.whoMayRemove, RemovePermission.ANYONE));
	}

	/** What they mean for placing and connecting. */
	public TetherRules placing() {
		return TetherRules.of(linkDistance, linksPerPole, smallestLoop);
	}

	/** @param standing how many poles the player has already */
	public boolean allowAnother(int standing) {
		return tethersPerPlayer == 0 || standing < tethersPerPlayer;
	}

	/** Whether a player may remove or switch a pole. One without a known owner is left to the operators. */
	public boolean allowChange(@Nullable UUID owner, UUID player, boolean operator) {
		return whoMayRemove == RemovePermission.ANYONE || operator || player.equals(owner);
	}
}
