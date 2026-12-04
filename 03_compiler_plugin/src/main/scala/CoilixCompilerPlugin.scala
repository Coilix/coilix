package dev.coilix.compiler

import dotty.tools.dotc.core.Contexts.Context
import dotty.tools.dotc.plugins.PluginPhase
import dotty.tools.dotc.plugins.StandardPlugin

/**
 * The Scala 3 compiler plugin of Coilix, with two phases: `slf4s` adds an SLF4J logger field named `log` to classes and
 * objects annotated with `@Slf4s`, and `registered` lists the objects annotated with `@Registered` for the registries of
 * `dev.coilix.common.registry`.
 *
 * Enable it with the compiler options `-Xplugin:<path to coilix-compiler-plugin.jar>` and `-Xplugin-require:coilix`, or in
 * sbt with `addCompilerPlugin("dev.coilix" %% "coilix-compiler-plugin" % "<version>")`. The second option makes compilation
 * fail when the plugin is missing, instead of reporting `log` as an unknown name.
 *
 * ```scala
 * @Slf4s
 * final class OrderService {
 *   def place(order: Order): Unit = log.info(s"Placing order ${order.id}")
 * }
 * ```
 */
final class CoilixCompilerPlugin extends StandardPlugin {
  override val name:        String = "coilix"
  override val description: String =
    "Adds a slf4j logger field named log, and logF in IO, to definitions annotated with @Slf4s, and lists the objects annotated with @Registered"

  override def initialize(options: List[String])(using Context): List[PluginPhase] =
    List(Slf4sPhase(Slf4sTreeTransformer.default), RegisteredPhase())
}
