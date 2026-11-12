package com.enderio.enderio.fabric.gametest.testframework.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** NeoForge testframework's {@code @ForEachTest}: the test group of a shared game test class. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface ForEachTest {
    String idPrefix() default "";

    String[] groups() default {};
}
