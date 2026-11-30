package dev.coilix.cluster

import cats.effect.IO
import cats.effect.Resource
import com.typesafe.config.ConfigFactory
import dev.coilix.cluster.cache.BrokenHandler
import dev.coilix.cluster.cache.ForgetHandler
import dev.coilix.cluster.cache.InvalidateCacheHandler
import dev.coilix.cluster.cache.SlowHandler
import dev.coilix.cluster.cache.TokenCache
import dev.coilix.concurrency.ConcurrencyModule
import dev.coilix.config.ComponentProvider
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import dev.coilix.context.ApplicationContextBuilder
import dev.coilix.context.BeanDefinitionFactory
import dev.coilix.context.ConfigurableApplicationContext
import dev.coilix.context.ContextError
import dev.coilix.context.RegisteredBean

/** Started contexts with the cluster module, as replicas of one application. */
object Replicas {
  private given ComponentProvider = ComponentProvider.builtIn

  /** The handlers of the `cache` package with the cache they use. */
  val cacheBeans: List[Class[?]] =
    List(classOf[TokenCache], classOf[InvalidateCacheHandler], classOf[ForgetHandler], classOf[SlowHandler], classOf[BrokenHandler])

  /** Replica `index` of `count` on `network`, with the given beans. */
  def replica(
    network: InMemoryClusterNetwork,
    index:   Int,
    count:   Int,
    beans:   List[Class[?]] = cacheBeans
  ): Resource[IO, ConfigurableApplicationContext] =
    context(
      s"coilix.cluster { identity = static, replicas = $count, replica-index = $index, transport = in-memory, request-timeout = 300ms }",
      beans,
      List(RegisteredBean.of[InMemoryClusterNetwork]("network", network))
    )

  /** A started context of the concurrency and cluster modules with the configuration and the beans. */
  def context(
    config:     String,
    beans:      List[Class[?]],
    singletons: List[RegisteredBean] = Nil
  ): Resource[IO, ConfigurableApplicationContext] = {
    val environment = Environment.of(TypesafeConfigTree(ConfigFactory.parseString(config)))
    ContextError
      .raised(
        ApplicationContextBuilder.default.create(
          (ConcurrencyModule().components ++ ClusterModule().components ++ beans).distinct.flatMap(
            BeanDefinitionFactory.default.create
          ),
          RegisteredBean.of[Environment]("environment", environment) :: singletons,
          ConcurrencyModule().effectInterpreter
        )
      )
      .evalTap(_.start)
  }
}
