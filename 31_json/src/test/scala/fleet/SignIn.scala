package dev.coilix.json
package fleet

import dev.coilix.config.valuetype.Secret

case class SignIn(login: String, password: Secret) derives DecoderObject
