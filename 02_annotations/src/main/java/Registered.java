package dev.coilix.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Puts an object into every registry of its type, without listing it anywhere else.
 *
 * <p>The Coilix compiler plugin writes down each annotated object when it compiles it, and a
 * registry of {@code dev.coilix.common.registry} loads the objects of its element type from the
 * classpath, also from the jars of dependencies. The registry builds the key of an object from the
 * name of its class, unless {@link #name()} gives it; a given name must match the pattern of the
 * registry. Only objects can be registered: the annotation on a class or a trait does not compile.
 *
 * <pre>{@code
 * object Topics extends Registry[TopicSettings[?]](KeyBuilder.kebabCase)
 *
 * @Registered
 * object OrderEvents extends TopicSettings[OrderEvent]
 * }</pre>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Registered {

    /**
     * The key of the object in its registries, or an empty text to let each registry build it from
     * the name of the class.
     *
     * @return the key, or an empty text
     */
    String name() default "";
}
