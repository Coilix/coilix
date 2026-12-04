package dev.coilix.common
package i18n

import dev.coilix.annotation.Registered
import dev.coilix.common.registry.KeyBuilder
import dev.coilix.common.registry.Registry

/**
 * The registry of message catalogs: every [[dev.coilix.common.i18n.MessageCatalog]] annotated with `@Registered`, named by
 * its simple name, such as `ShopMessages`.
 */
@Registered
object MessageCatalogs extends Registry[MessageCatalog](KeyBuilder.className) {

  /** The catalogs whose objects are in the package or its subpackages, such as `dev.coilix.web`. */
  def inPackage(packageName: String): List[MessageCatalog] =
    all.filter(_.getClass.getName.startsWith(s"$packageName."))

  /** The catalogs in the same classpath entry, a directory or a jar, as the catalog. */
  def besides(catalog: MessageCatalog): List[MessageCatalog] =
    all.filter(other => locationOf(other) == locationOf(catalog))

  private def locationOf(catalog: MessageCatalog): String = catalog.getClass.getProtectionDomain.getCodeSource.getLocation.toString
}
