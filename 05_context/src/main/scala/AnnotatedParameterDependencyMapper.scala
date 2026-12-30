package dev.coilix.context

import dev.coilix.annotation.Qualifier
import dev.coilix.annotation.Value
import dev.coilix.common.GenericType
import dev.coilix.config.ValueExpression
import java.lang.reflect.Parameter

/**
 * Maps a parameter annotated with `@Value` to a [[dev.coilix.context.Dependency.Value]], and any other parameter by its type with
 * the [[dev.coilix.context.DependencyTypeMapper]]. A required bean parameter annotated with `@Qualifier` becomes a
 * [[dev.coilix.context.Dependency.Named]]; on an `Option[T]` or collection parameter `@Qualifier` is rejected with
 * [[dev.coilix.context.UnsupportedDependencyTypeException]].
 *
 * A bean type must be fully known: a type variable that the declaring class or method leaves unbound, such as `F` in
 * `SqlRepository[F[_]](sync: Sync[F])`, and a type argument that is a class with several type parameters, which is how the JVM
 * keeps a type lambda such as `[A] =>> Either[String, A]`, are rejected with
 * [[dev.coilix.context.UnsupportedDependencyTypeException]]. This is the default
 * [[dev.coilix.context.ParameterDependencyMapper]].
 */
case class AnnotatedParameterDependencyMapper(typeMapper: DependencyTypeMapper) extends ParameterDependencyMapper {

  override def map(parameter: Parameter): Dependency =
    Option(parameter.getAnnotation(classOf[Value])).fold(qualified(
      parameter,
      checked(parameter, typeMapper.map(parameter.getParameterizedType))
    ))(value => Dependency.Value(ValueExpression.parse(value.value), parameter.getParameterizedType))

  private def qualified(parameter: Parameter, dependency: Dependency): Dependency =
    (Option(parameter.getAnnotation(classOf[Qualifier])), dependency) match {
      case (None, _)                                        => dependency
      case (Some(qualifier), Dependency.Required(beanType)) => Dependency.Named(qualifier.value, beanType)
      case (Some(_), _)                                     =>
        throw UnsupportedDependencyTypeException(
          List(
            s"${describe(parameter)} has @Qualifier, which selects one bean, but its type is not a single bean.",
            "Remove @Qualifier or inject the bean directly"
          ).mkString(" ")
        )
    }

  private def checked(parameter: Parameter, dependency: Dependency): Dependency = {
    beanTypeOf(dependency).foreach(beanType => check(parameter, beanType))
    dependency
  }

  private def beanTypeOf(dependency: Dependency): Option[GenericType] =
    dependency match {
      case Dependency.Required(beanType)   => Some(beanType)
      case Dependency.Named(_, beanType)   => Some(beanType)
      case Dependency.Optional(beanType)   => Some(beanType)
      case Dependency.Deferred(beanType)   => Some(beanType)
      case Dependency.Collection(beanType) => Some(beanType)
      case Dependency.Value(_, _)          => None
    }

  private def check(parameter: Parameter, beanType: GenericType): Unit = {
    beanType.variables.headOption.foreach(variable => throw unbound(parameter, beanType, variable))
    lossyArgument(beanType).foreach(argument       => throw lossy(parameter, beanType, argument))
  }

  private def lossyArgument(beanType: GenericType): Option[Class[?]] =
    beanType match {
      case GenericType.Concrete(_, arguments) =>
        arguments.flatMap(rawConstructor).headOption.orElse(arguments.flatMap(lossyArgument).headOption)
      case _                                  => None
    }

  private def rawConstructor(argument: GenericType): Option[Class[?]] =
    argument match {
      case GenericType.Concrete(raw, Nil) if raw.getTypeParameters.length > 1 => Some(raw)
      case _                                                                  => None
    }

  private def unbound(parameter: Parameter, beanType: GenericType, variable: String): UnsupportedDependencyTypeException =
    UnsupportedDependencyTypeException(
      List(
        s"${describe(parameter)} has type $beanType with the unbound type variable $variable.",
        "Declare the bean through a @Bean method with a concrete type instead"
      ).mkString(" ")
    )

  private def lossy(parameter: Parameter, beanType: GenericType, argument: Class[?]): UnsupportedDependencyTypeException =
    UnsupportedDependencyTypeException(
      List(
        s"${describe(parameter)} has type $beanType, whose argument ${argument.getName} takes ${argument.getTypeParameters.length}",
        "type parameters. It is probably a type lambda or a partially applied type, which the JVM keeps only as its class.",
        "Declare a named class for it"
      ).mkString(" ")
    )

  private def describe(parameter: Parameter): String =
    s"Parameter ${parameter.getName} of ${parameter.getDeclaringExecutable.getDeclaringClass.getName}.${executableName(parameter)}"

  private def executableName(parameter: Parameter): String =
    parameter.getDeclaringExecutable match {
      case _: java.lang.reflect.Constructor[?] => "<init>"
      case method => method.getName
    }
}
