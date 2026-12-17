package dev.coilix.entity

/**
 * A field of a document as a store sees it: its name in the document, what it holds and, for objects, its fields.
 *
 * @param indexed
 *   whether queries can compare the field; a field that is only read is kept but not indexed
 * @param fields
 *   the fields of an [[dev.coilix.entity.FieldKind.Object]] or a [[dev.coilix.entity.FieldKind.Nested]] field
 * @param settings
 *   the settings beyond its kind, such as the format of a date
 */
case class DocumentField(
  name:     String,
  kind:     FieldKind,
  indexed:  Boolean             = true,
  fields:   List[DocumentField] = Nil,
  settings: List[FieldSetting]  = Nil
)
