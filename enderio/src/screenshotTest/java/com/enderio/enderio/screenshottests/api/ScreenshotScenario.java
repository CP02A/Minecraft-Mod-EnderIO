package com.enderio.enderio.screenshottests.api;

import java.util.List;

/**
 * One screenshot scenario: builds a scene (server side), sets up the camera (client side) and takes screenshots.
 * <p>
 * Scenarios only use vanilla and Ender IO common code through {@link ClientTestContext}, so the NeoForge harness and a
 * later Fabric client gametest can run the very same scenarios.
 */
public interface ScreenshotScenario {

    /** Short id, used for {@code -PscreenshotTests=} filtering. */
    String name();

    /** Every screenshot this scenario takes, so a run that stops early is detected by the post-run check. */
    List<String> screenshots();

    void run(ClientTestContext context) throws Exception;
}
