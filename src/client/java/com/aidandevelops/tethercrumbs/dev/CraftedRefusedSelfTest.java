package com.aidandevelops.tethercrumbs.dev;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.client.BlockPoles;

/**
 * Tries to join a dedicated test server that has the second jar with a client that has only the first, and quits: Fabric
 * must refuse it, and say that blocks or items are missing.
 */
final class CraftedRefusedSelfTest extends ScriptedSelfTest {
	CraftedRefusedSelfTest() {
		super(false);
		script.run(() -> Script.check("this client has only the first jar", !BlockPoles.hasBlocks()))
				.waitFor("the server refuses this client", TestServer::isDisconnected).run(() -> {
					String why = TestServer.whyDisconnected();
					TetherCrumbs.LOGGER.info("Self-test: the screen says: {}", why);
					Script.check("the screen says that the mods do not match", why.contains("mismatched mod set"));
					Script.check("and names the mod", why.contains(TetherCrumbs.MOD_ID));
				}).screenshot("crafted-refused").run(client::stop);
	}
}
