package com.enderio.enderio.fabric.gametest.testframework.gametest;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * NeoForge testframework's {@code @GameTest}. The Fabric build reads {@code timeoutTicks}, {@code setupTicks} and
 * {@code required} from the source when it generates the Fabric test methods; {@code template} is read at runtime.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface GameTest {
    int timeoutTicks() default 100;

    String batch() default "defaultBatch";

    boolean skyAccess() default false;

    int padding() default 0;

    int rotationSteps() default 0;

    boolean required() default true;

    boolean manualOnly() default false;

    String template() default "";

    int setupTicks() default 0;

    int attempts() default 1;

    int requiredSuccesses() default 1;
}
