package dev.coilix.entity

/** Which counter of a [[dev.coilix.entity.Sequence]] a number comes from. */
enum SequenceScopeKind {

  /** One counter for the whole application. */
  case Global

  /** One counter for each tenant. */
  case PerTenant

  /** One counter for each organization. */
  case PerOrganization
}
