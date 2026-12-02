### Added

- Enums with an `@EnumOther` case are written and read by name like other `@Enumerated` enums; a name no case has becomes that case (COILIX-00043).
- New module `coilix-json` on circe: `derives JsonObject`, `derives EncoderObject` and `derives DecoderObject` give a type the circe `Encoder` and `Decoder` it needs, also for its `Option`, `List`, `Vector`, `Set`, `Seq` and `Map[String, _]`. A case class is an object of its fields, a `@ValueType` its inner value read through its constructor, an enum without parameters the name of its case (with `@Enumerated` and `@EnumName` as in the configuration), a sealed trait or an enum with parameters an object named after its case, and an `EditOption` `null`, `{"value":null}` or `{"value":...}`. A type with a `Secret` field can only be read, and a field without a codec stops the compilation with its path (COILIX-00024).
- A missing field with a default value is read as its default (COILIX-00042).
