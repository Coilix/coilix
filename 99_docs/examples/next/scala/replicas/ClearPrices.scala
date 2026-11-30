package com.example
package replicas

import dev.coilix.common.proto.ProtoCodec
import dev.coilix.common.proto.ProtoNumber

final case class ClearPrices(@ProtoNumber(1) sku: String) derives ProtoCodec
