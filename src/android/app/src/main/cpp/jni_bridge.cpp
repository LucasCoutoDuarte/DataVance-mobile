// JNI entry points for com.datavance.mobile.core.NativeCore.
// Results travel as UTF-8 byte arrays (decoded in Kotlin) so any accented text from the
// core reaches the UI intact, independent of JNI's "modified UTF-8".
#include <jni.h>

#include <string>
#include <vector>

#include "dv_facade.h"

namespace {

jbyteArray to_bytes(JNIEnv* env, const std::string& s) {
    jbyteArray arr = env->NewByteArray(static_cast<jsize>(s.size()));
    if (arr != nullptr && !s.empty())
        env->SetByteArrayRegion(arr, 0, static_cast<jsize>(s.size()), reinterpret_cast<const jbyte*>(s.data()));
    return arr;
}

std::string to_string(JNIEnv* env, jstring js) {
    if (js == nullptr) return {};
    const char* c = env->GetStringUTFChars(js, nullptr);
    std::string s = c ? c : "";
    if (c) env->ReleaseStringUTFChars(js, c);
    return s;
}

std::vector<double> to_vector(JNIEnv* env, jdoubleArray arr) {
    std::vector<double> v;
    if (arr == nullptr) return v;
    jsize n = env->GetArrayLength(arr);
    v.resize(static_cast<size_t>(n));
    if (n > 0) env->GetDoubleArrayRegion(arr, 0, n, v.data());
    return v;
}

std::vector<std::vector<double>> to_matrix(JNIEnv* env, jobjectArray rows) {
    std::vector<std::vector<double>> m;
    if (rows == nullptr) return m;
    jsize n = env->GetArrayLength(rows);
    for (jsize i = 0; i < n; ++i) {
        auto row = static_cast<jdoubleArray>(env->GetObjectArrayElement(rows, i));
        m.push_back(to_vector(env, row));
        env->DeleteLocalRef(row);
    }
    return m;
}

std::vector<std::vector<int>> to_int_matrix(JNIEnv* env, jobjectArray rows) {
    std::vector<std::vector<int>> m;
    if (rows == nullptr) return m;
    jsize n = env->GetArrayLength(rows);
    for (jsize i = 0; i < n; ++i) {
        auto row = static_cast<jintArray>(env->GetObjectArrayElement(rows, i));
        std::vector<jint> v(row == nullptr ? 0 : static_cast<size_t>(env->GetArrayLength(row)));
        if (!v.empty()) env->GetIntArrayRegion(row, 0, static_cast<jsize>(v.size()), v.data());
        m.emplace_back(v.begin(), v.end());
        env->DeleteLocalRef(row);
    }
    return m;
}

std::vector<std::string> to_strings(JNIEnv* env, jobjectArray arr) {
    std::vector<std::string> v;
    if (arr == nullptr) return v;
    jsize n = env->GetArrayLength(arr);
    for (jsize i = 0; i < n; ++i) {
        auto s = static_cast<jstring>(env->GetObjectArrayElement(arr, i));
        v.push_back(to_string(env, s));
        env->DeleteLocalRef(s);
    }
    return v;
}

} // namespace

extern "C" {

JNIEXPORT jbyteArray JNICALL
Java_com_datavance_mobile_core_NativeCore_anova(JNIEnv* env, jobject, jstring design, jobjectArray data,
                                                jobjectArray names, jint test, jdouble alpha, jint control) {
    return to_bytes(env, datavance::mobile::anova_json(to_string(env, design), to_matrix(env, data),
                                                       to_strings(env, names), test, alpha, control));
}

JNIEXPORT jbyteArray JNICALL
Java_com_datavance_mobile_core_NativeCore_latin(JNIEnv* env, jobject, jobjectArray data, jobjectArray treatments,
                                                jobjectArray names, jint test, jdouble alpha) {
    return to_bytes(env, datavance::mobile::latin_json(to_matrix(env, data), to_int_matrix(env, treatments),
                                                       to_strings(env, names), test, alpha));
}

JNIEXPORT jbyteArray JNICALL
Java_com_datavance_mobile_core_NativeCore_factorial(JNIEnv* env, jobject, jobjectArray cells, jboolean blocks,
                                                    jstring factorA, jstring factorB, jobjectArray levelsA,
                                                    jobjectArray levelsB, jint test, jdouble alpha) {
    return to_bytes(env, datavance::mobile::factorial_json(to_matrix(env, cells), blocks == JNI_TRUE,
                                                           to_string(env, factorA), to_string(env, factorB),
                                                           to_strings(env, levelsA), to_strings(env, levelsB), test, alpha));
}

JNIEXPORT jbyteArray JNICALL
Java_com_datavance_mobile_core_NativeCore_descriptive(JNIEnv* env, jobject, jdoubleArray values, jstring name) {
    return to_bytes(env, datavance::mobile::descriptive_json(to_vector(env, values), to_string(env, name)));
}

JNIEXPORT jbyteArray JNICALL
Java_com_datavance_mobile_core_NativeCore_regression(JNIEnv* env, jobject, jdoubleArray x, jdoubleArray y, jint degree) {
    return to_bytes(env, datavance::mobile::regression_json(to_vector(env, x), to_vector(env, y), degree));
}

JNIEXPORT jbyteArray JNICALL
Java_com_datavance_mobile_core_NativeCore_demos(JNIEnv* env, jobject) {
    return to_bytes(env, datavance::mobile::demos_json());
}

} // extern "C"
