package dev.coilix.cluster

import java.io.DataInput
import java.io.DataOutput
import scala.deriving.Mirror

/** The derived [[dev.coilix.cluster.ClusterCodec]] of a case class: its fields in their order. */
private[cluster] case class ProductCodec[A](mirror: Mirror.ProductOf[A], fields: List[ClusterCodec[Any]]) extends ClusterCodec[A] {

  override def write(value: A, out: DataOutput): Unit =
    productOf(value).productIterator.zip(fields).foreach((field, codec) => codec.write(field, out))

  override def read(in: DataInput): A =
    mirror.fromProduct(Tuple.fromArray(fields.map(_.read(in)).toArray))

  /**
   * `value` as a product. The cast is safe, because a product mirror is derived only for case classes, which are products.
   */
  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def productOf(value: A): Product = value.asInstanceOf[Product]
}
