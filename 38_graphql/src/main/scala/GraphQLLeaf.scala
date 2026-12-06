package dev.coilix.graphql

import scala.quoted.Expr
import scala.quoted.Type

/**
 * A Sangria type that the derivation of Sangria cannot find on its own, such as the scalar of a value type, the enum of an
 * enum without parameters or a built-in scalar: [[dev.coilix.graphql.GraphQLMacro]] declares it as a local `given` of type
 * `givenType` around the call of that derivation.
 *
 * @param fieldType
 *   the type of the field that needs it
 * @param givenType
 *   the type of the `given`, such as `ScalarAlias[Vin, String]`
 * @param value
 *   the expression that creates it
 */
private[graphql] case class GraphQLLeaf(fieldType: Type[?], givenType: Type[?], value: Expr[Any])
