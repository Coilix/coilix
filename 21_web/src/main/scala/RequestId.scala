package dev.coilix.web

import dev.coilix.common.id.Identifier
import dev.coilix.common.id.UntypedIdType

/** The identifier of a request: from `traceparent` or `X-Request-Id`, or new, of 22 characters. */
case class RequestId(value: String) extends AnyVal with Identifier

/** Makes request identifiers. */
object RequestId extends UntypedIdType[RequestId]
