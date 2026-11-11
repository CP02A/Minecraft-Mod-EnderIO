package com.enderio.enderio.gametests.util;

import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.network.chat.Component;

/**
 * Assertion failure with a plain-text message.
 * <p>
 * Since 1.21.5 {@link GameTestAssertException} only takes a {@link Component} and the tick it failed on. Code that has a
 * {@link net.minecraft.gametest.framework.GameTestHelper} at hand should prefer {@code helper.assertionException(...)},
 * which records the tick; this class is for static helpers and keeps the old {@code new ...(String)} call sites short.
 */
public class EnderAssertException extends GameTestAssertException {
    public EnderAssertException(String message) {
        super(Component.literal(message), -1);
    }

    @Override
    public Component getDescription() {
        return message;
    }
}
