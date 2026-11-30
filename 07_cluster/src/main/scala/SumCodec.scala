package dev.coilix.cluster

import java.io.DataInput
import java.io.DataOutput
import scala.deriving.Mirror

/** The derived [[dev.coilix.cluster.ClusterCodec]] of an enum or a sealed trait: the ordinal of the case and the case. */
private[cluster] case class SumCodec[A](mirror: Mirror.SumOf[A], cases: List[ClusterCodec[Any]]) extends ClusterCodec[A] {

  override def write(value: A, out: DataOutput): Unit = {
    val ordinal = mirror.ordinal(value)
    out.writeInt(ordinal)
    cases(ordinal).write(value, out)
  }

  override def read(in: DataInput): A = {
    val ordinal = in.readInt()
    if (ordinal < 0 || ordinal >= cases.size) throw IllegalArgumentException(s"No case with ordinal $ordinal")
    else valueOf(cases(ordinal).read(in))
  }

  /** `value` as `A`. The cast is safe, because the codec of the case with the ordinal reads only values of that case of `A`. */
  @SuppressWarnings(Array("org.wartremover.warts.AsInstanceOf"))
  private def valueOf(value: Any): A = value.asInstanceOf[A]
}
