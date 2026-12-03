package dev.coilix.annotation;

import java.lang.annotation.*;

/**
 * Gives a case of a sealed trait the name that formats such as JSON write and read instead of the
 * name of its class, and optionally older names that are still accepted when reading.
 *
 * <pre>
 * {@literal @}Discriminator("type")
 * sealed trait Notification derives JsonObject
 *
 * object Notification {
 *   {@literal @}TypeName("email") final case class Email(address: String) extends Notification
 *   {@literal @}TypeName(value = "silent", aliases = Array("none")) case object Silent extends Notification
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.FIELD})
@Documented
public @interface TypeName {
    /**
     * The name used to write and read the case.
     *
     * @return the name of the case
     */
    String value();

    /**
     * Other names that also find the case when reading, for example names used before a rename.
     *
     * @return the accepted older names
     */
    String[] aliases() default {};
}
