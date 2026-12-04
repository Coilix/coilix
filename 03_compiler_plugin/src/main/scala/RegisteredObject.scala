package dev.coilix.compiler

/**
 * An object annotated with `@Registered`, as the phase `registered` writes it down.
 *
 * @param binaryName
 *   the binary name of the class of the object, such as `com.example.Outer$Inner$`, from which a registry loads its instance
 * @param name
 *   the key given in the annotation, when it has one
 */
case class RegisteredObject(binaryName: String, name: Option[String])
