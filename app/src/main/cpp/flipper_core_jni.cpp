#include <jni.h>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <mutex>
#include <sstream>
#include <string>
#include <vector>

#include <core/string.h>
#include <furi_hal.h>
#include <flipper_format/flipper_format.h>
#include <flipper_format/flipper_format_i.h>
#include <infrared.h>
#include <infrared_signal.h>
#include <lfrfid/protocols/lfrfid_protocols.h>
#include <toolbox/crc32_calc.h>
#include <toolbox/hex.h>
#include <toolbox/protocols/protocol_dict.h>
#include <toolbox/stream/stream.h>

extern "C" {
#include <mjs_core_public.h>
#include <mjs_exec_public.h>
#include <mjs_object_public.h>
#include <mjs_primitive_public.h>
#include <mjs_string_public.h>
#include <mjs_util_public.h>
}

namespace {

std::mutex g_js_mutex;
std::string g_js_output;

std::string toStdString(JNIEnv* env, jstring jstr) {
    if(!jstr) return {};
    const char* chars = env->GetStringUTFChars(jstr, nullptr);
    if(!chars) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(jstr, chars);
    return result;
}

std::string readWholeStream(Stream* stream) {
    stream_rewind(stream);
    size_t len = stream_size(stream);
    if(len == 0) return {};
    std::string out(len, '\0');
    size_t read = stream_read(stream, reinterpret_cast<uint8_t*>(out.data()), len);
    out.resize(read);
    return out;
}

std::vector<uint8_t> parseHexBytes(const std::string& s) {
    std::vector<uint8_t> bytes;
    std::string clean;
    for(char c : s) {
        if((c >= '0' && c <= '9') || (c >= 'A' && c <= 'F') || (c >= 'a' && c <= 'f')) {
            clean.push_back(c);
        }
    }
    for(size_t i = 0; i + 1 < clean.size(); i += 2) {
        uint8_t val = 0;
        if(hex_char_to_uint8(clean[i], clean[i + 1], &val)) {
            bytes.push_back(val);
        }
    }
    return bytes;
}

std::string formatMjsValue(struct mjs* mjs, mjs_val_t v) {
    if(mjs_is_string(v)) {
        size_t len = 0;
        const char* s = mjs_get_string(mjs, &v, &len);
        return s ? std::string(s, len) : "";
    } else if(mjs_is_number(v)) {
        double d = mjs_get_double(mjs, v);
        std::ostringstream oss;
        oss << d;
        return oss.str();
    } else if(mjs_is_boolean(v)) {
        return mjs_get_bool(mjs, v) ? "true" : "false";
    } else if(mjs_is_null(v)) {
        return "null";
    } else if(mjs_is_undefined(v)) {
        return "undefined";
    } else {
        return "[object]";
    }
}

void jsPrintArgs(struct mjs* mjs, const char* prefix) {
    int nargs = mjs_nargs(mjs);
    if(prefix && prefix[0] != '\0') {
        g_js_output += prefix;
    }
    for(int i = 0; i < nargs; ++i) {
        if(i > 0) g_js_output += " ";
        g_js_output += formatMjsValue(mjs, mjs_arg(mjs, i));
    }
    g_js_output += "\n";
}

void js_print(struct mjs* mjs) {
    jsPrintArgs(mjs, "");
    mjs_return(mjs, mjs_mk_undefined());
}

void js_console_log(struct mjs* mjs) {
    jsPrintArgs(mjs, "");
    mjs_return(mjs, mjs_mk_undefined());
}

void js_console_warn(struct mjs* mjs) {
    jsPrintArgs(mjs, "[WARN] ");
    mjs_return(mjs, mjs_mk_undefined());
}

void js_console_error(struct mjs* mjs) {
    jsPrintArgs(mjs, "[ERR] ");
    mjs_return(mjs, mjs_mk_undefined());
}

void js_console_debug(struct mjs* mjs) {
    jsPrintArgs(mjs, "[DBG] ");
    mjs_return(mjs, mjs_mk_undefined());
}

void js_delay(struct mjs* mjs) {
    // Bounded simulated delay inside synchronous eval to avoid ANR
    int ms = mjs_get_int(mjs, mjs_arg(mjs, 0));
    g_js_output += "[delay " + std::to_string(ms) + "ms]\n";
    mjs_return(mjs, mjs_mk_undefined());
}

void js_to_string(struct mjs* mjs) {
    std::string s = formatMjsValue(mjs, mjs_arg(mjs, 0));
    mjs_return(mjs, mjs_mk_string(mjs, s.c_str(), s.size(), 1));
}

void js_notify_blink(struct mjs* mjs) {
    jsPrintArgs(mjs, "[LED] ");
    mjs_return(mjs, mjs_mk_undefined());
}

void js_math_abs(struct mjs* mjs) { mjs_return(mjs, mjs_mk_number(mjs, std::fabs(mjs_get_double(mjs, mjs_arg(mjs, 0))))); }
void js_math_acos(struct mjs* mjs) { mjs_return(mjs, mjs_mk_number(mjs, std::acos(mjs_get_double(mjs, mjs_arg(mjs, 0))))); }
void js_math_acosh(struct mjs* mjs) { mjs_return(mjs, mjs_mk_number(mjs, std::acosh(mjs_get_double(mjs, mjs_arg(mjs, 0))))); }
void js_math_asin(struct mjs* mjs) { mjs_return(mjs, mjs_mk_number(mjs, std::asin(mjs_get_double(mjs, mjs_arg(mjs, 0))))); }
void js_math_asinh(struct mjs* mjs) { mjs_return(mjs, mjs_mk_number(mjs, std::asinh(mjs_get_double(mjs, mjs_arg(mjs, 0))))); }
void js_math_atan(struct mjs* mjs) { mjs_return(mjs, mjs_mk_number(mjs, std::atan(mjs_get_double(mjs, mjs_arg(mjs, 0))))); }
void js_math_atan2(struct mjs* mjs) {
    mjs_return(mjs, mjs_mk_number(mjs, std::atan2(mjs_get_double(mjs, mjs_arg(mjs, 0)), mjs_get_double(mjs, mjs_arg(mjs, 1)))));
}
void js_math_atanh(struct mjs* mjs) { mjs_return(mjs, mjs_mk_number(mjs, std::atanh(mjs_get_double(mjs, mjs_arg(mjs, 0))))); }
void js_math_cbrt(struct mjs* mjs) { mjs_return(mjs, mjs_mk_number(mjs, std::cbrt(mjs_get_double(mjs, mjs_arg(mjs, 0))))); }
void js_math_ceil(struct mjs* mjs) { mjs_return(mjs, mjs_mk_number(mjs, std::ceil(mjs_get_double(mjs, mjs_arg(mjs, 0))))); }
void js_math_clz32(struct mjs* mjs) {
    uint32_t v = static_cast<uint32_t>(mjs_get_int(mjs, mjs_arg(mjs, 0)));
    mjs_return(mjs, mjs_mk_number(mjs, v == 0 ? 32 : __builtin_clz(v)));
}
void js_math_cos(struct mjs* mjs) { mjs_return(mjs, mjs_mk_number(mjs, std::cos(mjs_get_double(mjs, mjs_arg(mjs, 0))))); }
void js_math_exp(struct mjs* mjs) { mjs_return(mjs, mjs_mk_number(mjs, std::exp(mjs_get_double(mjs, mjs_arg(mjs, 0))))); }
void js_math_floor(struct mjs* mjs) { mjs_return(mjs, mjs_mk_number(mjs, std::floor(mjs_get_double(mjs, mjs_arg(mjs, 0))))); }
void js_math_max(struct mjs* mjs) {
    mjs_return(mjs, mjs_mk_number(mjs, std::fmax(mjs_get_double(mjs, mjs_arg(mjs, 0)), mjs_get_double(mjs, mjs_arg(mjs, 1)))));
}
void js_math_min(struct mjs* mjs) {
    mjs_return(mjs, mjs_mk_number(mjs, std::fmin(mjs_get_double(mjs, mjs_arg(mjs, 0)), mjs_get_double(mjs, mjs_arg(mjs, 1)))));
}
void js_math_pow(struct mjs* mjs) {
    mjs_return(mjs, mjs_mk_number(mjs, std::pow(mjs_get_double(mjs, mjs_arg(mjs, 0)), mjs_get_double(mjs, mjs_arg(mjs, 1)))));
}
void js_math_random(struct mjs* mjs) {
    mjs_return(mjs, mjs_mk_number(mjs, static_cast<double>(rand()) / static_cast<double>(RAND_MAX)));
}
void js_math_sign(struct mjs* mjs) {
    double d = mjs_get_double(mjs, mjs_arg(mjs, 0));
    mjs_return(mjs, mjs_mk_number(mjs, d > 0 ? 1.0 : (d < 0 ? -1.0 : 0.0)));
}
void js_math_sin(struct mjs* mjs) { mjs_return(mjs, mjs_mk_number(mjs, std::sin(mjs_get_double(mjs, mjs_arg(mjs, 0))))); }
void js_math_sqrt(struct mjs* mjs) { mjs_return(mjs, mjs_mk_number(mjs, std::sqrt(mjs_get_double(mjs, mjs_arg(mjs, 0))))); }
void js_math_trunc(struct mjs* mjs) { mjs_return(mjs, mjs_mk_number(mjs, std::trunc(mjs_get_double(mjs, mjs_arg(mjs, 0))))); }

mjs_val_t buildMathObject(struct mjs* mjs) {
    mjs_val_t m = mjs_mk_object(mjs);
    mjs_set(mjs, m, "PI", ~0, mjs_mk_number(mjs, 3.14159265358979323846));
    mjs_set(mjs, m, "E", ~0, mjs_mk_number(mjs, 2.71828182845904523536));
    mjs_set(mjs, m, "abs", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_abs));
    mjs_set(mjs, m, "acos", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_acos));
    mjs_set(mjs, m, "acosh", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_acosh));
    mjs_set(mjs, m, "asin", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_asin));
    mjs_set(mjs, m, "asinh", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_asinh));
    mjs_set(mjs, m, "atan", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_atan));
    mjs_set(mjs, m, "atan2", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_atan2));
    mjs_set(mjs, m, "atanh", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_atanh));
    mjs_set(mjs, m, "cbrt", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_cbrt));
    mjs_set(mjs, m, "ceil", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_ceil));
    mjs_set(mjs, m, "clz32", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_clz32));
    mjs_set(mjs, m, "cos", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_cos));
    mjs_set(mjs, m, "exp", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_exp));
    mjs_set(mjs, m, "floor", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_floor));
    mjs_set(mjs, m, "max", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_max));
    mjs_set(mjs, m, "min", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_min));
    mjs_set(mjs, m, "pow", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_pow));
    mjs_set(mjs, m, "random", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_random));
    mjs_set(mjs, m, "sign", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_sign));
    mjs_set(mjs, m, "sin", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_sin));
    mjs_set(mjs, m, "sqrt", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_sqrt));
    mjs_set(mjs, m, "trunc", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_math_trunc));
    return m;
}

void js_require(struct mjs* mjs) {
    std::string mod = formatMjsValue(mjs, mjs_arg(mjs, 0));
    if(mod == "math") {
        mjs_return(mjs, buildMathObject(mjs));
        return;
    }
    if(mod == "notification") {
        mjs_val_t n = mjs_mk_object(mjs);
        mjs_set(mjs, n, "blink", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_notify_blink));
        mjs_set(mjs, n, "success", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_notify_blink));
        mjs_set(mjs, n, "error", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_notify_blink));
        mjs_return(mjs, n);
        return;
    }
    g_js_output += "[require] Module simulé: " + mod + "\n";
    mjs_return(mjs, mjs_mk_object(mjs));
}

} // namespace

extern "C" JNIEXPORT jstring JNICALL
    Java_com_deaph_flipper_nativecore_FlipperNativeBridge_nativeGetCoreInfo(
        JNIEnv* env,
        jobject /* thiz */) {
#if defined(__aarch64__)
    const char* abi = "arm64-v8a";
#elif defined(__x86_64__)
    const char* abi = "x86_64";
#else
    const char* abi = "native";
#endif
    std::ostringstream oss;
    oss << "DEAPH-Flipper Core (" << abi << ", IR:" << InfraredProtocolMAX
        << ", RFID:" << LFRFIDProtocolMax << ", mJS:OK)";
    return env->NewStringUTF(oss.str().c_str());
}

extern "C" JNIEXPORT void JNICALL
    Java_com_deaph_flipper_nativecore_FlipperNativeBridge_nativeSetStorageRoot(
        JNIEnv* env,
        jobject /* thiz */,
        jstring rootPath) {
    std::string path = toStdString(env, rootPath);
    furi_android_set_storage_root(path.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
    Java_com_deaph_flipper_nativecore_FlipperNativeBridge_nativeInspectFlipperFile(
        JNIEnv* env,
        jobject /* thiz */,
        jstring rawContent) {
    std::string input = toStdString(env, rawContent);
    if(input.empty()) {
        return env->NewStringUTF("ERROR|Contenu vide");
    }

    FlipperFormat* ff = flipper_format_string_alloc();
    Stream* stream = flipper_format_get_raw_stream(ff);
    stream_write_cstring(stream, input.c_str());
    stream_rewind(stream);

    FuriString* filetype = furi_string_alloc();
    uint32_t version = 0;
    std::ostringstream oss;

    if(flipper_format_read_header(ff, filetype, &version)) {
        oss << "OK|" << furi_string_get_cstr(filetype) << "|v" << version;

        FuriString* tmp = furi_string_alloc();
        if(flipper_format_read_string(ff, "Device type", tmp)) {
            oss << "|Device=" << furi_string_get_cstr(tmp);
        }
        stream_rewind(stream);
        if(flipper_format_read_string(ff, "Key type", tmp)) {
            oss << "|Key=" << furi_string_get_cstr(tmp);
        }
        stream_rewind(stream);
        if(flipper_format_read_string(ff, "Protocol", tmp)) {
            oss << "|Protocol=" << furi_string_get_cstr(tmp);
        }
        stream_rewind(stream);
        uint32_t freq = 0;
        if(flipper_format_read_uint32(ff, "Frequency", &freq, 1)) {
            oss << "|Freq=" << freq << "Hz";
        }
        furi_string_free(tmp);
    } else {
        oss << "ERROR|En-tête FlipperFormat invalide";
    }

    furi_string_free(filetype);
    flipper_format_free(ff);
    return env->NewStringUTF(oss.str().c_str());
}

extern "C" JNIEXPORT jstring JNICALL
    Java_com_deaph_flipper_nativecore_FlipperNativeBridge_nativeBuildNfcFlipperFile(
        JNIEnv* env,
        jobject /* thiz */,
        jstring uidHex,
        jstring atqaHex,
        jstring sakHex,
        jstring deviceType,
        jstring extraNote) {
    std::vector<uint8_t> uid = parseHexBytes(toStdString(env, uidHex));
    std::vector<uint8_t> atqa = parseHexBytes(toStdString(env, atqaHex));
    std::vector<uint8_t> sak = parseHexBytes(toStdString(env, sakHex));
    std::string devType = toStdString(env, deviceType);
    std::string note = toStdString(env, extraNote);

    FlipperFormat* ff = flipper_format_string_alloc();
    flipper_format_write_header_cstr(ff, "Flipper NFC device", 4);
    flipper_format_write_string_cstr(ff, "Device type", devType.empty() ? "ISO14443-3A" : devType.c_str());
    if(!uid.empty()) {
        flipper_format_write_hex(ff, "UID", uid.data(), static_cast<uint16_t>(uid.size()));
    }
    if(!atqa.empty()) {
        flipper_format_write_hex(ff, "ATQA", atqa.data(), static_cast<uint16_t>(atqa.size()));
    }
    if(!sak.empty()) {
        flipper_format_write_hex(ff, "SAK", sak.data(), static_cast<uint16_t>(sak.size()));
    }
    if(!note.empty()) {
        flipper_format_write_comment_cstr(ff, note.c_str());
    }

    std::string serialized = readWholeStream(flipper_format_get_raw_stream(ff));
    flipper_format_free(ff);
    return env->NewStringUTF(serialized.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
    Java_com_deaph_flipper_nativecore_FlipperNativeBridge_nativeParseInfraredFile(
        JNIEnv* env,
        jobject /* thiz */,
        jstring rawContent) {
    std::string input = toStdString(env, rawContent);
    FlipperFormat* ff = flipper_format_string_alloc();
    Stream* stream = flipper_format_get_raw_stream(ff);
    stream_write_cstring(stream, input.c_str());
    stream_rewind(stream);

    FuriString* filetype = furi_string_alloc();
    uint32_t version = 0;
    std::ostringstream oss;

    if(!flipper_format_read_header(ff, filetype, &version) ||
       !furi_string_equal_str(filetype, "IR signals file")) {
        furi_string_free(filetype);
        flipper_format_free(ff);
        return env->NewStringUTF("ERROR|Fichier .ir invalide");
    }

    InfraredSignal* signal = infrared_signal_alloc();
    FuriString* sigName = furi_string_alloc();
    int count = 0;

    while(!INFRARED_ERROR_PRESENT(infrared_signal_read(signal, ff, sigName))) {
        if(count > 0) oss << "\n";
        oss << furi_string_get_cstr(sigName) << "|";
        if(infrared_signal_is_raw(signal)) {
            const InfraredRawSignal* raw = infrared_signal_get_raw_signal(signal);
            oss << "RAW|" << raw->frequency << "Hz|timings=" << raw->timings_size;
        } else {
            const InfraredMessage* msg = infrared_signal_get_message(signal);
            const char* proto = infrared_get_protocol_name(msg->protocol);
            oss << "PARSED|" << proto << "|addr=0x" << std::hex << std::uppercase << msg->address
                << "|cmd=0x" << msg->command << std::dec;
        }
        ++count;
    }

    infrared_signal_free(signal);
    furi_string_free(sigName);
    furi_string_free(filetype);
    flipper_format_free(ff);

    if(count == 0) {
        return env->NewStringUTF("ERROR|Aucun signal IR valide");
    }
    return env->NewStringUTF(oss.str().c_str());
}

extern "C" JNIEXPORT jintArray JNICALL
    Java_com_deaph_flipper_nativecore_FlipperNativeBridge_nativeEncodeInfraredTimings(
        JNIEnv* env,
        jobject /* thiz */,
        jstring protocolName,
        jlong address,
        jlong command) {
    std::string protoStr = toStdString(env, protocolName);
    InfraredProtocol protocol = infrared_get_protocol_by_name(protoStr.c_str());
    if(protocol == InfraredProtocolUnknown) {
        return env->NewIntArray(0);
    }

    InfraredMessage msg{};
    msg.protocol = protocol;
    msg.address = static_cast<uint32_t>(address);
    msg.command = static_cast<uint32_t>(command);
    msg.repeat = false;

    InfraredEncoderHandler* encoder = infrared_alloc_encoder();
    infrared_reset_encoder(encoder, &msg);

    std::vector<jint> timings;
    uint32_t duration = 0;
    bool level = false;
    for(int guard = 0; guard < 512; ++guard) {
        InfraredStatus status = infrared_encode(encoder, &duration, &level);
        timings.push_back(static_cast<jint>(duration));
        if(status == InfraredStatusDone) {
            break;
        }
        if(status == InfraredStatusError) {
            timings.clear();
            break;
        }
    }
    infrared_free_encoder(encoder);

    jintArray arr = env->NewIntArray(static_cast<jsize>(timings.size()));
    if(!timings.empty()) {
        env->SetIntArrayRegion(arr, 0, static_cast<jsize>(timings.size()), timings.data());
    }
    return arr;
}

extern "C" JNIEXPORT jstring JNICALL
    Java_com_deaph_flipper_nativecore_FlipperNativeBridge_nativeCrc32Hex(
        JNIEnv* env,
        jobject /* thiz */,
        jstring hexData) {
    std::vector<uint8_t> bytes = parseHexBytes(toStdString(env, hexData));
    uint32_t crc = crc32_calc_buffer(0, bytes.data(), bytes.size());
    char buf[16];
    snprintf(buf, sizeof(buf), "%08X", crc);
    return env->NewStringUTF(buf);
}

extern "C" JNIEXPORT jobjectArray JNICALL
    Java_com_deaph_flipper_nativecore_FlipperNativeBridge_nativeListRfidProtocols(
        JNIEnv* env,
        jobject /* thiz */) {
    ProtocolDict* dict = protocol_dict_alloc(lfrfid_protocols, LFRFIDProtocolMax);
    jclass strClass = env->FindClass("java/lang/String");
    jobjectArray arr = env->NewObjectArray(static_cast<jsize>(LFRFIDProtocolMax), strClass, nullptr);
    for(size_t i = 0; i < LFRFIDProtocolMax; ++i) {
        const char* name = protocol_dict_get_name(dict, i);
        const char* mfr = protocol_dict_get_manufacturer(dict, i);
        size_t sz = protocol_dict_get_data_size(dict, i);
        std::ostringstream oss;
        oss << (name ? name : "?") << "|" << (mfr ? mfr : "N/A") << "|" << sz;
        env->SetObjectArrayElement(arr, static_cast<jsize>(i), env->NewStringUTF(oss.str().c_str()));
    }
    protocol_dict_free(dict);
    return arr;
}

extern "C" JNIEXPORT jstring JNICALL
    Java_com_deaph_flipper_nativecore_FlipperNativeBridge_nativeBuildRfidFile(
        JNIEnv* env,
        jobject /* thiz */,
        jstring protocolName,
        jstring hexData) {
    std::string proto = toStdString(env, protocolName);
    std::vector<uint8_t> raw = parseHexBytes(toStdString(env, hexData));

    ProtocolDict* dict = protocol_dict_alloc(lfrfid_protocols, LFRFIDProtocolMax);
    ProtocolId pid = protocol_dict_get_protocol_by_name(dict, proto.c_str());
    if(pid == PROTOCOL_NO) {
        protocol_dict_free(dict);
        return env->NewStringUTF("ERROR|Protocole RFID 125 kHz inconnu");
    }

    size_t required = protocol_dict_get_data_size(dict, static_cast<size_t>(pid));
    raw.resize(required, 0);
    protocol_dict_set_data(dict, static_cast<size_t>(pid), raw.data(), required);

    FuriString* rendered = furi_string_alloc();
    protocol_dict_render_brief_data(dict, rendered, static_cast<size_t>(pid));

    FlipperFormat* ff = flipper_format_string_alloc();
    flipper_format_write_header_cstr(ff, "Flipper RFID key", 1);
    flipper_format_write_string_cstr(ff, "Key type", protocol_dict_get_name(dict, static_cast<size_t>(pid)));
    flipper_format_write_hex(ff, "Data", raw.data(), static_cast<uint16_t>(required));

    std::string out = readWholeStream(flipper_format_get_raw_stream(ff));
    out += "# " + std::string(furi_string_get_cstr(rendered)) + "\n";

    flipper_format_free(ff);
    furi_string_free(rendered);
    protocol_dict_free(dict);
    return env->NewStringUTF(out.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
    Java_com_deaph_flipper_nativecore_FlipperNativeBridge_nativeDecodeRfidData(
        JNIEnv* env,
        jobject /* thiz */,
        jstring protocolName,
        jstring hexData) {
    std::string proto = toStdString(env, protocolName);
    std::vector<uint8_t> raw = parseHexBytes(toStdString(env, hexData));

    ProtocolDict* dict = protocol_dict_alloc(lfrfid_protocols, LFRFIDProtocolMax);
    ProtocolId pid = protocol_dict_get_protocol_by_name(dict, proto.c_str());
    if(pid == PROTOCOL_NO) {
        protocol_dict_free(dict);
        return env->NewStringUTF("ERROR|Protocole RFID 125 kHz inconnu");
    }

    size_t required = protocol_dict_get_data_size(dict, static_cast<size_t>(pid));
    raw.resize(required, 0);
    protocol_dict_set_data(dict, static_cast<size_t>(pid), raw.data(), required);

    FuriString* rendered = furi_string_alloc();
    protocol_dict_render_data(dict, rendered, static_cast<size_t>(pid));

    std::string out = std::string("Protocole : ") + protocol_dict_get_name(dict, static_cast<size_t>(pid)) +
                      " (" + protocol_dict_get_manufacturer(dict, static_cast<size_t>(pid)) + ")\n" +
                      std::string(furi_string_get_cstr(rendered));

    furi_string_free(rendered);
    protocol_dict_free(dict);
    return env->NewStringUTF(out.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
    Java_com_deaph_flipper_nativecore_FlipperNativeBridge_nativeEvalJs(
        JNIEnv* env,
        jobject /* thiz */,
        jstring scriptSource) {
    std::lock_guard<std::mutex> lock(g_js_mutex);
    g_js_output.clear();
    std::string source = toStdString(env, scriptSource);

    struct mjs* mjs = mjs_create(nullptr);
    mjs_val_t global = mjs_get_global(mjs);
    mjs_set(mjs, global, "print", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_print));
    mjs_set(mjs, global, "delay", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_delay));
    mjs_set(mjs, global, "to_string", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_to_string));
    mjs_set(mjs, global, "require", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_require));

    mjs_val_t consoleObj = mjs_mk_object(mjs);
    mjs_set(mjs, consoleObj, "log", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_console_log));
    mjs_set(mjs, consoleObj, "warn", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_console_warn));
    mjs_set(mjs, consoleObj, "error", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_console_error));
    mjs_set(mjs, consoleObj, "debug", ~0, mjs_mk_foreign_func(mjs, (mjs_func_ptr_t)js_console_debug));
    mjs_set(mjs, global, "console", ~0, consoleObj);

    mjs_val_t res = mjs_mk_undefined();
    mjs_err_t err = mjs_exec(mjs, source.c_str(), &res);
    if(err != MJS_OK) {
        const char* errMsg = mjs_strerror(mjs, err);
        g_js_output += "[JS ERROR] ";
        g_js_output += (errMsg ? errMsg : "erreur syntaxe/runtime");
        g_js_output += "\n";
    } else if(g_js_output.empty() && !mjs_is_undefined(res)) {
        g_js_output = formatMjsValue(mjs, res) + "\n";
    }

    mjs_destroy(mjs);
    return env->NewStringUTF(g_js_output.c_str());
}
