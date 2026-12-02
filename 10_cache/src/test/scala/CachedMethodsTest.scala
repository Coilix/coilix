package dev.coilix.cache

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.cache.catalog.PartCatalog
import dev.coilix.cache.catalog.WarehousePartCatalog
import dev.coilix.cache.invalid.BlankName
import dev.coilix.cache.invalid.BothAnnotations
import dev.coilix.cache.invalid.MissingArgument
import dev.coilix.cache.invalid.PlainResult
import dev.coilix.cache.invalid.WithoutTrait
import dev.coilix.config.ComponentProvider
import dev.coilix.context.BeanDefinitionFactory
import dev.coilix.context.ProxiedBean
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite

final class CachedMethodsTest extends CatsEffectSuite with CoilixIOSuite {
  private given CoilixTestSetup = CoilixTestSetup.forPackages("dev.coilix.cache.catalog")

  coilixTest("loads a @Cacheable IO once for concurrent and later calls with the same key") {
    val catalog = bean[PartCatalog]
    for {
      first  <- List.fill(8)(catalog.price("brake")).parSequence
      second <- catalog.price("brake")
      other  <- catalog.price("filter")
    } yield assertEquals((first.distinct, second, other, catalog.calls), (List(120), 120, 30, 2))
  }

  coilixTest("keeps a Right of a @Cacheable EitherT and asks again after a Left") {
    val catalog = bean[PartCatalog]
    for {
      found   <- catalog.find("brake").value
      again   <- catalog.find("brake").value
      missing <- catalog.find("wheel").value
      retried <- catalog.find("wheel").value
    } yield assertEquals(
      (found, again, missing, retried, catalog.calls),
      (Right(120), Right(120), Left("no part wheel"), Left("no part wheel"), 3)
    )
  }

  coilixTest("makes the key of the arguments at the positions of key") {
    val catalog = bean[PartCatalog]
    (catalog.priceIn("brake", "EUR"), catalog.priceIn("brake", "PLN")).tupled.map(quotes =>
      assertEquals((quotes, catalog.calls), (("120 EUR", "120 EUR"), 1))
    )
  }

  coilixTest("removes an entry with @CacheEvict after the IO succeeds") {
    val catalog = bean[PartCatalog]
    for {
      before <- catalog.price("brake")
      call    = catalog.reprice("brake", 150)
      cached <- catalog.price("brake")
      _      <- call
      fresh  <- catalog.price("brake")
    } yield assertEquals((before, cached, fresh, catalog.calls), (120, 120, 150, 2))
  }

  coilixTest("removes the entry of the key from @CacheEvict and keeps it after a Left") {
    val catalog = bean[PartCatalog]
    for {
      _       <- catalog.price("brake")
      refused <- catalog.rename("brake", " ").value
      kept    <- catalog.calls.pure[IO] <* catalog.price("brake")
      renamed <- catalog.rename("brake", "disc brake").value
      _       <- catalog.price("brake")
    } yield assertEquals((refused, kept, renamed, catalog.calls), (Left("blank name"), 1, Right(()), 2))
  }

  coilixTest("empties the cache with allEntries") {
    val catalog = bean[PartCatalog]
    for {
      _     <- catalog.price("brake") *> catalog.price("filter")
      _     <- catalog.clear
      _     <- catalog.price("brake") *> catalog.price("filter")
      named <- bean[NamedCaches].cache("prices").flatMap(_.size)
    } yield assertEquals((catalog.calls, named), (4, 2L))
  }

  coilixTest("caches an @Async method through both proxies and calls the bean only when the IO runs") {
    val catalog = bean[PartCatalog]
    val call    = catalog.stock("brake")
    for {
      before <- IO(catalog.calls)
      first  <- call
      again  <- catalog.stock("brake")
    } yield {
      assert(first.startsWith("brake on io-compute-"), first)
      assertEquals((before, again, catalog.calls), (0, first, 1))
      ProxiedBean.unwrap(catalog) match {
        case _: WarehousePartCatalog => ()
        case other => fail(s"Unexpected bean behind the proxies: $other")
      }
    }
  }

  coilixTest("opens the caches of the methods by name in the NamedCaches bean") {
    bean[PartCatalog].price("brake") *> bean[NamedCaches].names.map(names => assertEquals(names, Set("prices")))
  }

  test("refuses cached methods that Coilix cannot cache") {
    val failures = List(
      classOf[PlainResult]     -> "must return IO or EitherT[IO, E, A], not java.lang.String",
      classOf[BothAnnotations] -> "has both @Cacheable and @CacheEvict",
      classOf[MissingArgument] -> "has no argument at position 1 of its key",
      classOf[BlankName]       -> "names no cache",
      classOf[WithoutTrait]    -> "is not declared in a trait of the bean"
    )
    failures.foreach { (beanClass, expected) =>
      val failure = intercept[InvalidCachedMethodException](
        BeanDefinitionFactory.default(using ComponentProvider.builtIn).create(beanClass).map(CacheDefinitionProcessor().process)
      )
      assert(failure.getMessage.contains(expected), failure.getMessage)
    }
  }
}
