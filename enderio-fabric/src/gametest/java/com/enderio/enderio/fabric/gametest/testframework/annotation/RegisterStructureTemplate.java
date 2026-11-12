package com.enderio.enderio.fabric.gametest.testframework.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * NeoForge testframework's {@code @RegisterStructureTemplate}: a static {@code Supplier<StructureTemplate>} field that
 * provides the structure named by {@link #value()} (used by {@code @GameTest(template = ...)}).
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface RegisterStructureTemplate {
    String value();
}
