package dev.coilix.common
package proto

/** A message or an enum of a `.proto` file, as a [[dev.coilix.common.proto.ProtoCodec]] describes the type it writes. */
enum ProtoDefinition {

  /**
   * A message with its fields.
   *
   * @param name
   *   the name of the message
   * @param fields
   *   the fields, each as `number`, `name` and the type with its label, such as `repeated string`
   * @param oneOf
   *   whether the fields are the cases of one `oneof`, as for an enum with fields
   */
  case Message(name: String, fields: List[(Int, String, String)], oneOf: Boolean)

  /**
   * An enum with its values.
   *
   * @param name
   *   the name of the enum
   * @param values
   *   the values, each as `number` and `name`
   */
  case Enumeration(name: String, values: List[(Int, String)])

  /** The name of the message or the enum. */
  def name: String

  /** The text of the definition in a `.proto` file. */
  def render: String =
    this match {
      case Message(name, fields, false) =>
        block(s"message $name", fields.map((number, field, kind) => s"  $kind $field = $number;"))
      case Message(name, fields, true)  =>
        block(
          s"message $name",
          List("  oneof value {") ++ fields.map((number, field, kind) => s"    $kind $field = $number;") ++ List("  }")
        )
      case Enumeration(name, values)    => block(s"enum $name", values.map((number, value) => s"  $value = $number;"))
    }

  private def block(header: String, lines: List[String]): String = (s"$header {" :: lines ++ List("}")).mkString("\n")
}
