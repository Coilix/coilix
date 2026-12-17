package dev.coilix.entity

case class NoDocument[E]() extends EntityDocument[E] {

  override def write(entity: E): String = "{}"

  override def read(json: String): Either[String, E] = Left("not readable")

  override def fields: List[DocumentField] = Nil
}
