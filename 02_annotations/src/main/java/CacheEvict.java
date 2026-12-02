package dev.coilix.annotation;

import java.lang.annotation.*;

/**
 * Marks a method of a bean that removes an entry, or all entries, of a named cache that {@link
 * Cacheable} methods fill, after the method succeeds.
 *
 * <p>The method returns {@code IO[A]} or {@code EitherT[IO, E, A]}. The entry is removed when the
 * {@code IO} succeeds, and with {@code EitherT} only when it gives a {@code Right}. The key is the
 * list of the arguments of the call, or of those at the positions in {@link #key()}, so it matches
 * the key of a {@code @Cacheable} method called with the same values. With {@link #allEntries()}
 * the whole cache is emptied.
 *
 * <p>The method must be declared in a trait of the bean, as for {@link Cacheable}.
 *
 * <pre>
 * trait VehicleCatalog {
 *   def find(vin: String): EitherIO[CatalogError, Vehicle]
 *   def rename(vin: String, name: String): EitherIO[CatalogError, Unit]
 * }
 *
 * {@literal @}Service
 * final class RemoteVehicleCatalog(client: CatalogClient) extends VehicleCatalog {
 *   {@literal @}Cacheable("vehicles")
 *   override def find(vin: String): EitherIO[CatalogError, Vehicle] = client.vehicle(vin)
 *
 *   {@literal @}CacheEvict(value = "vehicles", key = Array(0))
 *   override def rename(vin: String, name: String): EitherIO[CatalogError, Unit] =
 *     client.rename(vin, name)
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD})
@Documented
public @interface CacheEvict {

    /**
     * The name of the cache.
     *
     * @return the name of the cache
     */
    String value();

    /**
     * The positions of the arguments that make the key of the removed entry, counted from {@code
     * 0}.
     *
     * @return the positions, or none for all arguments
     */
    int[] key() default {};

    /**
     * Whether every entry of the cache is removed instead of the one of the key.
     *
     * @return {@code true} to empty the cache, {@code false} by default
     */
    boolean allEntries() default false;
}
