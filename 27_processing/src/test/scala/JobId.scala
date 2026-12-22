package dev.coilix.processing

import dev.coilix.common.id.Identifier
import dev.coilix.common.id.TimeOrderedIdType
import dev.coilix.common.id.TypeCode

case class JobId(value: String) extends AnyVal with Identifier

object JobId extends TimeOrderedIdType[JobId](TypeCode(1))
