#include <jni.h>

#include <cstddef>
#include <cstdint>

namespace {

struct ChecksumTable {
    uint32_t seeds[16];
};

// Set by an init call that this demo never makes on purpose.
// volatile keeps the optimizer from folding the null read away.
ChecksumTable* volatile g_checksum_table = nullptr;

__attribute__((noinline))
uint32_t read_checksum(const uint8_t* data, size_t size) {
    uint32_t sum = 0;
    for (size_t i = 0; i < size; ++i) {
        // Null table: this read is the SIGSEGV.
        sum ^= g_checksum_table->seeds[data[i] % 16];
    }
    return sum;
}

__attribute__((noinline))
uint32_t decode_header(const uint8_t* data, size_t size) {
    if (size < 4) {
        return 0;
    }
    uint32_t checksum = read_checksum(data, size);
    return checksum + data[0];
}

__attribute__((noinline))
uint32_t parse_record(const uint8_t* data, size_t size) {
    uint32_t header = decode_header(data, size);
    return header * 31u;
}

// End of the anonymous namespace.
}

extern "C" JNIEXPORT jint JNICALL
Java_dev_shipit_demo_RecordParser_parse(
    JNIEnv* env,
    jobject thiz,
    jbyteArray record) {
    jsize size = env->GetArrayLength(record);
    jbyte* bytes = env->GetByteArrayElements(record, nullptr);
    auto* data = reinterpret_cast<const uint8_t*>(bytes);
    uint32_t result = parse_record(data, static_cast<size_t>(size));
    env->ReleaseByteArrayElements(record, bytes, JNI_ABORT);
    return static_cast<jint>(result);
}
