package dev.coilix.compiler

import dotty.tools.dotc.CompilationUnit
import dotty.tools.dotc.ast.tpd
import dotty.tools.dotc.core.Constants.Constant
import dotty.tools.dotc.core.Contexts.Context
import dotty.tools.dotc.core.Contexts.ctx
import dotty.tools.dotc.core.Flags
import dotty.tools.dotc.core.Symbols.NoSymbol
import dotty.tools.dotc.core.Symbols.Symbol
import dotty.tools.dotc.core.Symbols.getClassIfDefined
import dotty.tools.dotc.plugins.PluginPhase
import dotty.tools.dotc.report
import dotty.tools.io.AbstractFile
import java.nio.charset.StandardCharsets
import scala.util.Using

/**
 * The compiler phase `registered`, which runs after type checking and writes for each object annotated with
 * `dev.coilix.annotation.Registered` the file `META-INF/coilix/registered/<binary name of the object>` to the output of the
 * compilation, holding the key given in the annotation or nothing. The annotation on a class or a trait is a compilation
 * error, because a registry holds instances that already exist. Without the annotation on the classpath the phase does
 * nothing.
 */
final class RegisteredPhase extends PluginPhase {
  override def phaseName: String = "registered"

  override def runsAfter: Set[String] = Set("typer")

  override def runsBefore: Set[String] = Set("pickler")

  override def runOn(units: List[CompilationUnit])(using Context): List[CompilationUnit] = {
    val annotation = getClassIfDefined(RegisteredPhase.AnnotationName)
    if (annotation != NoSymbol) units.filterNot(_.isJava).foreach(unit => record(unit, annotation))
    units
  }

  private def record(unit: CompilationUnit, annotation: Symbol)(using Context): Unit =
    RegisteredPhase.annotatedIn(unit.tpdTree, annotation).foreach(definition => registerOrReject(definition, annotation))

  private def registerOrReject(definition: tpd.TypeDef, annotation: Symbol)(using Context): Unit = {
    val symbol = definition.symbol
    if (symbol.is(Flags.ModuleClass)) write(RegisteredObject(symbol.asClass.binaryClassName, nameOf(symbol, annotation)))
    else report.error(s"@Registered marks objects only, not ${symbol.showKind} ${symbol.name}", definition.srcPos)
  }

  private def nameOf(symbol: Symbol, annotation: Symbol)(using Context): Option[String] =
    symbol.getAnnotation(annotation).flatMap(found =>
      found.arguments.collectFirst {
        case tpd.NamedArg(_, tpd.Literal(Constant(text: String))) if text.nonEmpty => text
        case tpd.Literal(Constant(text: String)) if text.nonEmpty                  => text
      }
    )

  private def write(registered: RegisteredObject)(using Context): Unit = {
    val directory =
      List("META-INF", "coilix", "registered").foldLeft[AbstractFile](ctx.settings.outputDir.value)(_.subdirectoryNamed(_))
    val file      = directory.fileNamed(registered.binaryName)
    Using.resource(file.output)(_.write(registered.name.getOrElse("").getBytes(StandardCharsets.UTF_8)))
  }
}

/** Finding the annotated definitions. */
object RegisteredPhase {

  /** The fully qualified name of the annotation. */
  val AnnotationName: String = "dev.coilix.annotation.Registered"

  private def annotatedIn(tree: tpd.Tree, annotation: Symbol)(using Context): List[tpd.TypeDef] =
    Collector(annotation)(Nil, tree).sortBy(_.span.start)

  private final class Collector(annotation: Symbol) extends tpd.TreeAccumulator[List[tpd.TypeDef]] {
    override def apply(found: List[tpd.TypeDef], tree: tpd.Tree)(using Context): List[tpd.TypeDef] =
      tree match {
        case definition: tpd.TypeDef if definition.isClassDef && definition.symbol.hasAnnotation(annotation) =>
          foldOver(definition :: found, tree)
        case _ => foldOver(found, tree)
      }
  }
}
