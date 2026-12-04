package dev.coilix.common
package registry

/**
 * An object annotated with `@Registered`, as the Coilix compiler plugin wrote it down.
 *
 * @param binaryName
 *   the binary name of the class of the object, such as `com.example.Outer$Inner$`
 * @param name
 *   the key given in the annotation, when it has one
 */
case class RegisteredObject(binaryName: String, name: Option[String]) {

  /** The simple name of the object, such as `Inner`. */
  def simpleName: String = binaryName.stripSuffix("$").split('.').last.split('$').last
}
