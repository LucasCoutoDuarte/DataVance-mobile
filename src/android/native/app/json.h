#pragma once
// Minimal JSON writer.

#include <cmath>
#include <cstdio>
#include <string>

namespace dv {

class Json {
public:
    Json& raw(const std::string& s) { comma(); out_ += s; return *this; }
    Json& key(const char* k) { comma(); quote(k); out_ += ':'; pending_value_ = true; return *this; }
    Json& str(const std::string& s) { comma(); quote(s); return *this; }
    Json& num(double v) {
        comma();
        if (!std::isfinite(v)) { out_ += "null"; return *this; }
        char buf[40];
        std::snprintf(buf, sizeof buf, "%.12g", v);
        out_ += buf;
        return *this;
    }
    Json& integer(long long v) { comma(); out_ += std::to_string(v); return *this; }
    Json& boolean(bool v) { comma(); out_ += v ? "true" : "false"; return *this; }
    Json& begin_obj() { comma(); out_ += '{'; first_ = true; return *this; }
    Json& end_obj() { out_ += '}'; first_ = false; return *this; }
    Json& begin_arr() { comma(); out_ += '['; first_ = true; return *this; }
    Json& end_arr() { out_ += ']'; first_ = false; return *this; }

    Json& kstr(const char* k, const std::string& v) { return key(k).str(v); }
    Json& knum(const char* k, double v) { return key(k).num(v); }
    Json& kint(const char* k, long long v) { return key(k).integer(v); }
    Json& kbool(const char* k, bool v) { return key(k).boolean(v); }

    const std::string& text() const { return out_; }

private:
    void comma() {
        if (pending_value_) { pending_value_ = false; return; }
        if (!first_) out_ += ',';
        first_ = false;
    }
    void quote(const std::string& s) {
        out_ += '"';
        for (unsigned char c : s) {
            switch (c) {
                case '"': out_ += "\\\""; break;
                case '\\': out_ += "\\\\"; break;
                case '\n': out_ += "\\n"; break;
                case '\r': out_ += "\\r"; break;
                case '\t': out_ += "\\t"; break;
                default:
                    if (c < 0x20) {
                        char buf[8];
                        std::snprintf(buf, sizeof buf, "\\u%04x", c);
                        out_ += buf;
                    } else {
                        out_ += static_cast<char>(c);
                    }
            }
        }
        out_ += '"';
    }

    std::string out_;
    bool first_ = true;
    bool pending_value_ = false;
};

} // namespace dv
