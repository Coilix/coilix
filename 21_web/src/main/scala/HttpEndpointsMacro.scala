package dev.coilix.web

import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.common.TypeInfo
import dev.coilix.common.validation.Validator
import dev.coilix.security.AccessContext
import dev.coilix.security.AccessRule
import dev.coilix.security.AccessRules
import dev.coilix.security.Principal
import dev.coilix.security.PrincipalMapper
import dev.coilix.security.SecuredUser
import scala.quoted.Expr
import scala.quoted.Quotes
import scala.quoted.Type

/**
 * Derives [[dev.coilix.web.HttpEndpoints]] from the annotations of an [[dev.coilix.web.HttpApi]] trait: it first reads every
 * endpoint into an [[dev.coilix.web.EndpointPlan]] of plain data, then generates the code from the plans.
 */
private[web] object HttpEndpointsMacro {

  def derive[T: Type](using quotes: Quotes): Expr[HttpEndpoints[T]] = {
    val plans = plansOf[T]
    '{
      new HttpEndpoints[T] {
        override def endpoints(controller: T): List[Endpoint[?]] = {
          val rules = AccessRules.of[T]
          ${ Expr.ofList(plans.map(endpointOf[T](_, 'controller, 'rules))) }
        }
      }
    }
  }

  private def plansOf[T: Type](using quotes: Quotes): List[EndpointPlan] = {
    import quotes.reflect.*
    val owner  = TypeRepr.of[T].typeSymbol
    val prefix = textOf(owner, TypeRepr.of[HttpApi]).getOrElse(report.errorAndAbort(s"${owner.name} needs @HttpApi with its path"))
    val plans  = owner.declaredMethods.flatMap(method =>
      routeOf(method).map((verb, path) => planOf(TypeRepr.of[T], owner, method, verb, prefix, path))
    )
    checkRoutes(owner.name, plans)
    plans
  }

  private def planOf(using
    quotes:  Quotes
  )(
    trait_ : quotes.reflect.TypeRepr,
    owner:   quotes.reflect.Symbol,
    method:  quotes.reflect.Symbol,
    verb:    HttpMethod,
    prefix:  String,
    path:    String
  ): EndpointPlan = {
    import quotes.reflect.*
    val (types, result) = trait_.memberType(method) match {
      case MethodType(_, parameters, returned) => (parameters, returned)
      case returned                            => (Nil, returned)
    }
    val parameters      = method.paramSymss.flatten.filterNot(_.isTypeParam).zip(types).map((symbol, tpe) =>
      EndpointParameter(symbol.name, sourceOf(owner, method, symbol), tpe.asType)
    )
    val plan            = EndpointPlan(
      owner.name,
      method.name,
      verb,
      prefix,
      path,
      method.paramSymss.nonEmpty,
      parameters,
      result.asType,
      convertersOf(method).map(_.asType),
      convertersOf(owner).map(_.asType)
    )
    checkVariables(plan)
    plan
  }

  private def sourceOf(using
    quotes: Quotes
  )(
    owner:  quotes.reflect.Symbol,
    method: quotes.reflect.Symbol,
    symbol: quotes.reflect.Symbol
  ): ParameterSource = {
    import quotes.reflect.*
    def has(annotation:   TypeRepr): Boolean = symbol.annotations.exists(_.tpe <:< annotation)
    def named(annotation: TypeRepr): String  = textOf(symbol, annotation).filter(_.nonEmpty).getOrElse(symbol.name)
    if (has(TypeRepr.of[Path])) ParameterSource.FromPath(named(TypeRepr.of[Path]))
    else if (has(TypeRepr.of[Query])) ParameterSource.FromQuery(named(TypeRepr.of[Query]))
    else if (has(TypeRepr.of[Header])) ParameterSource.FromHeader(named(TypeRepr.of[Header]))
    else if (has(TypeRepr.of[Body])) ParameterSource.FromBody(has(TypeRepr.of[Valid]))
    else if (has(TypeRepr.of[Context])) ParameterSource.FromContext
    else report.errorAndAbort(
      s"Parameter ${symbol.name} of ${owner.name}.${method.name} needs @Path, @Query, @Header, @Body or @Context"
    )
  }

  private def endpointOf[T: Type](plan: EndpointPlan, controller: Expr[T], rules: Expr[Map[String, AccessRule]])(using
    Quotes
  ): Expr[Endpoint[?]] =
    plan.result match {
      case '[r] =>
        userTypeOf(plan).fold(principalEndpointOf[T, r](plan, controller, rules))(userEndpointOf[T, r](plan, controller, rules, _))
    }

  private def userEndpointOf[T: Type, R: Type](
    plan:       EndpointPlan,
    controller: Expr[T],
    rules:      Expr[Map[String, AccessRule]],
    user:       Type[?]
  )(using Quotes): Expr[Endpoint[?]] =
    user match {
      case '[u] =>
        val secured = Expr.summon[u <:< SecuredUser].getOrElse(notSecured[u](plan))
        val mapper  = need[TypeInfo[PrincipalMapper[u]]](plan, s"the user ${Type.show[u]}")
        '{
          Endpoint[u](
            ${ Expr(plan.api) },
            ${ Expr(plan.name) },
            ${ verbOf(plan.verb) },
            PathTemplate.of(${ Expr(plan.prefix) }, ${ Expr(plan.path) }),
            $rules.getOrElse(${ Expr(plan.name) }, AccessRule.authenticated),
            (context: RequestContext, beans: WebBeans) => EndpointSupport.subject[u](context, beans)(using $mapper),
            (user: u)                                  => $secured(user),
            (call: EndpointCall, user: Option[u])      =>
              EndpointSupport.run[R](call)(${ chained[R](plan, plan.parameters, Nil, Some('user), 'call, controller) })(
                ${ respondOf[R](plan, 'call) }
              ),
            List($mapper)
          )
        }
    }

  private def principalEndpointOf[T: Type, R: Type](
    plan:       EndpointPlan,
    controller: Expr[T],
    rules:      Expr[Map[String, AccessRule]]
  )(using
    Quotes
  ): Expr[Endpoint[?]] =
    '{
      Endpoint[SecuredUser](
        ${ Expr(plan.api) },
        ${ Expr(plan.name) },
        ${ verbOf(plan.verb) },
        PathTemplate.of(${ Expr(plan.prefix) }, ${ Expr(plan.path) }),
        $rules.getOrElse(${ Expr(plan.name) }, AccessRule.authenticated),
        (context: RequestContext, beans: WebBeans)   => EndpointSupport.principalSubject(context, beans),
        (user: SecuredUser)                          => user,
        (call: EndpointCall, _: Option[SecuredUser]) =>
          EndpointSupport.run[R](call)(${ chained[R](plan, plan.parameters, Nil, None, 'call, controller) })(
            ${ respondOf[R](plan, 'call) }
          )
      )
    }

  /** The type of the user the endpoint takes with `@Context`, without its `Option`, on which its access rule is decided. */
  private def userTypeOf(plan: EndpointPlan)(using quotes: Quotes): Option[Type[?]] = {
    import quotes.reflect.*
    val users = plan.parameters.filter(_.source == ParameterSource.FromContext).flatMap(parameter =>
      parameter.tpe match {
        case '[t] if mapped[t] =>
          Some(Type.of[t] match {
            case '[Option[a]] => TypeRepr.of[a]
            case _            => TypeRepr.of[t]
          })
        case _                 => None
      }
    )
    users.foldLeft(List.empty[TypeRepr])((found, user) => if (found.exists(_ =:= user)) found else found :+ user) match {
      case Nil         => None
      case user :: Nil => Some(user.asType)
      case several     =>
        report.errorAndAbort(
          List(
            s"${plan.where} takes users of several types (${several.map(_.show).mkString(", ")}) with @Context,",
            "but its access rule is decided on one type of user: take one of them"
          ).mkString(" ")
        )
    }
  }

  private def notSecured[U: Type](plan: EndpointPlan)(using quotes: Quotes): Nothing =
    quotes.reflect.report.errorAndAbort(
      List(
        s"${plan.where} takes ${Type.show[U]} with @Context, which decides its access rule, so ${Type.show[U]} must extend",
        "SecuredUser with the roles and grants of the user"
      ).mkString(" ")
    )

  private def chained[R: Type](
    plan:       EndpointPlan,
    remaining:  List[EndpointParameter],
    arguments:  List[Expr[?]],
    user:       Option[Expr[Option[?]]],
    call:       Expr[EndpointCall],
    controller: Expr[?]
  )(using quotes: Quotes): Expr[EitherIO[HttpProblem, R]] = {
    import quotes.reflect.*
    remaining match {
      case Nil               =>
        val invoked = Select.unique(controller.asTerm, plan.name)
        val applied = if (plan.withParentheses) invoked.appliedToArgs(arguments.reverse.map(_.asTerm)) else invoked
        '{ EndpointSupport.invoke[R](${ applied.asExprOf[R] }) }
      case parameter :: rest =>
        parameter.tpe match {
          case '[t] =>
            '{
              ${ decoderOf[t](plan, parameter, user, call) }.flatMap((value: t) =>
                ${ chained[R](plan, rest, 'value :: arguments, user, call, controller) }
              )
            }
        }
    }
  }

  private def decoderOf[A: Type](
    plan:      EndpointPlan,
    parameter: EndpointParameter,
    user:      Option[Expr[Option[?]]],
    call:      Expr[EndpointCall]
  )(using Quotes): Expr[EitherIO[HttpProblem, A]] =
    (parameter.source, user) match {
      case (ParameterSource.FromContext, Some(found)) if mapped[A] =>
        Type.of[A] match {
          case '[Option[a]] => '{ EndpointSupport.read(Right(${ found.asExprOf[Option[a]] })) }.asExprOf[EitherIO[HttpProblem, A]]
          case _            => '{ EndpointSupport.read(${ found.asExprOf[Option[A]] }.toRight(HttpProblem.unauthenticated)) }
        }
      case _                                                       => '{ EndpointSupport.read(${ pureDecoderOf[A](plan, parameter, call) }) }
    }

  private def mapped[A: Type](using Quotes): Boolean =
    Type.of[A] match {
      case '[Principal] | '[Option[Principal]] | '[AccessContext] | '[RequestContext] => false
      case _                                                                          => true
    }

  private def pureDecoderOf[A: Type](plan: EndpointPlan, parameter: EndpointParameter, call: Expr[EndpointCall])(using
    Quotes
  ): Expr[Either[HttpProblem, A]] =
    parameter.source match {
      case ParameterSource.FromPath(name)   =>
        '{ EndpointSupport.path[A]($call, ${ Expr(name) })(using ${ need[ParamDecoder[A]](plan, name) }) }
      case ParameterSource.FromQuery(name)  => queryOf[A](plan, name, call)
      case ParameterSource.FromHeader(name) => headerOf[A](plan, name, call)
      case ParameterSource.FromBody(valid)  => bodyOf[A](plan, valid, call)
      case ParameterSource.FromContext      => contextOf[A](plan, parameter.name, call)
    }

  private def queryOf[A: Type](plan: EndpointPlan, name: String, call: Expr[EndpointCall])(using
    Quotes
  ): Expr[Either[HttpProblem, A]] =
    Type.of[A] match {
      case '[Option[a]] =>
        '{ EndpointSupport.queryOption[a]($call, ${ Expr(name) })(using ${ need[ParamDecoder[a]](plan, name) }) }
          .asExprOf[Either[HttpProblem, A]]
      case '[List[a]]   =>
        '{ EndpointSupport.queryList[a]($call, ${ Expr(name) })(using ${ need[ParamDecoder[a]](plan, name) }) }
          .asExprOf[Either[HttpProblem, A]]
      case _            => '{ EndpointSupport.query[A]($call, ${ Expr(name) })(using ${ need[ParamDecoder[A]](plan, name) }) }
    }

  private def headerOf[A: Type](plan: EndpointPlan, name: String, call: Expr[EndpointCall])(using
    Quotes
  ): Expr[Either[HttpProblem, A]] =
    Type.of[A] match {
      case '[Option[a]] =>
        '{ EndpointSupport.headerOption[a]($call, ${ Expr(name) })(using ${ need[ParamDecoder[a]](plan, name) }) }
          .asExprOf[Either[HttpProblem, A]]
      case _            => '{ EndpointSupport.header[A]($call, ${ Expr(name) })(using ${ need[ParamDecoder[A]](plan, name) }) }
    }

  private def bodyOf[A: Type](plan: EndpointPlan, valid: Boolean, call: Expr[EndpointCall])(using
    Quotes
  ): Expr[Either[HttpProblem, A]] = {
    val reader = need[BodyReader[A]](plan, "the body")
    if (valid) '{ EndpointSupport.validBody[A]($call)(using $reader, ${ need[Validator[A]](plan, "the body") }) }
    else '{ EndpointSupport.body[A]($call)(using $reader) }
  }

  private def contextOf[A: Type](plan: EndpointPlan, name: String, call: Expr[EndpointCall])(using
    quotes: Quotes
  ): Expr[Either[HttpProblem, A]] = {
    import quotes.reflect.*
    val expression: Expr[Either[HttpProblem, ?]] = Type.of[A] match {
      case '[Principal]         => '{ EndpointSupport.principal($call) }
      case '[Option[Principal]] => '{ EndpointSupport.principalOption($call) }
      case '[AccessContext]     => '{ EndpointSupport.access($call) }
      case '[RequestContext]    => '{ EndpointSupport.context($call) }
      case _                    => report.errorAndAbort(s"@Context parameter $name of ${plan.where} has no value in the context")
    }
    expression.asExprOf[Either[HttpProblem, A]]
  }

  private def respondOf[R: Type](plan: EndpointPlan, call: Expr[EndpointCall])(using
    quotes: Quotes
  ): Expr[R => IO[HttpResponse]] = {
    import quotes.reflect.*
    val responder: Expr[?] = Type.of[R] match {
      case '[EitherIO[e, Response[a]]] =>
        '{ (result: EitherIO[e, Response[a]]) =>
          EndpointSupport.either[e, a]($call, result, ${ handlingOf[e](plan, call) })(using
            ${ need[BodyWriter[a]](plan, "the response") }
          )
        }
      case '[IO[Response[a]]]          =>
        '{ (result: IO[Response[a]]) =>
          EndpointSupport.response[a]($call, result)(using ${ need[BodyWriter[a]](plan, "the response") })
        }
      case '[IO[Unit]]                 => '{ (result: IO[Unit]) => EndpointSupport.unit($call, result) }
      case '[IO[a]]                    =>
        '{ (result: IO[a]) => EndpointSupport.value[a]($call, result)(using ${ need[BodyWriter[a]](plan, "the response") }) }
      case _                           =>
        report.errorAndAbort(s"${plan.where} must return EitherIO[E, Response[A]], IO[Response[A]], IO[A] or IO[Unit]")
    }
    responder.asExprOf[R => IO[HttpResponse]]
  }

  private def handlingOf[E: Type](plan: EndpointPlan, call: Expr[EndpointCall])(using quotes: Quotes): Expr[ErrorHandling[E]] = {
    import quotes.reflect.*
    val converters = plan.converters.map(converterOf[E](plan, _, call)) ++
      plan.apiConverters.filter(converts[E]).map(converterOf[E](plan, _, call))
    val known      = TypeRepr.of[E] <:< TypeRepr.of[HttpError]
    if (converters.isEmpty && !known && !(TypeRepr.of[E] =:= TypeRepr.of[Nothing])) {
      report.errorAndAbort(
        s"${plan.where} returns errors of type ${TypeRepr.of[E].show} that nothing answers: make it an HttpError or add @ErrorConverter"
      )
    }
    val own: Expr[Option[E => HttpProblem]] =
      if (known) '{ Some((error: E) => ${ 'error.asExprOf[HttpError] }.problem) } else '{ None }
    '{ ErrorHandling[E](${ Expr.ofList(converters) }, $own) }
  }

  private def converts[E: Type](converter: Type[?])(using quotes: Quotes): Boolean = {
    import quotes.reflect.*
    converter match {
      case '[c] => TypeRepr.of[c] <:< TypeRepr.of[HttpErrorConverter[E]]
    }
  }

  private def converterOf[E: Type](plan: EndpointPlan, converter: Type[?], call: Expr[EndpointCall])(using
    quotes: Quotes
  ): Expr[HttpErrorConverter[E]] = {
    import quotes.reflect.*
    converter match {
      case '[c] =>
        if (!(TypeRepr.of[c] <:< TypeRepr.of[HttpErrorConverter[E]])) {
          report.errorAndAbort(s"@ErrorConverter[${TypeRepr.of[c].show}] of ${plan.where} does not convert ${TypeRepr.of[E].show}")
        }
        val tag = Expr.summon[TypeInfo[c]].getOrElse(report.errorAndAbort(s"No TypeInfo for ${TypeRepr.of[c].show}"))
        '{ $call.beans.bean[c](using $tag) }.asExprOf[HttpErrorConverter[E]]
    }
  }

  private def convertersOf(using quotes: Quotes)(symbol: quotes.reflect.Symbol): List[quotes.reflect.TypeRepr] = {
    import quotes.reflect.*
    val annotation = TypeRepr.of[ErrorConverter[?]].typeSymbol
    symbol.annotations.map(_.tpe).collect {
      case AppliedType(constructor, List(converter)) if constructor.typeSymbol == annotation => converter
    }
  }

  private def need[A: Type](plan: EndpointPlan, what: String)(using quotes: Quotes): Expr[A] = {
    import quotes.reflect.*
    Expr.summon[A].getOrElse(report.errorAndAbort(s"${plan.where} needs a given ${TypeRepr.of[A].show} for $what"))
  }

  private def verbOf(verb: HttpMethod)(using Quotes): Expr[HttpMethod] =
    verb match {
      case HttpMethod.Get     => '{ HttpMethod.Get }
      case HttpMethod.Post    => '{ HttpMethod.Post }
      case HttpMethod.Put     => '{ HttpMethod.Put }
      case HttpMethod.Patch   => '{ HttpMethod.Patch }
      case HttpMethod.Delete  => '{ HttpMethod.Delete }
      case HttpMethod.Options => '{ HttpMethod.Options }
      case HttpMethod.Head    => '{ HttpMethod.Head }
    }

  private def routeOf(using quotes: Quotes)(method: quotes.reflect.Symbol): Option[(HttpMethod, String)] = {
    import quotes.reflect.*
    List(
      HttpMethod.Get    -> TypeRepr.of[Get],
      HttpMethod.Post   -> TypeRepr.of[Post],
      HttpMethod.Put    -> TypeRepr.of[Put],
      HttpMethod.Patch  -> TypeRepr.of[Patch],
      HttpMethod.Delete -> TypeRepr.of[Delete]
    ).collectFirst {
      case (verb, annotation) if method.annotations.exists(_.tpe <:< annotation) => verb -> textOf(method, annotation).getOrElse("")
    }
  }

  private def textOf(using quotes: Quotes)(symbol: quotes.reflect.Symbol, annotation: quotes.reflect.TypeRepr): Option[String] = {
    import quotes.reflect.*
    symbol.annotations.find(_.tpe <:< annotation).flatMap {
      case Apply(_, List(Literal(StringConstant(text))))              => Some(text)
      case Apply(_, List(NamedArg(_, Literal(StringConstant(text))))) => Some(text)
      case _                                                          => None
    }
  }

  private def checkVariables(plan: EndpointPlan)(using quotes: Quotes): Unit = {
    import quotes.reflect.*
    val variables  = PathTemplate.of(plan.prefix, plan.path).variables
    val parameters = plan.parameters.collect { case EndpointParameter(_, ParameterSource.FromPath(name), _) => name }
    if (variables.toSet != parameters.toSet) {
      report.errorAndAbort(
        s"The path variables of ${plan.where} (${variables.mkString(", ")}) do not match its @Path parameters (${parameters.mkString(", ")})"
      )
    }
  }

  private def checkRoutes(owner: String, plans: List[EndpointPlan])(using quotes: Quotes): Unit = {
    import quotes.reflect.*
    val repeated   = plans.groupBy(plan => s"${plan.verb.name} ${PathTemplate.of(plan.prefix, plan.path)}").collect {
      case (route, same) if same.size > 1 => s"$route (${same.map(_.name).mkString(", ")})"
    }
    val overloaded = plans.groupBy(_.name).collect { case (name, same) if same.size > 1 => name }
    if (repeated.nonEmpty) report.errorAndAbort(s"$owner serves a route more than once: ${repeated.mkString("; ")}")
    if (overloaded.nonEmpty) report.errorAndAbort(s"$owner has overloaded endpoint methods: ${overloaded.mkString(", ")}")
  }
}
