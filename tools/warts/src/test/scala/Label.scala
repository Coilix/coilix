package dev.coilix.warts

final case class Label(text: String) {
  def +(other: Label): String = s"$text${other.text}"
}
