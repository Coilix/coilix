package com.example
package proto

import dev.coilix.common.proto.ProtoCodec
import dev.coilix.common.proto.ProtoNumber

enum Priority derives ProtoCodec {
  @ProtoNumber(0) case Normal

  @ProtoNumber(1) case Express
}
