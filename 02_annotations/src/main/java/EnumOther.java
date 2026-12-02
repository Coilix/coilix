package dev.coilix.annotation;

import java.lang.annotation.*;

/**
 * Marks the case of an {@link Enumerated} enum that takes every name the other cases do not know,
 * which makes the enum open: a value from a newer version of another system, or from its
 * extensions, is read instead of rejected, and written back unchanged.
 *
 * <p>The case has one parameter of type {@code String}, which holds the name. An enum has at most
 * one such case.
 *
 * <pre>
 * {@literal @}Enumerated
 * enum CredentialType {
 *   {@literal @}EnumName("password") case Password
 *   {@literal @}EnumName("otp") case Otp
 *   {@literal @}EnumOther case Other(name: String)
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE})
@Documented
public @interface EnumOther {}
