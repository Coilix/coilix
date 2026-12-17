package dev.coilix.entity

/**
 * The place after the last document of a page, given back to read the next page. Its text is opaque: a store makes it from
 * the values the documents are sorted by and reads only cursors it made.
 */
case class Cursor(value: String)
