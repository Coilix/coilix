package dev.coilix.common
package i18n

/**
 * A plural form of a language, as named by the Unicode CLDR. A message file gives a form as a suffix of the key, such as
 * `jobs.open[few]`.
 */
enum PluralCategory {

  /** The form for zero, in languages that have one. */
  case Zero

  /** The form for one, such as `1 job`. */
  case One

  /** The form for two, in languages that have one. */
  case Two

  /** The form for a few, such as `3 zlecenia` in Polish. */
  case Few

  /** The form for many, such as `5 zleceń` in Polish. */
  case Many

  /** The general form, used when a language has no other form for the number. */
  case Other

  /** The name of the form in a key, such as `few`. */
  def tag: String = toString.toLowerCase(java.util.Locale.ROOT)
}
