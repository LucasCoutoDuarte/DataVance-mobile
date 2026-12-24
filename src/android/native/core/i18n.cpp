#include "i18n.h"
#include <algorithm>
#include <array>
#include <set>
#include <unordered_map>

namespace datavance {
namespace i18n {

// One table per area of the program (i18n_text_*.cpp)
Table table_ui();
Table table_reports();
Table table_data();
Table table_charts();
Table table_ai();

std::vector<Table> tables() { return { table_ui(), table_reports(), table_data(), table_charts(), table_ai() }; }

namespace {
Language g_lang = Language::PT_BR;

using Row = std::array<std::string, 3>;
const std::unordered_map<std::string, Row>& index() {
    static const std::unordered_map<std::string, Row> m = [] {
        std::unordered_map<std::string, Row> t;
        for (const Table& tb : tables())
            for (size_t i = 0; i < tb.count; ++i) {
                const Entry& e = tb.items[i];
                t[e.key] = { e.pt ? e.pt : "", e.en ? e.en : "", e.es ? e.es : "" };
            }
        return t;
    }();
    return m;
}
} // namespace

void set_language(Language lang) { g_lang = lang; }
Language get_language() { return g_lang; }

const std::string& tr(const char* key) {
    if (!key) key = "";
    auto it = index().find(key);
    if (it != index().end()) {
        const std::string& s = it->second[(int)g_lang];
        if (!s.empty()) return s;
        if (!it->second[0].empty()) return it->second[0];
    }
    static std::set<std::string> missing;      // stable references for unknown keys
    return *missing.insert(key).first;
}

std::wstring trw(const char* key) { return widen(tr(key)); }

std::string trf(const char* key, std::initializer_list<std::string> args) {
    const std::string& t = tr(key);
    std::string out;
    for (size_t i = 0; i < t.size(); ++i) {
        if (t[i] == '{') {
            size_t j = i + 1, n = 0;
            while (j < t.size() && t[j] >= '0' && t[j] <= '9') n = n * 10 + (size_t)(t[j++] - '0');
            if (j > i + 1 && j < t.size() && t[j] == '}' && n < args.size()) {
                out += *(args.begin() + n);
                i = j;
                continue;
            }
        }
        out += t[i];
    }
    return out;
}

std::wstring trfw(const char* key, std::initializer_list<std::string> args) { return widen(trf(key, args)); }

const char* lookup(const char* key, Language lang) {
    auto it = index().find(key ? key : "");
    if (it == index().end() || it->second[(int)lang].empty()) return nullptr;
    return it->second[(int)lang].c_str();
}

const char* language_code(Language lang) {
    return lang == Language::EN ? "en" : lang == Language::ES ? "es" : "pt-BR";
}

Language language_from_code(const std::string& code) {
    return code == "en" ? Language::EN : code == "es" ? Language::ES : Language::PT_BR;
}

bool decimal_comma() { return g_lang != Language::EN; }

// wchar_t has 32 bits on Android and 16 on Windows (surrogate pairs)
std::wstring widen(const std::string& s) {
    std::wstring o;
    for (size_t i = 0; i < s.size();) {
        unsigned char c = (unsigned char)s[i];
        int n = c < 0x80 ? 0 : c >= 0xF0 ? 3 : c >= 0xE0 ? 2 : c >= 0xC0 ? 1 : -1;
        if (n < 0 || i + n >= s.size()) { ++i; continue; }
        unsigned long cp = n == 0 ? c : c & (0x3F >> n);
        for (int k = 1; k <= n; ++k) cp = (cp << 6) | ((unsigned char)s[i + k] & 0x3F);
        i += n + 1;
        if (sizeof(wchar_t) == 2 && cp > 0xFFFF) {
            o += (wchar_t)(0xD800 + ((cp - 0x10000) >> 10));
            o += (wchar_t)(0xDC00 + ((cp - 0x10000) & 0x3FF));
        } else o += (wchar_t)cp;
    }
    return o;
}

std::string narrow(const std::wstring& w) {
    std::string o;
    for (size_t i = 0; i < w.size(); ++i) {
        unsigned long cp = (unsigned long)w[i];
        if (sizeof(wchar_t) == 2 && cp >= 0xD800 && cp < 0xDC00 && i + 1 < w.size())
            cp = 0x10000 + ((cp - 0xD800) << 10) + ((unsigned long)w[++i] - 0xDC00);
        if (cp < 0x80) o += (char)cp;
        else if (cp < 0x800) { o += (char)(0xC0 | (cp >> 6)); o += (char)(0x80 | (cp & 0x3F)); }
        else if (cp < 0x10000) { o += (char)(0xE0 | (cp >> 12)); o += (char)(0x80 | ((cp >> 6) & 0x3F)); o += (char)(0x80 | (cp & 0x3F)); }
        else { o += (char)(0xF0 | (cp >> 18)); o += (char)(0x80 | ((cp >> 12) & 0x3F)); o += (char)(0x80 | ((cp >> 6) & 0x3F)); o += (char)(0x80 | (cp & 0x3F)); }
    }
    return o;
}

std::string clip(const std::string& s, size_t max_chars, const char* tail) {
    if (text_width(s) <= max_chars) return s;
    size_t keep = max_chars - std::min(max_chars, text_width(tail)), p = 0;
    for (size_t n = 0; p < s.size(); ++p)
        if (((unsigned char)s[p] & 0xC0) != 0x80 && n++ == keep) break;
    return s.substr(0, p) + tail;
}

size_t text_width(std::string_view s) {
    size_t n = 0;
    for (unsigned char c : s) if ((c & 0xC0) != 0x80) ++n;
    return n;
}

} // namespace i18n
} // namespace datavance
