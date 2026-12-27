// JNI entry points for com.datavance.mobile.core.NativeCore.
// Every text travels as UTF-8 bytes, independent of JNI's "modified UTF-8".
#include <jni.h>

#include <exception>
#include <string>

#include "engine.h"

namespace {

jbyteArray to_bytes(JNIEnv* env, const std::string& s) {
    jbyteArray arr = env->NewByteArray(static_cast<jsize>(s.size()));
    if (arr != nullptr && !s.empty())
        env->SetByteArrayRegion(arr, 0, static_cast<jsize>(s.size()), reinterpret_cast<const jbyte*>(s.data()));
    return arr;
}

std::string to_string(JNIEnv* env, jbyteArray arr) {
    std::string s(static_cast<size_t>(env->GetArrayLength(arr)), '\0');
    if (!s.empty()) env->GetByteArrayRegion(arr, 0, static_cast<jsize>(s.size()), reinterpret_cast<jbyte*>(&s[0]));
    return s;
}

// A C++ exception must not cross into Java, where it would close the app
template <class F>
jbyteArray guarded(JNIEnv* env, F call) {
    try {
        return call();
    } catch (...) {
        if (!env->ExceptionCheck()) env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), "native engine failure");
        return nullptr;
    }
}

} // namespace

extern "C" {

// options: key and value of each one, all ended by a zero byte
JNIEXPORT jbyteArray JNICALL
Java_com_datavance_mobile_core_NativeCore_run(JNIEnv* env, jobject, jint lang, jbyteArray kind, jbyteArray text, jbyteArray options) {
  return guarded(env, [&] {
    dv::OptionMap map;
    std::string packed = to_string(env, options);
    for (size_t p = 0; p < packed.size();) {
        size_t k = packed.find('\0', p), v = k == std::string::npos ? k : packed.find('\0', k + 1);
        if (v == std::string::npos) break;
        map[packed.substr(p, k - p)] = packed.substr(k + 1, v - k - 1);
        p = v + 1;
    }
    return to_bytes(env, dv::run(lang, to_string(env, kind), to_string(env, text), map));
  });
}

JNIEXPORT jbyteArray JNICALL
Java_com_datavance_mobile_core_NativeCore_docx(JNIEnv* env, jobject, jint lang, jbyteArray report) {
    return guarded(env, [&] { return to_bytes(env, dv::docx(lang, to_string(env, report))); });
}

} // extern "C"
