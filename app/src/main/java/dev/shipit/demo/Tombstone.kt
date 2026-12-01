package dev.shipit.demo

/**
 * The parts of a native tombstone this demo displays.
 *
 * Field numbers follow AOSP system/core/debuggerd/proto/tombstone.proto.
 */
data class Tombstone(
    val signalName: String,
    val signalCode: String,
    val faultAddress: Long,
    val frames: List<Frame>,
)

data class Frame(
    val relPc: Long,
    val functionName: String,
    val functionOffset: Long,
    val fileName: String,
    val buildId: String,
)

/** Builds a [Tombstone] from the tombstone protobuf bytes. */
object TombstoneParser {

    fun parse(bytes: ByteArray): Tombstone {
        var crashedTid = 0L
        var signalName = ""
        var signalCode = ""
        var faultAddress = 0L
        val threads = mutableMapOf<Long, List<Frame>>()
        ProtoReader(bytes).forEachField { field, reader ->
            when (field) {
                TOMBSTONE_TID -> crashedTid = reader.varint()
                TOMBSTONE_SIGNAL -> {
                    reader.message().forEachField { f, r ->
                        when (f) {
                            SIGNAL_NAME -> signalName = r.string()
                            SIGNAL_CODE_NAME -> signalCode = r.string()
                            SIGNAL_FAULT_ADDRESS -> faultAddress = r.varint()
                            else -> r.skip()
                        }
                    }
                }
                TOMBSTONE_THREADS -> {
                    val (tid, frames) = parseThreadEntry(reader.message())
                    threads[tid] = frames
                }
                else -> reader.skip()
            }
        }
        return Tombstone(
            signalName = signalName,
            signalCode = signalCode,
            faultAddress = faultAddress,
            frames = threads[crashedTid].orEmpty(),
        )
    }

    private fun parseThreadEntry(entry: ProtoReader): Pair<Long, List<Frame>> {
        var tid = 0L
        val frames = mutableListOf<Frame>()
        entry.forEachField { field, reader ->
            when (field) {
                MAP_KEY -> tid = reader.varint()
                MAP_VALUE -> {
                    reader.message().forEachField { f, r ->
                        if (f == THREAD_BACKTRACE) {
                            frames += parseFrame(r.message())
                        } else {
                            r.skip()
                        }
                    }
                }
                else -> reader.skip()
            }
        }
        return tid to frames
    }

    private fun parseFrame(reader: ProtoReader): Frame {
        var relPc = 0L
        var functionName = ""
        var functionOffset = 0L
        var fileName = ""
        var buildId = ""
        reader.forEachField { field, r ->
            when (field) {
                FRAME_REL_PC -> relPc = r.varint()
                FRAME_FUNCTION_NAME -> functionName = r.string()
                FRAME_FUNCTION_OFFSET -> functionOffset = r.varint()
                FRAME_FILE_NAME -> fileName = r.string()
                FRAME_BUILD_ID -> buildId = r.string()
                else -> r.skip()
            }
        }
        return Frame(relPc, functionName, functionOffset, fileName, buildId)
    }

    private const val TOMBSTONE_TID = 6
    private const val TOMBSTONE_SIGNAL = 10
    private const val TOMBSTONE_THREADS = 16
    private const val SIGNAL_NAME = 2
    private const val SIGNAL_CODE_NAME = 4
    private const val SIGNAL_FAULT_ADDRESS = 9
    private const val MAP_KEY = 1
    private const val MAP_VALUE = 2
    private const val THREAD_BACKTRACE = 4
    private const val FRAME_REL_PC = 1
    private const val FRAME_FUNCTION_NAME = 4
    private const val FRAME_FUNCTION_OFFSET = 5
    private const val FRAME_FILE_NAME = 6
    private const val FRAME_BUILD_ID = 8
}

/** Minimal protobuf wire-format reader: varints and length-delimited. */
class ProtoReader(
    private val bytes: ByteArray,
    private var pos: Int = 0,
    private val end: Int = bytes.size,
) {
    private var wireType = 0

    fun forEachField(block: (field: Int, reader: ProtoReader) -> Unit) {
        while (pos < end) {
            val key = varint()
            wireType = (key and 0x7).toInt()
            block((key ushr 3).toInt(), this)
        }
    }

    fun varint(): Long {
        var result = 0L
        var shift = 0
        while (true) {
            val b = bytes[pos++].toInt()
            result = result or ((b and 0x7f).toLong() shl shift)
            if (b and 0x80 == 0) {
                return result
            }
            shift += 7
        }
    }

    fun message(): ProtoReader {
        val length = varint().toInt()
        val start = pos
        pos += length
        return ProtoReader(bytes, start, start + length)
    }

    fun string(): String {
        val length = varint().toInt()
        val value = String(bytes, pos, length, Charsets.UTF_8)
        pos += length
        return value
    }

    fun skip() {
        when (wireType) {
            WIRE_VARINT -> varint()
            WIRE_FIXED64 -> pos += 8
            WIRE_LENGTH -> {
                // Read the length first: "pos += varint()" would load
                // pos before varint() advances it past the length bytes.
                val length = varint().toInt()
                pos += length
            }
            WIRE_FIXED32 -> pos += 4
            else -> error("Unsupported wire type $wireType")
        }
    }

    private companion object {
        const val WIRE_VARINT = 0
        const val WIRE_FIXED64 = 1
        const val WIRE_LENGTH = 2
        const val WIRE_FIXED32 = 5
    }
}
