package uz.itcode.ogoh.core.network

/** Device identity from POST /v1/devices/register (04 §2.1). */
class Credentials(val deviceId: String, val secret: ByteArray) {
    override fun toString(): String = "Credentials($deviceId)" // never log the secret
}

/** Where the identity lives between launches. */
interface CredentialStore {
    /** Random UUID v4, created once per install. */
    fun installId(): String

    fun load(): Credentials?

    fun save(credentials: Credentials)

    fun clear()
}
