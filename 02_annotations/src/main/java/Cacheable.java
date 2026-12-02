package dev.coilix.annotation;

import java.lang.annotation.*;

/**
 * Marks a method of a bean whose result is kept in a named cache of the cache module, so a later
 * call with the same key gives the kept result without calling the bean.
 *
 * <p>The method returns {@code IO[A]} or {@code EitherT[IO, E, A]}. Concurrent calls with the same
 * key run the method once and share its result. A failed {@code IO} is not kept, and with {@code
 * EitherT} only a {@code Right} is kept, so the next call asks the bean again after a {@code Left}.
 * The key is the list of the arguments of the call, or of those at the positions in {@link #key()}.
 * The cache takes its settings, such as {@code time-to-live} and {@code max-size}, from {@code
 * coilix.caches.<name>}.
 *
 * <p>The method must be declared in a trait of the bean, because Coilix registers the bean as a
 * proxy of that trait: other beans inject the trait, not the class. A call from inside the bean
 * ({@code this.method()}) does not pass the proxy and is not cached.
 *
 * <pre>
 * trait VehicleCatalog {
 *   def find(vin: String): EitherIO[CatalogError, Vehicle]
 * }
 *
 * {@literal @}Service
 * final class RemoteVehicleCatalog(client: CatalogClient) extends VehicleCatalog {
 *   {@literal @}Cacheable("vehicles")
 *   override def find(vin: String): EitherIO[CatalogError, Vehicle] = client.vehicle(vin)
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD})
@Documented
public @interface Cacheable {

    /**
     * The name of the cache, which also names its settings under {@code coilix.caches}.
     *
     * @return the name of the cache
     */
    String value();

    /**
     * The positions of the arguments that make the key, counted from {@code 0}.
     *
     * @return the positions, or none for all arguments
     */
    int[] key() default {};
}
