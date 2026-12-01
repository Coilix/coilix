package dev.coilix.annotation;

import java.lang.annotation.*;

/**
 * Marks a bean that serves the HTTP endpoints of the traits it implements, in applications with the
 * web module.
 *
 * <p>Coilix creates it the same as a {@link Component}. Only a bean with this annotation serves
 * endpoints, so another implementation of the same trait, such as a stub in a test, does not.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE})
@Documented
public @interface Controller {}
