package com.example
package proto

import dev.coilix.common.proto.ProtoCodec
import dev.coilix.common.proto.ProtoNumber

final case class OrderLine(@ProtoNumber(1) sku: String, @ProtoNumber(2) quantity: Int) derives ProtoCodec
