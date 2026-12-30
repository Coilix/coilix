package dev.coilix.common
package registry

import scala.util.matching.Regex

/**
 * How a [[dev.coilix.common.registry.Registry]] names its elements: the key built from the simple name of the class of an
 * element, and the pattern that every key, also one given with `@Registered(name = ...)`, must match.
 */
trait KeyBuilder {

  /** The key built from the simple name of a class, such as `RenamePaint`. */
  def keyOf(simpleName: String): String

  /** The pattern of keys. */
  def pattern: Regex

  /** Whether the key matches the pattern. */
  def accepts(key: String): Boolean = pattern.matches(key)
}

/** The common ways to build keys. */
object KeyBuilder {

  private val identifier: Regex = "[A-Za-z_][A-Za-z0-9_]*".r

  /** The simple name as it is, such as `RenamePaint`, with keys that are identifiers. */
  val className: KeyBuilder = of(identifier)(identity)

  /** The simple name starting with a small letter, such as `renamePaint`, with keys that are identifiers. */
  val lowerCamel: KeyBuilder = of(identifier)(name => s"${name.take(1).toLowerCase}${name.drop(1)}")

  /**
   * The simple name without the suffix, in small letters separated by `-`, such as `keycloak-admin` for
   * `KeycloakAdminModule` with the suffix `Module`; letters in a row stay together, so `WebGraphQL` gives `web-graph-ql`.
   */
  def kebabCase(dropSuffix: String = ""): KeyBuilder =
    of("[a-z][a-z0-9]*(-[a-z0-9]+)*".r)(name => kebabOf(name.stripSuffix(dropSuffix)))

  /** A key builder from a pattern and a function of the simple name. */
  def of(keys: Regex)(build: String => String): KeyBuilder =
    new KeyBuilder {
      override def keyOf(simpleName: String): String = build(simpleName)

      override def pattern: Regex = keys
    }

  private def kebabOf(name: String): String =
    name.replaceAll("([a-z0-9])([A-Z])", "$1-$2").replaceAll("([A-Z]+)([A-Z][a-z])", "$1-$2").toLowerCase
}
