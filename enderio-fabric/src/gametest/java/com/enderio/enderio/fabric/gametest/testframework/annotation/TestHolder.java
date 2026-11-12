package com.enderio.enderio.fabric.gametest.testframework.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** NeoForge testframework's {@code @TestHolder} (description only; Fabric names tests after the method). */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface TestHolder {
    String value() default "";

    String[] groups() default {};

    String title() default "";

    String[] description() default {};

    boolean enabledByDefault() default true;
}
