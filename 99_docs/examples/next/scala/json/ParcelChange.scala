package com.example
package json

import dev.coilix.common.edit.EditOption
import dev.coilix.json.DecoderObject

final case class ParcelChange(note: EditOption[String]) derives DecoderObject
