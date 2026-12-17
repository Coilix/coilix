package dev.coilix.common
package id

/**
 * The 64 characters of identifiers, in the order of their codes, so that identifiers that start with the same number of
 * characters of a time sort as text in the order of that time. Every character is safe in a URL and in a file name.
 */
object IdAlphabet {

  /** The characters, each standing for its index, from 0 to 63. */
  val characters: String = "-0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ_abcdefghijklmnopqrstuvwxyz"

  /** The number of characters, so each character carries 6 bits. */
  val size: Int = 64

  /** The value of a character, or `None` for a character outside the alphabet. */
  def valueOf(character: Char): Option[Int] =
    Option(characters.indexOf(character.toInt)).filter(_ >= 0)

  /** The character of a value from 0 to 63. */
  def characterOf(value: Int): Char =
    characters.charAt(value & (size - 1))

  /** `value` written with exactly `width` characters, the most significant first; higher bits are dropped. */
  def encode(value: BigInt, width: Int): String = (0 until width).reverse.map(position =>
    characterOf(((value >> (position * 6)) & (size - 1)).toInt)
  ).mkString

  /** The number written by `text`, or `None` when a character is outside the alphabet. */
  def decode(text: String): Option[BigInt] =
    text.foldLeft(Option(BigInt(0))) { (total, character) =>
      total.zip(valueOf(character)).map { case (sum, value) => (sum << 6) | value }
    }

  /** Whether every character of `text` is in the alphabet. */
  def accepts(text: String): Boolean =
    text.forall(character => characters.indexOf(character.toInt) >= 0)
}
