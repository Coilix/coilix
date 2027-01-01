import sbt._
import sbt.internal.BuildDependencies

/** Checks the module layers from docs/architecture/modularity.md against the project dependencies of the build. */
object ModuleLayers {

  /**
   * Fails when a module of `core` depends on a feature, when a feature depends on one that `features` does not allow for it, or
   * when a project is in none of the three groups.
   *
   * @param features
   *   the features and integrations with the other features each may depend on, also transitively
   * @param unpublished
   *   the projects outside the layers, such as the demo
   */
  def check(
    dependencies: BuildDependencies,
    core:         Seq[String],
    features:     Map[String, Set[String]],
    unpublished:  Set[String]
  ): Unit = {
    val allowed    = core.map(_ -> Set.empty[String]).toMap ++ features
    val violations = allowed.toSeq.flatMap {
      case (id, others) =>
        (reached(dependencies, id).intersect(features.keySet) - id -- others).map(other => s"$id -> $other")
    }
    val unlisted   = dependencies.classpath.keySet.map(_.project) -- allowed.keySet -- unpublished
    failOn("the core must not depend on feature modules, and a feature only on those listed for it in build.sbt", violations)
    failOn("add these modules to coreModules or featureLayers in build.sbt", unlisted.toSeq)
  }

  private def failOn(rule: String, violations: Seq[String]): Unit =
    if (violations.nonEmpty) {
      sys.error(s"Module layers are broken (docs/architecture/modularity.md): $rule: ${violations.sorted.mkString(", ")}")
    }

  private def reached(dependencies: BuildDependencies, id: String): Set[String] = {
    def direct(project: String):                        Set[String] =
      dependencies.classpath.collect { case (ref, deps) if ref.project == project => deps.map(_.project.project) }.flatten.toSet
    def loop(pending: List[String], seen: Set[String]): Set[String] =
      pending match {
        case Nil          => seen
        case next :: rest =>
          val found = direct(next) -- seen
          loop(rest ++ found, seen ++ found)
      }
    loop(List(id), Set.empty)
  }
}
