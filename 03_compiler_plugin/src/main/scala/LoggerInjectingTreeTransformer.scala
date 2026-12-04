package dev.coilix.compiler

import dotty.tools.dotc.ast.untpd
import dotty.tools.dotc.ast.untpd.*
import dotty.tools.dotc.core.Contexts.Context
import dotty.tools.dotc.core.Names.TermName
import dotty.tools.dotc.util.SourceFile

/**
 * Walks packages, classes and objects, including nested ones, and adds the logger field to every definition the detector
 * reports as annotated.
 *
 * The logger is named after the package and the enclosing definitions joined with dots, for example
 * `com.example.Shop.Checkout` for class `Checkout` inside object `Shop`. A definition that already has a field named
 * `log` is left unchanged, so a hand-written logger is never replaced.
 *
 * This is the implementation returned by [[dev.coilix.compiler.Slf4sTreeTransformer.default]].
 *
 * @param detector
 *   decides which definitions get a logger
 * @param fieldFactory
 *   creates the field
 */
final class LoggerInjectingTreeTransformer(
  detector:     Slf4sAnnotationDetector,
  fieldFactory: LoggerFieldFactory
) extends Slf4sTreeTransformer {

  override def transform(tree: Tree, source: SourceFile)(using Context): Tree =
    transformIn(tree, Nil, source)

  private def transformIn(tree: Tree, owner: List[String], source: SourceFile)(using Context): Tree =
    tree match {
      case pkg:    PackageDef                => transformPackage(pkg, owner, source)
      case cls:    TypeDef if cls.isClassDef => transformClass(cls, owner, source)
      case module: ModuleDef                 => transformModule(module, owner, source)
      case other => other
    }

  private def transformPackage(pkg: PackageDef, owner: List[String], source: SourceFile)(using Context): Tree = {
    val path = owner ++ packagePath(pkg.pid)
    untpd.cpy.PackageDef(pkg)(pkg.pid, pkg.stats.map(transformIn(_, path, source)))
  }

  private def transformClass(cls: TypeDef, owner: List[String], source: SourceFile)(using Context): Tree =
    cls.rhs match {
      case template: Template => untpd.cpy.TypeDef(cls)(rhs = transformTemplate(cls, template, owner :+ cls.name.toString, source))
      case _ => cls
    }

  private def transformModule(module: ModuleDef, owner: List[String], source: SourceFile)(using Context): Tree =
    untpd.cpy.ModuleDef(module)(module.name, transformTemplate(module, module.impl, owner :+ module.name.toString, source))

  private def transformTemplate(definition: MemberDef, template: Template, path: List[String], source: SourceFile)(using
    Context
  ): Template =
    untpd.cpy.Template(template)(body = withLogger(definition, template.body.map(transformIn(_, path, source)), path, source))

  private def withLogger(definition: MemberDef, body: List[Tree], path: List[String], source: SourceFile)(using
    Context
  ): List[Tree] =
    if (needsLogger(definition, body)) loggerFields(path, body, source) ++ body
    else body

  private def loggerFields(path: List[String], body: List[Tree], source: SourceFile)(using Context): List[Tree] =
    fieldFactory.create(path.mkString("."), source) :: effectfulField(body, source).toList

  private def effectfulField(body: List[Tree], source: SourceFile)(using Context): Option[Tree] =
    if (body.exists(isNamed(_, LoggerField.effectfulName))) None else fieldFactory.createEffectful(source)

  private def needsLogger(definition: MemberDef, body: List[Tree])(using Context): Boolean =
    detector.isAnnotated(definition) && !body.exists(isNamed(_, LoggerField.name))

  private def isNamed(tree: Tree, name: TermName): Boolean =
    tree match {
      case field:  ValDef => field.name == name
      case method: DefDef => method.name == name
      case _ => false
    }

  private def packagePath(tree: Tree): List[String] =
    tree match {
      case select: Select => packagePath(select.qualifier) :+ select.name.toString
      case ident:  Ident  => List(ident.name.toString)
      case _ => Nil
    }
}
