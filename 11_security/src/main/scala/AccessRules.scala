package dev.coilix.security

/**
 * The access rules of the operations of a type, read from its annotations at compile time, for the modules that enforce them,
 * such as HTTP endpoints and GraphQL fields.
 *
 * An annotation on a method replaces the same annotation of the type: [[dev.coilix.security.RolesAllowed]] and
 * [[dev.coilix.security.Requires]] separately, and a method with either is not public even when the type is
 * [[dev.coilix.security.Public]]:
 *
 * ```scala
 * @RolesAllowed(ShopRole.Clerk)
 * trait OrderApi {
 *   def find(id: OrderId): IO[Order]
 *
 *   @Requires(Orders.Refund)
 *   def refund(id: OrderId): IO[Unit]
 * }
 *
 * val rules: Map[String, AccessRule] = AccessRules.of[OrderApi]
 * ```
 */
object AccessRules {

  /** The rule of each method declared by `T`, by method name; overloaded methods share the rule of the last one. */
  inline def of[T]: Map[String, AccessRule] = ${ AccessRulesMacro.rulesOf[T] }

  /** The rule of `T` itself, for operations without annotations of their own. */
  inline def ofType[T]: AccessRule = ${ AccessRulesMacro.typeRuleOf[T] }
}
