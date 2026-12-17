package dev.coilix.entity

/** A setting of a field of a document beyond its kind, read from an annotation of the field. */
enum FieldSetting {

  /** The formats a date is read in, such as `yyyy-MM-dd HH:mm||epoch_millis`; from [[dev.coilix.entity.DateFormat]]. */
  case DateFormat(pattern: String)

  /** The analyzer of a text searched by its words, such as `polish`; from [[dev.coilix.entity.Analyzer]]. */
  case Analyzer(name: String)

  /** The longest keyword that is indexed; from [[dev.coilix.entity.IgnoreAbove]]. */
  case IgnoreAbove(length: Int)

  /** Settings of the store written as they are, a JSON object; from [[dev.coilix.entity.FieldMapping]]. */
  case Native(json: String)
}
