package dev.coilix.config

import com.typesafe.config.Config
import com.typesafe.config.ConfigFactory
import com.typesafe.config.ConfigUtil
import java.net.URL
import org.snakeyaml.engine.v2.api.Load
import org.snakeyaml.engine.v2.api.LoadSettings
import org.snakeyaml.engine.v2.exceptions.YamlEngineException
import scala.jdk.CollectionConverters.*
import scala.util.Try
import scala.util.Using

/**
 * Reads YAML files with the `.yaml` and `.yml` extensions.
 *
 * A file whose root is not a mapping gives an empty configuration. A key with dots is a path, so `org.http4s: warn` sets
 * `http4s` under `org`; a key that is not a valid path, such as `entity:product`, is one key as it is written.
 */
case class YamlConfigFormat() extends ConfigFormat {

  override def extensions: List[String] = List("yaml", "yml")

  override def parse(url: URL): Either[ConfigError, Config] =
    ConfigFormats.parsed[YamlEngineException](url)(Using.resource(url.openStream())(loaded(url)))

  private def loaded(url: URL)(stream: java.io.InputStream): Config =
    toConfig(url, Load(LoadSettings.builder().build()).loadFromInputStream(stream))

  private def toConfig(url: URL, document: Any): Config =
    document match {
      case root: java.util.Map[?, ?] => ConfigFactory.parseMap(stringKeys(root), url.toString)
      case _ => ConfigFactory.empty(url.toString)
    }

  private def stringKeys(map: java.util.Map[?, ?]): java.util.Map[String, AnyRef] =
    map.asScala.toList.collect { case (key, value: AnyRef) => pathOf(String.valueOf(key)) -> normalized(value) }.toMap.asJava

  private def pathOf(key: String): String =
    Try(ConfigUtil.splitPath(key)).fold(_ => ConfigUtil.quoteString(key), _ => key)

  private def normalized(value: AnyRef): AnyRef =
    value match {
      case nested: java.util.Map[?, ?] => stringKeys(nested)
      case list:   java.util.List[?]   => list.asScala.toList.collect { case element: AnyRef => normalized(element) }.asJava
      case scalar => scalar
    }
}
