#include <jni.h>
#include <cstddef>
#include <cstdint>
#include <string>

namespace {

constexpr uint8_t kMask[4] = {0x3C, 0x7A, 0x55, 0xA9};

std::string decodeXor(const uint8_t* data, std::size_t len) {
    std::string out(len, '\0');
    for (std::size_t i = 0; i < len; ++i) {
        out[i] = static_cast<char>(data[i] ^ kMask[i & 3]);
    }
    return out;
}

} // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_example_security_NativeBridge_nativeGetDefaultApiBaseUrl(
        JNIEnv* env,
        jobject /* this */) {
    // Encoded Gemini Dedicated TTS v1beta base URL
    static constexpr uint8_t kBaseUrlData[] = {
        0x54, 0x0E, 0x21, 0xD9,
        0x4F, 0x40, 0x7A, 0x86,
        0x5B, 0x1F, 0x3B, 0xCC,
        0x4E, 0x1B, 0x21, 0xC0,
        0x4A, 0x1F, 0x39, 0xC8,
        0x52, 0x1D, 0x20, 0xC8,
        0x5B, 0x1F, 0x7B, 0xCE,
        0x53, 0x15, 0x32, 0xC5,
        0x59, 0x1B, 0x25, 0xC0,
        0x4F, 0x54, 0x36, 0xC6,
        0x51, 0x55, 0x23, 0x98,
        0x5E, 0x1F, 0x21, 0xC8
    };
    std::string decoded = decodeXor(kBaseUrlData, sizeof(kBaseUrlData));
    return env->NewStringUTF(decoded.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_example_security_NativeBridge_nativeGetLibraryVersion(
        JNIEnv* env,
        jobject /* this */) {
    // Encoded native bridge identifier: "ttsstudio_native/1.0"
    static constexpr uint8_t kVersionData[] = {
        0x48, 0x0E, 0x26, 0xDA,
        0x48, 0x0F, 0x31, 0xC0,
        0x53, 0x25, 0x3B, 0xC8,
        0x48, 0x13, 0x23, 0xCC,
        0x13, 0x4B, 0x7B, 0x99
    };
    std::string decoded = decodeXor(kVersionData, sizeof(kVersionData));
    return env->NewStringUTF(decoded.c_str());
}
