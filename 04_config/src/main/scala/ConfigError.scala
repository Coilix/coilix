package dev.coilix.config

import dev.coilix.common.i18n.Message
import dev.coilix.common.i18n.Translatable

/**
 * A predictable reason why a configuration value cannot be read, bound or loaded.
 *
 * It is the left side of the reading methods of [[dev.coilix.config.ConfigTree]], [[dev.coilix.config.ScalarReader]],
 * [[dev.coilix.config.ConfigBinder]], [[dev.coilix.config.EnvironmentLoader]] and of the `Either` methods of
 * [[dev.coilix.config.Environment]] and [[dev.coilix.config.ComponentProvider]]. The caller decides what to do with it: the
 * boot module wraps it in its own startup error, and the throwing methods such as [[dev.coilix.config.Environment.bind]] throw
 * its [[dev.coilix.config.ConfigError.exception]].
 */
enum ConfigError extends Translatable {

  /**
   * A configuration file is not valid in its format.
   *
   * @param source
   *   the location of the file
   * @param reason
   *   the problem reported by the parser
   */
  case Unparsable(source: String, reason: String)

  /**
   * A substitution such as `${other.key}` refers to a key that no source defines.
   *
   * @param reason
   *   the problem reported by the configuration library
   */
  case Unresolved(reason: String)

  /**
   * The value at a path has a different shape than the one that was read, for example a section read as a number.
   *
   * @param path
   *   the configuration path
   * @param reason
   *   the problem reported by the configuration library
   */
  case Unreadable(path: String, reason: String)

  /**
   * A required value is not set.
   *
   * @param path
   *   the configuration path
   * @param target
   *   the type the value was bound to
   */
  case Missing(path: String, target: Class[?])

  /**
   * The [[dev.coilix.config.ScalarReader]] cannot read the requested type.
   *
   * @param path
   *   the configuration path
   * @param target
   *   the requested type
   */
  case UnsupportedScalar(path: String, target: Class[?])

  /**
   * The value at a path cannot be bound to the requested type, for example a single value bound to a class.
   *
   * @param path
   *   the configuration path
   * @param target
   *   the requested type
   */
  case UnsupportedTarget(path: String, target: Class[?])

  /**
   * The requested collection type is none of `List`, `Vector` and `Set` or their supertypes.
   *
   * @param path
   *   the configuration path
   * @param collection
   *   the requested collection class
   */
  case UnsupportedCollection(path: String, collection: Class[?])

  /**
   * A value type or an enum rejects the configured value.
   *
   * @param path
   *   the configuration path
   * @param target
   *   the value type or enum
   * @param reason
   *   why the value is rejected
   */
  case InvalidValue(path: String, target: Class[?], reason: String)

  /**
   * The class named by a `class` key cannot be loaded.
   *
   * @param path
   *   the path of the section with the `class` key
   * @param className
   *   the configured class name
   */
  case UnknownClass(path: String, className: String)

  /**
   * The class named by a `class` key does not extend the requested type.
   *
   * @param path
   *   the path of the section with the `class` key
   * @param configured
   *   the configured class
   * @param target
   *   the requested type
   */
  case IncompatibleClass(path: String, configured: Class[?], target: Class[?])

  /**
   * A section is bound to a trait or an abstract class without a `class` key.
   *
   * @param path
   *   the configuration path
   * @param target
   *   the abstract type
   */
  case AbstractTarget(path: String, target: Class[?])

  /**
   * The class bound from a section has several public constructors and none of them is marked `@Autowired`.
   *
   * @param path
   *   the configuration path
   * @param target
   *   the class
   */
  case AmbiguousConstructor(path: String, target: Class[?])

  /**
   * The constructor of the class bound from a section throws.
   *
   * @param path
   *   the configuration path
   * @param target
   *   the class
   * @param cause
   *   the exception thrown by the constructor
   */
  case CreationFailed(path: String, target: Class[?], cause: Throwable)

  /**
   * The value read by [[dev.coilix.config.Environment.lookup]] has a different type than the requested one.
   *
   * @param path
   *   the configuration path
   * @param actual
   *   the class of the value
   * @param target
   *   the requested type
   */
  case TypeMismatch(path: String, actual: Class[?], target: Class[?])

  /** The message of this error from [[dev.coilix.config.ConfigMessages]], with the path and types as arguments. */
  override def text: Message =
    this match {
      case error: Unparsable            => ConfigMessages.unparsable(error)
      case error: Unresolved            => ConfigMessages.unresolved(error)
      case error: Unreadable            => ConfigMessages.unreadable(error)
      case error: Missing               => ConfigMessages.missing(error)
      case error: UnsupportedScalar     => ConfigMessages.unsupportedScalar(error)
      case error: UnsupportedTarget     => ConfigMessages.unsupportedTarget(error)
      case error: UnsupportedCollection => ConfigMessages.unsupportedCollection(error)
      case error: InvalidValue          => ConfigMessages.invalidValue(error)
      case error: UnknownClass          => ConfigMessages.unknownClass(error)
      case error: IncompatibleClass     => ConfigMessages.incompatibleClass(error)
      case error: AbstractTarget        => ConfigMessages.abstractTarget(error)
      case error: AmbiguousConstructor  => ConfigMessages.ambiguousConstructor(error)
      case error: CreationFailed        => ConfigMessages.creationFailed(error)
      case error: TypeMismatch          => ConfigMessages.typeMismatch(error)
    }

  /** The description of this error, naming the configuration path and what was expected: the English text of `text`. */
  def message: String = text.default

  def exception: ConfigurationException = ConfigurationException(message)
}

/** Throwing a [[dev.coilix.config.ConfigError]] for callers that cannot handle it. */
object ConfigError {

  extension [A](result: Either[ConfigError, A]) {

    /** The value of `result`, throwing the [[dev.coilix.config.ConfigError.exception]] of an error. */
    def orThrow: A = result.fold(error => throw error.exception, identity)
  }
}
