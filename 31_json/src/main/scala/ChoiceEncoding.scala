package dev.coilix.json

/** How the cases of a [[dev.coilix.json.JsonPlan.Choice]] are told apart. */
private[json] enum ChoiceEncoding {

  /** An object with one field named after the case. */
  case Wrapped

  /** The fields of the case with the field `field` naming it; `key` plans the enum of a typed discriminator. */
  case Field(field: String, key: Option[JsonPlan])
}
