package dev.coilix.entity

/** Which documents of a query are read. */
enum Page {

  /**
   * The first `size` documents after `after`, or from the start; the next page is read with the cursor of this one. Pages
   * read this way go through any number of documents.
   */
  case First(size: Int, after: Option[Cursor])

  /** `size` documents from position `from`, for pages with numbers; `from + size` is at most `Page.MaxWindow`. */
  case Offset(from: Int, size: Int)
}

/** Pages and their limits. */
object Page {

  /** The highest position a [[dev.coilix.entity.Page.Offset]] reaches. */
  val MaxWindow: Int = 10000

  /** The first `size` documents. */
  def first(size: Int): Page = First(size, None)

  /** The `size` documents after `cursor`. */
  def after(cursor: Cursor, size: Int): Page = First(size, Some(cursor))

  /** `size` documents from `from`. */
  def offset(from: Int, size: Int): Page = Offset(from, size)
}
