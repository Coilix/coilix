package dev.coilix.annotation;

import java.lang.annotation.*;

/**
 * Tells the cases of a sealed trait apart by a field next to their fields, instead of an object
 * with one field named after the case.
 *
 * <p>On the trait, the annotation names the field, and each case is written by the name of its
 * class or its {@link TypeName}:
 *
 * <pre>
 * {@literal @}Discriminator("type")
 * sealed trait Notification derives JsonObject</pre>
 *
 * <p>On an abstract member of the trait without parameters, the member is the discriminator: its
 * type is a {@code String} or an enum without parameters, and each case gives it a value that the
 * compiler sees in its type. The field is named after the member, or by {@link #value()}:
 *
 * <pre>
 * sealed trait Notification derives JsonObject {
 *   {@literal @}Discriminator def kind: NotificationKind
 * }
 *
 * object Notification {
 *   final case class Email(address: String) extends Notification {
 *     val kind: NotificationKind.Email.type = NotificationKind.Email
 *   }
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD, ElementType.FIELD})
@Documented
public @interface Discriminator {
    /**
     * The name of the field that names the case; required on the trait, and on a member it replaces
     * the name of the member.
     *
     * @return the name of the field
     */
    String value() default "";
}
