package dev.coilix.entity

/**
 * The tenant and the organization a number of a sequence is taken for, given where the number is taken, usually from the
 * user of the request.
 */
case class SequenceScope(tenant: Option[String], organization: Option[String])

/** Common scopes. */
object SequenceScope {

  /** The scope without tenant and organization, enough for global sequences. */
  val global: SequenceScope = SequenceScope(None, None)

  /** The scope of a tenant. */
  def tenant(tenant: String): SequenceScope = SequenceScope(Some(tenant), None)

  /** The scope of an organization of a tenant. */
  def organization(tenant: String, organization: String): SequenceScope = SequenceScope(Some(tenant), Some(organization))
}
