package com.enderio.core.shim.neoforged.api.distmarker;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Fabric shim of NeoForge's {@code @OnlyIn}. Documentation only: nothing strips annotated members on Fabric (Fabric's
 * own equivalent is {@code @Environment}), so client-only code must still only be loaded on the client.
 */
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.TYPE, ElementType.FIELD, ElementType.METHOD, ElementType.CONSTRUCTOR, ElementType.PACKAGE})
public @interface OnlyIn {
    Dist value();

    Class<?> _interface() default Object.class;
}
