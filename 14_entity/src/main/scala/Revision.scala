package dev.coilix.entity

/**
 * The revision of a stored document, given by the store when the document is read and checked when it is written, so a
 * write based on an older read fails instead of overwriting a change made in between.
 *
 * @param sequenceNumber
 *   the number the store gave the last change of the document
 * @param primaryTerm
 *   the period of the store in which the change was made, which tells apart equal numbers given in different periods
 * @param version
 *   the number of changes of the document
 */
case class Revision(sequenceNumber: Long, primaryTerm: Long, version: Long)
