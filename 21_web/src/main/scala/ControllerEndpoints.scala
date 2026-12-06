package dev.coilix.web

import scala.util.Try

/**
 * Finds the endpoints of a controller: for every trait it implements, the [[dev.coilix.web.HttpEndpoints]] that
 * `derives HttpEndpoints` put into the companion of the trait.
 */
private[web] object ControllerEndpoints {

  /** The endpoints the controller serves, or why it serves none. */
  def of(controller: AnyRef, controllerClass: Class[?]): Either[String, List[Endpoint[?]]] = {
    val derived = traitsOf(controllerClass).flatMap(endpointsOf)
    if (derived.isEmpty) Left(s"Controller ${controllerClass.getName} implements no trait with @HttpApi that derives HttpEndpoints")
    else Right(derived.flatMap(_.endpoints(controller)))
  }

  private def traitsOf(type_ : Class[?]): List[Class[?]] =
    (Option(type_.getSuperclass).toList ++ type_.getInterfaces.toList).flatMap(parent =>
      (if (parent.isInterface) List(parent) else Nil) ++ traitsOf(parent)
    ).distinct

  private def endpointsOf(api: Class[?]): Option[HttpEndpoints[AnyRef]] =
    Try(Class.forName(s"${api.getName}$$", true, api.getClassLoader)).toOption.flatMap { companion =>
      val module = moduleOf(companion)
      module.flatMap(instance =>
        companion.getMethods.toList
          .find(method => method.getParameterCount == 0 && classOf[HttpEndpoints[?]].isAssignableFrom(method.getReturnType))
          .map(method => endpointsFrom(method.invoke(instance)))
      )
    }

  /** The single instance of a companion object, read from its static `MODULE$` field, which needs no receiver. */
  @SuppressWarnings(Array("org.wartremover.warts.Null"))
  private def moduleOf(companion: Class[?]): Option[AnyRef] = Try(companion.getField("MODULE$").get(null)).toOption

  /** The derived endpoints as served by any controller; the trait of the companion guarantees their controller type. */
  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def endpointsFrom(value: AnyRef): HttpEndpoints[AnyRef] = value.asInstanceOf[HttpEndpoints[AnyRef]]
}
