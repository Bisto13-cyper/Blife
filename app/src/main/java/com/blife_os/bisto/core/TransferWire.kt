package com.blife_os.bisto.core

/**
 * What two phones say to each other over the Bluetooth link (spec 9.3).
 *
 * Every message is `type (1) | length (4) | body`, and the body is written with the same primitives
 * the BLR file uses, so there is one encoder in the project rather than two. Nothing here touches
 * Android: the wire is testable on its own.
 */
object TransferWire {

    const val HELLO = 1
    const val APPROVE = 2
    const val CHOICES = 3
    const val READY = 4
    const val PACKAGE = 5
    const val RESULT = 6
    const val DONE = 7
    const val BYE = 8

    /** Who started the session, so the two phones never both wait for the other. */
    enum class Role { HOST, GUEST }

    sealed class Message {
        data class Hello(val name: String, val code: String, val role: Role) : Message()
        data class Approve(val code: String) : Message()
        data class Choices(val send: Set<String>, val accept: Set<String>) : Message()
        data class Ready(val code: String) : Message()
        data class Package(val categoryId: String, val schemaVersion: Int, val checksum: Long, val bytes: ByteArray) : Message() {
            override fun equals(other: Any?): Boolean =
                other is Package && other.categoryId == categoryId &&
                    other.schemaVersion == schemaVersion && other.checksum == checksum &&
                    other.bytes.contentEquals(bytes)

            override fun hashCode(): Int = categoryId.hashCode() * 31 + bytes.contentHashCode()
        }
        data class Result(val categoryId: String, val ok: Boolean, val message: String) : Message()
        data class Done(val code: String) : Message()
        data class Bye(val code: String) : Message()
    }

    fun encode(message: Message): ByteArray {
        val body = Blr.Writer().apply {
            when (message) {
                is Message.Hello -> {
                    string(message.name); string(message.code); string(message.role.name)
                }
                is Message.Approve -> string(message.code)
                is Message.Choices -> {
                    string(message.send.sorted().joinToString(","))
                    string(message.accept.sorted().joinToString(","))
                }
                is Message.Ready -> string(message.code)
                is Message.Package -> {
                    string(message.categoryId); int(message.schemaVersion)
                    long(message.checksum); int(message.bytes.size); bytes(message.bytes)
                }
                is Message.Result -> {
                    string(message.categoryId); bool(message.ok); string(message.message)
                }
                is Message.Done -> string(message.code)
                is Message.Bye -> string(message.code)
            }
        }.bytes()
        val type = when (message) {
            is Message.Hello -> HELLO
            is Message.Approve -> APPROVE
            is Message.Choices -> CHOICES
            is Message.Ready -> READY
            is Message.Package -> PACKAGE
            is Message.Result -> RESULT
            is Message.Done -> DONE
            is Message.Bye -> BYE
        }
        return Blr.Writer().int(type).int(body.size).bytes(body).bytes()
    }

    /** The type of a frame whose body is not needed yet, or null when the header is not whole. */
    fun typeOf(frame: ByteArray): Int? =
        if (frame.size < 5) null else Blr.Reader(frame).int()

    fun decode(frame: ByteArray): Message? = runCatching {
        val reader = Blr.Reader(frame)
        val type = reader.int()
        val length = reader.int()
        if (length < 0 || length > reader.remaining()) return null
        val body = Blr.Reader(reader.take(length))
        when (type) {
            HELLO -> Message.Hello(
                name = body.string(),
                code = body.string(),
                role = Role.entries.firstOrNull { it.name == body.string() } ?: Role.GUEST
            )
            APPROVE -> Message.Approve(body.string())
            CHOICES -> Message.Choices(
                send = body.string().split(',').filter { it.isNotBlank() }.toSet(),
                accept = body.string().split(',').filter { it.isNotBlank() }.toSet()
            )
            READY -> Message.Ready(body.string())
            PACKAGE -> {
                val categoryId = body.string()
                val schema = body.int()
                val checksum = body.long()
                val size = body.int()
                Message.Package(categoryId, schema, checksum, body.take(size))
            }
            RESULT -> Message.Result(body.string(), body.bool(), body.string())
            DONE -> Message.Done(body.string())
            BYE -> Message.Bye(body.string())
            else -> null
        }
    }.getOrNull()

    /** The short code he reads out: six digits, no zeros in front so it is never misheard. */
    fun newCode(random: () -> Int): String {
        val first = 1 + Math.floorMod(random(), 9)
        val rest = (1..5).joinToString("") { (Math.floorMod(random(), 10)).toString() }
        return "$first$rest"
    }

    /** The service name both phones use to find each other; it is this app's own, not a standard. */
    const val SERVICE_NAME = "BlifeTransfer"

    /** A fixed UUID, so one phone's server and the other phone's client agree without a lookup. */
    const val SERVICE_UUID = "6f1d3b2a-9c44-4d21-8b7e-2a5f0c9d1e33"
}
