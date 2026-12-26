package com.aidandevelops.tethercrumbs.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;

import com.google.gson.annotations.SerializedName;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.core.TetherRules;

/**
 * What a server decides for everyone on it. A dedicated server has them in {@code config/tethercrumbs-server.json}; in
 * a player's own world, also when it is open to others, they come from that player's settings.
 *
 * @param linkDistance     in blocks
 * @param polesCastLight   whether players may have poles light up their surroundings; it is their own setting if so
 * @param tethersPerPlayer the most poles that are only drawn someone can have standing, in all dimensions together; 0 for any
 *                         number
 * @param whoMayRemove     also decides who may mark a pole or switch it between tether and anchor
 * @param freePlacing      whether players place poles that are only drawn and cost nothing, not tethers they have crafted
 */
public record ServerRules(int linkDistance, boolean polesCastLight, int tethersPerPlayer,
		RemovePermission whoMayRemove, boolean freePlacing) {
	public static final Range LINK_DISTANCE = new Range(8, 48, 1);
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
		boolean polesCastLight = true;
		int tethersPerPlayer = 0;
		RemovePermission whoMayRemove = RemovePermission.ANYONE;
		boolean tethersMustBeCrafted = true;
	}

	/** Always gives usable rules, whatever else is in the file. If there is no file yet, writes one with the defaults, to be edited. */
	public static ServerRules read(Path file) {
		Content content = JsonFile.read(file, Content.class);
		if (content == null) {
			content = new Content();
			if (!Files.exists(file)) {
				JsonFile.write(file, content);
			}
		}
		// Gson makes null of a permission it does not know.
		return new ServerRules(LINK_DISTANCE.clamp(content.linkDistance), content.polesCastLight,
				TETHERS_PER_PLAYER.clamp(content.tethersPerPlayer),
				Objects.requireNonNullElse(content.whoMayRemove, RemovePermission.ANYONE), !content.tethersMustBeCrafted);
	}

	/**
	 * As a server told them. One with other limits than this version is believed as far as the rules can be gone by, and
	 * no number makes this fail.
	 */
	public static ServerRules told(int linkDistance, boolean polesCastLight, int tethersPerPlayer, RemovePermission whoMayRemove,
			boolean freePlacing) {
		return new ServerRules(Math.clamp(linkDistance, 1, (int) TetherRules.MAX_LINK_DISTANCE), polesCastLight,
				TETHERS_PER_PLAYER.clamp(tethersPerPlayer), whoMayRemove, freePlacing);
	}

	/** The same but for free placing, for a server without anything to craft. */
	public ServerRules withFreePlacing() {
		return new ServerRules(linkDistance, polesCastLight, tethersPerPlayer, whoMayRemove, true);
	}

	/** What they mean for placing and connecting. */
	public TetherRules placing() {
		return TetherRules.of(linkDistance);
	}

	/** @param standing how many poles that are only drawn the player has already */
	public boolean allowAnother(int standing) {
		return tethersPerPlayer == 0 || standing < tethersPerPlayer;
	}

	/** Whether a player may remove, mark or switch a pole. One without a known owner is left to the operators. */
	public boolean allowChange(@Nullable UUID owner, UUID player, boolean operator) {
		return whoMayRemove == RemovePermission.ANYONE || operator || player.equals(owner);
	}
}
