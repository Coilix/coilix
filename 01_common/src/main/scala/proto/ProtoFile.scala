package dev.coilix.common
package proto

/**
 * The text of a `.proto` file with the messages and enums of some codecs, for services written in other languages:
 *
 * ```scala
 * ProtoFile.render("shop.cache", ProtoCodec[InvalidateCache], ProtoCodec[Priority])
 * ```
 */
object ProtoFile {

  /** A `proto3` file in `packageName` with every message and enum the codecs need, each once, with the imports they use. */
  def render(packageName: String, codecs: ProtoCodec[?]*): String = {
    val definitions = codecs.toList.flatMap(_.definitions).distinctBy(_.name)
    val wellKnown   =
      List("google.protobuf.Timestamp" -> "timestamp", "google.protobuf.Duration" -> "duration", "google.protobuf.Empty" -> "empty")
    val text        = definitions.map(_.render).mkString("\n\n")
    val imports     = wellKnown.collect { case (kind, file) if text.contains(kind) => s"""import "google/protobuf/$file.proto";""" }
    (List("""syntax = "proto3";""", "", s"package $packageName;", "") ++ imports.flatMap(List(_)) ++
      (if (imports.isEmpty) Nil else List(""))                        ++ List(text, ""))
      .mkString("\n")
  }
}
