package dev.coilix.graphql

import sangria.macros.derive.DeriveObjectSetting
import sangria.macros.derive.GraphQLOutputTypeLookup
import sangria.schema.ObjectLikeType
import sangria.schema.ObjectType
import sangria.schema.OutputType

/**
 * The handle of a type returned in GraphQL output whose fields read the context `Ctx` of the query, such as a related record
 * loaded from a repository of the context. The companion of the type extends it and gives the object type:
 *
 * ```scala
 * trait ShopObject[A] extends ContextObject[A, ShopContext]
 *
 * case class Visit(id: VisitId, ownerId: OwnerId)
 *
 * object Visit extends ShopObject[Visit] {
 *   override lazy val objectType = ContextObject.derived(
 *     AddFields(Field("owner", OptionType(summon[OutputObject[Owner]].graphqlType), resolve = c => c.ctx.owners.find(c.value.ownerId)))
 *   )
 * }
 * ```
 *
 * The application fixes its context once, in its own trait such as `ShopObject`, and its types extend that trait. The
 * derivation of Sangria and fields declared by hand find the type in the companion without imports. A field of a type
 * with a handle for another context does not compile, and neither does such a field in an
 * [[dev.coilix.graphql.OutputObject]], because Sangria gives every field the one context of the query.
 *
 * @tparam A
 *   the type that is returned
 * @tparam Ctx
 *   the context of the queries of the application
 */
trait ContextObject[A, Ctx] {

  /** The object type of `A`, usually derived by [[dev.coilix.graphql.ContextObject.derived]], or an interface written by hand. */
  def objectType: ObjectLikeType[Ctx, A]

  /** The output type of `A` for the derivation of Sangria. */
  final given contextLookup: GraphQLOutputTypeLookup[A] =
    new GraphQLOutputTypeLookup[A] {
      override def graphqlType: OutputType[A] = objectType
    }

  /** The object type of `A`, for fields and schemas declared by hand. */
  final given contextType: ObjectLikeType[Ctx, A] = objectType
}

/** Derives the object types of [[dev.coilix.graphql.ContextObject]] handles. */
object ContextObject {

  /**
   * Derives the object type of the case class `A` with the settings of `deriveObjectType` of Sangria, whose fields get the
   * context `Ctx`. The settings are written in the call, because the macro of Sangria reads them as they are written.
   */
  inline def derived[A, Ctx](inline settings: DeriveObjectSetting[Ctx, A]*): ObjectType[Ctx, A] =
    ${ GraphQLMacro.contextObjectType[A, Ctx]('settings) }
}
