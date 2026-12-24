#include "engine.h"

#include "../core/i18n.h"
#include "../core/ai_prompts.h"
#include "../core/ancova.h"
#include "../core/anova.h"
#include "../core/correlation.h"
#include "../core/descriptive.h"
#include "../core/distributions.h"
#include "../core/effect_size.h"
#include "../core/field_layout.h"
#include "../core/mean_tests.h"
#include "../core/multivariate.h"
#include "../core/nonlinear.h"
#include "../core/nonparametric.h"
#include "../core/normality.h"
#include "../core/regression.h"
#include "../core/repeated.h"
#include "../data/demo_data.h"
#include "../data/docx_writer.h"
#include "../data/file_io.h"
#include "../data/manual.h"
#include "json.h"

#include <algorithm>
#include <cmath>
#include <cstring>
#include <functional>
#include <iomanip>
#include <limits>
#include <map>
#include <mutex>
#include <set>
#include <sstream>
#include <stdexcept>

namespace datavance {
namespace mobile {
namespace {

// ------------------------------------------------------------------ messages and numbers

struct InputError : std::runtime_error { using std::runtime_error::runtime_error; };
[[noreturn]] void show_input_error(const std::string& message) { throw InputError(message); }

// Texts that exist only in the app
std::string T(const char* pt, const char* en, const char* es) {
    switch (i18n::get_language()) {
        case i18n::Language::EN: return en;
        case i18n::Language::ES: return es;
        default: return pt;
    }
}

std::string num(double v, int dec = 4) {
    if (std::isnan(v)) return "–";
    if (std::isinf(v)) return v > 0 ? "∞" : "-∞";
    std::ostringstream o;
    if (v != 0.0 && (std::fabs(v) >= 1e9 || std::fabs(v) < 0.5 * std::pow(10.0, -dec))) o << std::scientific << std::setprecision(2) << v;
    else o << std::fixed << std::setprecision(dec) << v;
    std::string s = o.str();
    if (i18n::decimal_comma()) std::replace(s.begin(), s.end(), '.', ',');
    return s;
}
std::string pval(double p) { return std::isnan(p) ? "–" : p < 0.0001 ? "< " + num(0.0001) : num(p); }
std::string pstr(double p) { return p < 0.0001 ? "p < " + num(0.0001) : "p = " + num(p); }
std::string sig_text(double p) {
    return p < 0.01 ? T("significativo a 1%", "significant at 1%", "significativo al 1%")
         : p < 0.05 ? T("significativo a 5%", "significant at 5%", "significativo al 5%")
                    : T("não significativo", "not significant", "no significativo");
}
std::string trimmed(std::string s) {
    while (!s.empty() && (unsigned char)s.back() <= ' ') s.pop_back();
    size_t i = 0;
    while (i < s.size() && (unsigned char)s[i] <= ' ') ++i;
    return s.substr(i);
}

// The reports of the core are written without accents in Portuguese; on the screen the titles and notes get them back
std::string accents(const std::string& s) {
    if (i18n::get_language() != i18n::Language::PT_BR) return s;
    static const std::map<std::string, std::string> words = {
        { "medias", "médias" }, { "media", "média" }, { "analise", "análise" }, { "analises", "análises" }, { "residuo", "resíduo" }, { "residuos", "resíduos" },
        { "numerica", "numérica" }, { "numericas", "numéricas" }, { "numerico", "numérico" }, { "numericos", "numéricos" }, { "numero", "número" }, { "numeros", "números" },
        { "ha", "há" }, { "nao", "não" }, { "sao", "são" }, { "sera", "será" }, { "ja", "já" }, { "ate", "até" }, { "so", "só" }, { "tambem", "também" }, { "apos", "após" }, { "tres", "três" },
        { "unica", "única" }, { "unico", "único" }, { "variavel", "variável" }, { "variaveis", "variáveis" }, { "covariavel", "covariável" }, { "covariancia", "covariância" }, { "variancia", "variância" }, { "variancias", "variâncias" }, { "minimo", "mínimo" }, { "minimos", "mínimos" },
        { "maximo", "máximo" }, { "maxima", "máxima" }, { "possivel", "possível" }, { "necessario", "necessário" }, { "necessaria", "necessária" }, { "necessarios", "necessários" }, { "necessarias", "necessárias" },
        { "nivel", "nível" }, { "niveis", "níveis" }, { "botao", "botão" }, { "padrao", "padrão" }, { "valido", "válido" }, { "validos", "válidos" }, { "invalido", "inválido" }, { "invalida", "inválida" },
        { "grafico", "gráfico" }, { "cabecalho", "cabeçalho" }, { "diferenca", "diferença" }, { "diferencas", "diferenças" }, { "celula", "célula" }, { "celulas", "células" }, { "varias", "várias" }, { "varios", "vários" },
        { "polinomio", "polinômio" }, { "criterio", "critério" }, { "criterios", "critérios" }, { "estatistica", "estatística" }, { "parametricos", "paramétricos" }, { "regressao", "regressão" }, { "quadratica", "quadrática" },
        { "cubica", "cúbica" }, { "logistica", "logística" }, { "logistico", "logístico" }, { "quadratico", "quadrático" }, { "plato", "platô" }, { "comecar", "começar" }, { "comeca", "começa" }, { "matematica", "matemática" },
        { "razao", "razão" }, { "expressao", "expressão" }, { "voce", "você" }, { "inicio", "início" }, { "formulario", "formulário" }, { "parametros", "parâmetros" }, { "indice", "índice" }, { "proximo", "próximo" },
        { "area", "área" }, { "linhas", "linhas" }, { "tecnica", "técnica" }, { "epoca", "época" }, { "epocas", "épocas" }, { "identicos", "idênticos" }, { "identicas", "idênticas" }, { "constantes", "constantes" }, { "cubico", "cúbico" } };
    std::string out, w;
    auto flush = [&] {
        if (w.empty()) return;
        std::string low = w;
        for (char& c : low) c = (char)std::tolower((unsigned char)c);
        std::string r;
        auto it = words.find(low);
        if (it != words.end()) r = it->second;
        else if (low.size() >= 5 && low.compare(low.size() - 3, 3, "cao") == 0) r = low.substr(0, low.size() - 3) + "ção";
        else if (low.size() >= 6 && low.compare(low.size() - 4, 4, "coes") == 0) r = low.substr(0, low.size() - 4) + "ções";
        if (r.empty() || (w != low && w.substr(1) != low.substr(1))) out += w;       // unknown, or in capitals
        else {
            if (w[0] != low[0]) {
                if ((unsigned char)r[0] < 0x80) r[0] = w[0];
                else r[1] = (char)(r[1] - 0x20);                                        // á -> Á in UTF-8
            }
            out += r;
        }
        w.clear();
    };
    bool in_word = false;                        // letters glued to an accented one belong to a word that is already right
    for (size_t i = 0; i < s.size(); ++i) {
        unsigned char c = (unsigned char)s[i];
        if (c >= 0x80) { out += w; w.clear(); out += s[i]; in_word = true; }
        else if (std::isalpha(c) && !in_word) w += s[i];
        else if (std::isalpha(c)) out += s[i];
        else { flush(); out += s[i]; in_word = false; }
    }
    flush();
    size_t g = out.find("o Grau");
    if (g != std::string::npos && g > 0 && std::isdigit((unsigned char)out[g - 1])) out.replace(g, 1, "º");   // 2o Grau
    return out;
}

struct Options {
    const dv::OptionMap& m;
    std::string text(const char* k, const std::string& def = "") const { auto it = m.find(k); return it == m.end() ? def : it->second; }
    int integer(const char* k, int def) const {
        auto it = m.find(k);
        if (it == m.end()) return def;
        char* end = nullptr;
        long v = std::strtol(it->second.c_str(), &end, 10);
        return end == it->second.c_str() ? def : (int)std::max(-2000000000L, std::min(2000000000L, v));
    }
    double real(const char* k) const {
        auto it = m.find(k);
        return it == m.end() ? std::nan("") : data::FileIO::parse_number(it->second);
    }
    double alpha() const { return text("alpha") == "0.01" ? 0.01 : 0.05; }
};

// ------------------------------------------------------------------ what an analysis returns

struct ScatterSpec {
    std::string title, x_label, y_label, note;
    struct Series { std::string name; std::vector<double> x, y, err; };
    std::vector<Series> series;
    std::vector<std::string> x_names;
};

struct MeansBlock { std::string title, test; double dms; std::vector<core::TreatmentMean> means; bool strict, dunnett; };
std::vector<MeansBlock>* g_means = nullptr;       // filled while one analysis runs (calls are serialized)

void record_means(const std::string& title, const core::MeanComparisonResult& r) {
    if (g_means) g_means->push_back({ trimmed(title), r.test_name, r.dms_value, r.ranked_means, r.alpha < 0.03, r.test_type == core::MeanTestType::Dunnett });
}

struct Output {
    std::string report, response;
    core::AnovaResult anova;
    std::vector<core::TreatmentMean> adjusted;
    bool ancova = false;
    std::vector<double> fitted, residuals, x, y;
    core::RegressionResult regression;
    ScatterSpec profile;
};

#include "input.inc"
#include "anova.inc"
#include "layout.inc"

// ------------------------------------------------------------------ blocks of the result

using dv::Json;

struct Result {
    Json blocks;
    std::string title, report, data;
    int design = -1;
    Result() { blocks.begin_arr(); }

    void lines(const std::string& title_, const std::vector<std::string>& v) {
        blocks.begin_obj().kstr("type", "text").kstr("title", accents(title_)).key("lines").begin_arr();
        for (const auto& s : v) blocks.str(accents(s));
        blocks.end_arr().end_obj();
    }
    void table(const std::string& title_, const std::vector<std::string>& head, const std::vector<std::vector<std::string>>& rows,
               const std::string& note = "") {
        blocks.begin_obj().kstr("type", "table").kstr("title", accents(title_)).kstr("note", accents(trimmed(note))).key("head");
        strings(head);
        blocks.key("rows").begin_arr();
        for (const auto& r : rows) strings(r);
        blocks.end_arr().end_obj();
    }
    void strings(const std::vector<std::string>& v) { blocks.begin_arr(); for (const auto& s : v) blocks.str(s); blocks.end_arr(); }
    void numbers(const char* k, const std::vector<double>& v) { blocks.key(k).begin_arr(); for (double x : v) blocks.num(x); blocks.end_arr(); }
    void bars(const std::string& title_, const std::string& y, const std::vector<core::TreatmentMean>& m, bool strict) {
        if (m.empty() || m.size() > 40) return;
        blocks.begin_obj().kstr("type", "bars").kstr("title", accents(title_)).kstr("y", y).key("items").begin_arr();
        for (const auto& t : m)
            blocks.begin_obj().kstr("label", t.label).knum("mean", t.mean).knum("se", t.std_error).kstr("group", strict ? t.group_1 : t.group_5).end_obj();
        blocks.end_arr().end_obj();
    }
    void plot(const ScatterSpec& s) {
        blocks.begin_obj().kstr("type", "lines").kstr("title", accents(s.title)).kstr("x", s.x_label).kstr("y", s.y_label).kstr("note", trimmed(s.note)).key("names");
        strings(s.x_names);
        blocks.key("series").begin_arr();
        for (const auto& se : s.series) {
            blocks.begin_obj().kstr("name", se.name);
            numbers("x", se.x); numbers("y", se.y); numbers("err", se.err);
            blocks.end_obj();
        }
        blocks.end_arr().end_obj();
    }
    // Points with an optional curve; labels name the points (PCA)
    void scatter(const std::string& title_, const std::string& xl, const std::string& yl, const std::vector<double>& x, const std::vector<double>& y,
                 const std::vector<double>& cx = {}, const std::vector<double>& cy = {}, const std::vector<std::string>& labels = {}, const std::string& note = "") {
        blocks.begin_obj().kstr("type", "scatter").kstr("title", accents(title_)).kstr("x", xl).kstr("y", yl).kstr("note", note);
        numbers("px", x); numbers("py", y); numbers("cx", cx); numbers("cy", cy);
        blocks.key("labels"); strings(labels);
        blocks.end_obj();
    }
    std::string json() {
        blocks.end_arr();
        Json o;
        o.begin_obj().kbool("ok", true).kstr("title", accents(trimmed(title))).key("blocks").raw(blocks.text()).kstr("report", report).kstr("data", data).kint("design", design).end_obj();
        return o.text();
    }
};

const char* kMeansNote[3] = { "Médias seguidas da mesma letra não diferem entre si.", "Means followed by the same letter do not differ.",
                              "Las medias seguidas de la misma letra no difieren entre sí." };

void means_tables(Result& r, const std::vector<MeansBlock>& v, const std::string& alpha) {
    for (const auto& b : v) {
        std::vector<std::vector<std::string>> rows;
        bool letters = false;
        for (const auto& m : b.means) {
            const std::string& g = b.strict ? m.group_1 : m.group_5;
            if (!g.empty()) letters = true;
            rows.push_back({ m.label, num(m.mean, 2), g, num(m.std_error, 2), std::to_string(m.n) });
        }
        std::string note = b.test + alpha + (b.dms > 0 ? " · " + T("DMS", "LSD", "DMS") + " = " + num(b.dms) : "") + ".";
        if (letters && !b.dunnett) note += " " + T(kMeansNote[0], kMeansNote[1], kMeansNote[2]);
        r.table(b.title.empty() ? T("Comparação de médias", "Mean comparison", "Comparación de medias") : b.title,
                { "", T("Média", "Mean", "Media"), "", T("EP", "SE", "EE"), "n" }, rows, note);
    }
}

void residual_blocks(Result& r, const Output& o) {
    std::vector<std::string> lines;
    if (o.residuals.size() >= 3) {
        auto sw = core::NormalityEngine::run_shapiro_wilk(o.residuals);
        if (sw.ok) lines.push_back("Shapiro-Wilk: W = " + num(sw.statistic) + ", " + pstr(sw.p_value) + ". " +
            (sw.p_value < 0.05 ? T("Os resíduos não seguem a normal.", "The residuals are not normal.", "Los residuos no siguen la normal.")
                               : T("Sem evidência contra a normalidade.", "No evidence against normality.", "Sin evidencia contra la normalidad.")));
    }
    auto lv = core::AnovaEngine::levene_test(o.anova.treatment_groups);
    if (lv.ok) lines.push_back("Levene: F = " + num(lv.f, 2) + ", " + pstr(lv.p) + ". " +
        (lv.p < 0.05 ? T("As variâncias diferem entre os tratamentos.", "The variances differ among treatments.", "Las varianzas difieren entre los tratamientos.")
                     : T("Sem evidência contra variâncias iguais.", "No evidence against equal variances.", "Sin evidencia contra varianzas iguales.")));
    if (!lines.empty()) r.lines(T("Pressupostos", "Assumptions", "Supuestos"), lines);
    if (o.residuals.size() >= 4 && o.residuals.size() == o.fitted.size() && o.anova.ms_error > 0) {
        std::vector<double> z;
        for (double e : o.residuals) z.push_back(e / std::sqrt(o.anova.ms_error));
        double lo = *std::min_element(o.fitted.begin(), o.fitted.end()), hi = *std::max_element(o.fitted.begin(), o.fitted.end());
        std::string ylab = T("Resíduo padronizado", "Standardized residual", "Residuo estandarizado");
        r.scatter(T("Resíduos × valores ajustados", "Residuals × fitted values", "Residuos × valores ajustados"), T("Valor ajustado", "Fitted value", "Valor ajustado"), ylab,
                  o.fitted, z, { lo, hi }, { 0, 0 }, {}, T("O esperado é uma nuvem sem padrão em torno de zero.", "Expect a cloud without pattern around zero.", "Se espera una nube sin patrón alrededor de cero."));
        std::vector<double> s = z, q;
        std::sort(s.begin(), s.end());
        size_t n = s.size();
        double a = n <= 10 ? 0.375 : 0.5;                        // as ppoints() in R
        for (size_t i = 0; i < n; ++i) q.push_back(math::normal_inv_cdf((i + 1 - a) / (n + 1 - 2 * a)));
        auto quart = [&](const std::vector<double>& v, double p) { double h = (n - 1) * p; size_t k = (size_t)h; return v[k] + (h - k) * (v[std::min(k + 1, n - 1)] - v[k]); };
        double b = (quart(s, 0.75) - quart(s, 0.25)) / (quart(q, 0.75) - quart(q, 0.25)), c = quart(s, 0.25) - b * quart(q, 0.25);
        r.scatter(T("Normal Q-Q dos resíduos", "Normal Q-Q of the residuals", "Q-Q normal de los residuos"), T("Quantil da normal", "Normal quantile", "Cuantil normal"), ylab,
                  q, s, { q.front(), q.back() }, { c + b * q.front(), c + b * q.back() }, {},
                  T("Pontos perto da reta indicam normalidade.", "Points near the line indicate normality.", "Los puntos cerca de la recta indican normalidad."));
    }
}

void regression_chart(Result& r, const core::RegressionResult& reg, const std::vector<double>& x, const std::vector<double>& y,
                      const std::string& xl, const std::string& yl, const std::string& title) {
    std::vector<double> cx, cy;
    double lo = *std::min_element(x.begin(), x.end()), hi = *std::max_element(x.begin(), x.end());
    for (int i = 0; i <= 80; ++i) { cx.push_back(lo + (hi - lo) * i / 80); cy.push_back(core::RegressionEngine::predict(reg, cx.back())); }
    r.scatter(title, xl, yl, x, y, cx, cy);
}

std::string equation(std::string s) {
    auto all = [&](const std::string& a, const std::string& b) { for (size_t p = 0; (p = s.find(a, p)) != std::string::npos; p += b.size()) s.replace(p, a.size(), b); };
    if (i18n::decimal_comma()) for (size_t i = 1; i + 1 < s.size(); ++i) if (s[i] == '.' && std::isdigit((unsigned char)s[i - 1]) && std::isdigit((unsigned char)s[i + 1])) s[i] = ',';
    all("*", "·"); all("^2", "²"); all("^3", "³"); all("^4", "⁴");
    return s;
}

void anova_table(Result& r, const core::AnovaResult& a) {
    std::vector<std::vector<std::string>> rows;
    for (const auto& w : a.table)
        rows.push_back({ accents(w.source), std::to_string(w.df), num(w.ss, 2), w.kind == core::RowKind::Total ? "" : num(w.ms, 2),
                         w.has_f ? trimmed(num(w.f_calc, 2) + " " + w.significance) : "", w.has_f ? pval(w.p_value) : "" });
    r.table(T("Quadro da ANOVA", "ANOVA table", "Cuadro del ANOVA"),
            { T("FV", "Source", "FV"), T("GL", "DF", "GL"), T("SQ", "SS", "SC"), T("QM", "MS", "CM"), "F", "p" }, rows);
}

// ------------------------------------------------------------------ sections

void anova_section(Result& r, const std::string& text, const Options& opt) {
    InputTable t = read_input_table(text, opt.text("roles"));
    if (t.rows() == 0) show_input_error(tr("ui.nao_ha_dados_para_analisar_cole_ou_digite"));
    std::vector<MeansBlock> means;
    g_means = &means;
    Output o;
    run_anova(t, opt, o);
    g_means = nullptr;
    const core::AnovaResult& a = o.anova;
    const double alpha = opt.alpha();
    r.title = a.design_name;
    r.report = o.report;

    std::vector<std::string> head;
    for (const auto& w : a.table)
        if (w.has_f && w.kind != core::RowKind::Block && w.kind != core::RowKind::Row && w.kind != core::RowKind::Column)
            head.push_back(w.source + ": F = " + num(w.f_calc, 2) + ", " + pstr(w.p_value) + " (" + sig_text(w.p_value) + ")");
    std::string cv = T("Média geral ", "Overall mean ", "Media general ") + num(a.grand_mean, 2) + " · CV " + num(a.cv_percent, 2) + "%";
    if (a.cv_percent_b > 0) cv += " (A), " + num(a.cv_percent_b, 2) + "% (B)";
    if (a.n_missing > 0) cv += " · " + std::to_string(a.n_missing) + T(" parcela(s) estimada(s)", " estimated plot(s)", " parcela(s) estimada(s)");
    head.push_back(cv);
    r.lines(trimmed(a.design_name), head);
    anova_table(r, a);
    if (a.has_sphericity) {
        std::vector<std::string> v;
        if (a.sphericity_testable) v.push_back("Mauchly: W = " + num(a.mauchly_w) + ", " + pstr(a.mauchly_p));
        v.push_back("Greenhouse-Geisser: ε = " + num(a.gg_eps) + ", " + pstr(a.p_gg_b) + T(" (tempo), ", " (time), ", " (tiempo), ") + pval(a.p_gg_ab) + T(" (interação)", " (interaction)", " (interacción)"));
        v.push_back("Huynh-Feldt: ε = " + num(a.hf_eps) + ", " + pstr(a.p_hf_b) + T(" (tempo), ", " (time), ", " (tiempo), ") + pval(a.p_hf_ab) + T(" (interação)", " (interaction)", " (interacción)"));
        r.lines(T("Esfericidade", "Sphericity", "Esfericidad"), v);
    }
    for (const auto& w : a.table)
        if (w.has_f && w.kind == core::RowKind::Interaction && w.p_value < alpha) {
            r.lines(T("Interação significativa", "Significant interaction", "Interacción significativa"),
                    { T("Compare um fator dentro de cada nível do outro (desdobramento). As médias gerais de cada fator pedem cautela.",
                        "Compare one factor within each level of the other. Read the overall means of each factor with caution.",
                        "Compare un factor dentro de cada nivel del otro (desglose). Las medias generales de cada factor exigen cautela.") });
            break;
        }

    const std::string ylab = o.response.empty() ? T("Média", "Mean", "Media") : o.response;
    int ab = a.levels_a * a.levels_b;
    bool two = ab > 0 && a.levels_c == 0 && (int)a.treatment_means.size() >= ab;
    if (!o.profile.series.empty()) r.plot(o.profile);
    else if (two) {
        // The factor with fewer levels becomes the lines
        bool swap = a.levels_a > a.levels_b;
        int nl = swap ? a.levels_b : a.levels_a, nx = swap ? a.levels_a : a.levels_b;
        std::vector<std::string> fn;
        for (const auto& w : a.table) if (w.has_f && w.kind == core::RowKind::Factor) fn.push_back(w.source);
        if (nl <= 8 && fn.size() >= 2) {
            ScatterSpec s;
            s.title = T("Interação: ", "Interaction: ", "Interacción: ") + fn[swap ? 1 : 0] + " × " + fn[swap ? 0 : 1];
            s.x_label = fn[swap ? 0 : 1];
            s.y_label = ylab;
            const auto &ln = swap ? a.names_b : a.names_a, &xn = swap ? a.names_a : a.names_b;
            for (int i = 0; i < nl; ++i) {
                ScatterSpec::Series se;
                se.name = i < (int)ln.size() ? ln[i] : std::to_string(i + 1);
                for (int j = 0; j < nx; ++j) { se.x.push_back(j); se.y.push_back(a.treatment_means[swap ? j * a.levels_b + i : i * a.levels_b + j].mean); }
                s.series.push_back(se);
            }
            for (int j = 0; j < nx; ++j) s.x_names.push_back(j < (int)xn.size() ? xn[j] : std::to_string(j + 1));
            r.plot(s);
        }
    }
    if (o.ancova) {
        std::vector<std::vector<std::string>> rows;
        for (const auto& m : o.adjusted) rows.push_back({ m.label, num(m.mean, 2), alpha < 0.03 ? m.group_1 : m.group_5, num(m.std_error, 2), std::to_string(m.n) });
        r.table(T("Médias ajustadas pela covariável", "Covariate-adjusted means", "Medias ajustadas por la covariable"),
                { "", T("Média", "Mean", "Media"), "", T("EP", "SE", "EE"), "n" }, rows, "Tukey. " + T(kMeansNote[0], kMeansNote[1], kMeansNote[2]));
        r.bars(T("Médias ajustadas ± erro padrão", "Adjusted means ± standard error", "Medias ajustadas ± error estándar"), ylab, o.adjusted, alpha < 0.03);
    } else {
        means_tables(r, means, std::string(", α = ") + (alpha < 0.03 ? "1%" : "5%"));
        // One chart for a single factor; one per factor in the factorials
        int n_charts = a.levels_c > 0 ? 3 : ab > 0 ? 2 : 1;
        for (int i = 0; i < n_charts && i < (int)means.size(); ++i)
            r.bars((means[i].title.empty() ? T("Médias", "Means", "Medias") : trimmed(means[i].title.substr(0, means[i].title.find(" (")))) + T(" ± erro padrão", " ± standard error", " ± error estándar"), ylab, means[i].means, means[i].strict);
    }
    if (!o.x.empty() && o.regression.error_message.empty()) {
        r.lines(T("Regressão nos níveis quantitativos", "Regression on the quantitative levels", "Regresión en los niveles cuantitativos"),
                { equation(o.regression.equation_str), "R² = " + num(o.regression.r_squared) });
        regression_chart(r, o.regression, o.x, o.y, "X", ylab, T("Médias e curva indicada", "Means and suggested curve", "Medias y curva indicada"));
    }

    // Contrasts and number of replicates use the ANOVA just calculated
    std::string contrasts = opt.text("contrasts");
    if (!trimmed(contrasts).empty()) {
        if (o.ancova || a.cv_percent_b > 0.0) show_input_error(o.ancova ? tr("ui.a_ultima_analise_foi_uma_ancova_as_medias") : tr("ui.em_parcelas_subdivididas_as_combinacoes_a"));
        std::vector<std::pair<std::string, std::vector<double>>> list;
        std::string errors, line;
        std::istringstream in(contrasts);
        int n = 0;
        while (std::getline(in, line)) {
            if (trimmed(line).empty()) continue;
            ++n;
            std::string name, err;
            std::vector<double> coef;
            if (!parse_contrast_line(line, a.treatment_means, name, coef, err)) errors += tr("ui.linha_2") + std::to_string(n) + " ('" + trimmed(line) + "'): " + err + ".\n";
            else list.push_back({ name, coef });
        }
        if (list.empty()) show_input_error(errors);
        auto cs = core::AnovaEngine::run_contrasts(a, list, alpha);
        std::vector<std::vector<std::string>> rows;
        for (const auto& c : cs.lines) {
            if (!c.error.empty()) { errors += c.name + ": " + c.error + "\n"; continue; }
            rows.push_back({ c.name, num(c.estimate, 3), num(c.f, 2), pval(c.p), pval(c.p_scheffe) });
        }
        std::string note = cs.all_orthogonal ? T("Contrastes ortogonais.", "Orthogonal contrasts.", "Contrastes ortogonales.")
                                             : T("Há contrastes não ortogonais; prefira o p de Scheffé.", "Some contrasts are not orthogonal; prefer the Scheffé p.", "Hay contrastes no ortogonales; prefiera el p de Scheffé.");
        r.table(T("Contrastes", "Contrasts", "Contrastes"), { "", T("Estimativa", "Estimate", "Estimación"), "F", "p", "p Scheffé" }, rows, errors.empty() ? note : note + "\n" + errors);
        r.report += "\n\n" + cs.report;
        if (!errors.empty()) r.report += tr("ui.linhas_ignoradas") + errors;
    }
    if (!trimmed(opt.text("delta")).empty()) {
        double delta = opt.real("delta");
        if (!(delta > 0.0) || delta > 1000.0) show_input_error(tr("ui.informe_a_diferenca_a_detectar_em_da"));
        int power = opt.integer("power", 80);
        auto plan = core::es::plan_replications(a, delta, power / 100.0, alpha);
        if (!plan.ok) show_input_error(plan.error);
        std::vector<std::vector<std::string>> rows;
        for (const auto& p : plan.rows) rows.push_back({ std::to_string(p.r), num(100 * p.power, 1) + "%", num(p.dms_pct, 1) + "%" });
        r.table(T("Quantas repetições usar", "How many replicates to use", "Cuántas repeticiones usar"),
                { T("Repetições", "Replicates", "Repeticiones"), T("Poder", "Power", "Potencia"), T("DMS Tukey", "Tukey HSD", "DMS Tukey") }, rows,
                plan.r_needed > 0 ? T("Repetições necessárias: ", "Replicates needed: ", "Repeticiones necesarias: ") + std::to_string(plan.r_needed) + "."
                                  : T("Seriam necessárias mais de 20 repetições.", "More than 20 replicates would be needed.", "Harían falta más de 20 repeticiones."));
        r.report += "\n\n" + plan.report;
    }
    residual_blocks(r, o);
}

void regression_section(Result& r, const std::string& text, const Options& opt) {
    InputTable t = read_input_table(text, "");
    std::vector<double> x, y;
    std::string note, xn, yn;
    if (!read_xy(t, x, y, note, xn, yn)) show_input_error(tr("ui.nao_ha_colunas_numericas_para_a_regressao"));
    int model = opt.integer("model", 0);
    core::RegressionResult reg;
    if (model >= 4) {
        if (model == 9) {
            auto cmp = core::nl::compare_all(x, y);
            if (cmp.best < 0) show_input_error(tr("ui.nenhum_modelo_pode_ser_ajustado_a_estes") + cmp.report);
            reg = cmp.fits[cmp.best];
            std::vector<std::vector<std::string>> rows;
            for (size_t i = 0; i < cmp.fits.size(); ++i) {
                const auto& f = cmp.fits[i];
                if (f.error_message.empty()) rows.push_back({ ((int)i == cmp.best ? "✓ " : "") + f.model_name, num(f.r_squared), num(f.aic, 2), num(f.bic, 2) });
            }
            r.table(T("Comparação de modelos", "Model comparison", "Comparación de modelos"), { "", "R²", "AIC", "BIC" }, rows,
                    T("O menor AIC indica o modelo marcado, detalhado a seguir.", "The lowest AIC points to the checked model, detailed below.", "El menor AIC indica el modelo marcado, detallado a continuación."));
            r.report = data_section(note) + cmp.report + "\n" + reg.formatted_report;
        } else {
            reg = core::nl::fit(x, y, model - 3);
            if (!reg.error_message.empty()) show_input_error(reg.error_message);
            r.report = data_section(note) + reg.formatted_report;
        }
    } else {
        int deg = std::max(1, model + 1);
        if ((int)x.size() < deg + 2)
            show_input_error(tr("ui.observacoes_insuficientes_um_polinomio_de") + std::to_string(deg) + tr("ui.precisa_de_pelo_menos") + std::to_string(deg + 2) + tr("ui.pares_x_y_completos"));
        reg = core::RegressionEngine::fit_polynomial(x, y, deg);
        if (!reg.error_message.empty()) show_input_error(reg.error_message);
        r.report = data_section(note) + reg.formatted_report;
    }
    r.title = reg.model_name;
    std::vector<std::string> v = { equation(reg.equation_str), "R² = " + num(reg.r_squared) + (reg.nonlinear ? "" : " · R² " + T("ajustado", "adjusted", "ajustado") + " = " + num(reg.r_squared_adj)) };
    if (!reg.nonlinear) v.push_back("F = " + num(reg.f_calc, 2) + ", " + pstr(reg.p_value) + " (" + sig_text(reg.p_value) + ")");
    if (reg.has_critical_point) {
        bool max = reg.degree == 2 && !reg.coef_scaled.empty() ? reg.coef_scaled.back() < 0 : false;
        v.push_back((max ? T("Ponto de máximo", "Maximum", "Punto máximo") : T("Ponto de mínimo", "Minimum", "Punto mínimo")) + ": X = " + num(reg.x_critical, 2) + ", Y = " + num(reg.y_critical, 2) +
                    (reg.critical_point_in_range ? "" : T(" (fora da faixa estudada)", " (outside the studied range)", " (fuera del rango estudiado)")));
    }
    r.lines(reg.model_name, v);
    regression_chart(r, reg, x, y, xn, yn, T("Dados e curva ajustada", "Data and fitted curve", "Datos y curva ajustada"));
    std::vector<std::vector<std::string>> rows;
    for (const auto& c : reg.coefficients)
        rows.push_back({ accents(c.name), equation(core::RegressionEngine::format_number(c.estimate)), equation(core::RegressionEngine::format_number(c.std_error, 4)), num(c.t_calc, 2), pval(c.p_value) });
    r.table(T("Parâmetros", "Parameters", "Parámetros"), { "", T("Estimativa", "Estimate", "Estimación"), T("EP", "SE", "EE"), "t", "p" }, rows);

    if (x.size() >= 3) {
        double c, tc, p, r5, r1;
        core::RegressionEngine::compute_correlation(x, y, c, tc, p, r5, r1);
        r.lines(T("Correlação de Pearson", "Pearson correlation", "Correlación de Pearson"), { "r = " + num(c) + ", " + pstr(p) + " (" + sig_text(p) + "), n = " + std::to_string(x.size()) });
    }
}

void nonparam_section(Result& r, const std::string& text, const Options& opt) {
    InputTable t = read_input_table(text, "");
    if (t.rows() == 0) show_input_error(tr("ui.nao_ha_dados_para_analisar"));
    int which = opt.integer("test", 0);          // Kruskal-Wallis, Mann-Whitney, Friedman, Bartlett, Cochran
    int k = opt.integer("groups", 0);
    core::NonParametricResult res;
    std::string note;
    if (which == 0 || which == 1 || which == 3) {
        Groups g = build_groups(t, which == 1 ? 2 : k, 0);
        if (!g.error.empty()) show_input_error(g.error);
        note = g.note;
        if (which == 1) {
            if (g.data.size() != 2) show_input_error(tr("ui.o_teste_de_mann_whitney_compara") + std::to_string(g.data.size()) + tr("ui.para_3_ou_mais_grupos_use_kruskal_wallis"));
            res = core::NonParametricEngine::run_mann_whitney(g.data[0], g.data[1], g.names[0], g.names[1]);
        } else {
            if (g.data.size() < 2) show_input_error(tr("ui.sao_necessarios_pelo_menos_2_grupos"));
            res = which == 0 ? core::NonParametricEngine::run_kruskal_wallis(g.data, g.names, opt.alpha()) : core::NonParametricEngine::run_bartlett(g.data, g.names);
        }
    } else {
        TwoWay w = build_two_way(t, k, 0);
        if (!w.error.empty()) show_input_error(w.error);
        if (w.n_missing > 0) show_input_error(tr("ui.ha") + fmt_count(w.n_missing, tr("ui.celula_sem_valor"), tr("ui.celulas_sem_valor")) + tr("ui.na_tabela_tratamentos_x_blocos_este_teste"));
        note = w.note;
        if (which == 2) res = core::NonParametricEngine::run_friedman(w.data, w.trt_names, opt.alpha());
        else {
            std::vector<std::vector<int>> bin(w.data.size());
            for (size_t i = 0; i < w.data.size(); ++i)
                for (double v : w.data[i]) {
                    if (v != 0.0 && v != 1.0) show_input_error(tr("ui.o_teste_q_de_cochran_exige_respostas") + format_value(v) + ".");
                    bin[i].push_back((int)v);
                }
            res = core::NonParametricEngine::run_cochran(bin, w.trt_names);
        }
    }
    r.report = data_section(note) + res.formatted_report;
    r.title = res.test_name;
    if (!res.ok) show_input_error(trimmed(res.formatted_report));
    r.lines(res.test_name, { res.statistic_name + " = " + num(res.statistic) + (res.df > 0 ? T(", GL = ", ", DF = ", ", GL = ") + std::to_string(res.df) : ""),
                             pstr(res.p_value) + " (" + sig_text(res.p_value) + ")" });
    if (!res.mean_ranks.empty() && res.mean_ranks.size() == res.group_names.size()) {
        std::vector<std::vector<std::string>> rows;
        for (size_t i = 0; i < res.group_names.size(); ++i)
            rows.push_back({ res.group_names[i], i < res.sample_sizes.size() ? std::to_string(res.sample_sizes[i]) : "", i < res.rank_sums.size() ? num(res.rank_sums[i], 1) : "", num(res.mean_ranks[i], 2) });
        r.table(T("Postos por grupo", "Ranks by group", "Rangos por grupo"), { "", "n", T("Soma", "Sum", "Suma"), T("Posto médio", "Mean rank", "Rango medio") }, rows);
    }
    if (!res.pairwise.empty()) {
        std::vector<std::vector<std::string>> rows;
        for (const auto& p : res.pairwise) rows.push_back({ p.group1 + " × " + p.group2, num(p.diff, 2), num(p.z_calc, 2), trimmed(pval(p.p_value) + " " + p.significance) });
        r.table(T("Comparações duas a duas", "Pairwise comparisons", "Comparaciones de a pares"), { "", T("Diferença", "Difference", "Diferencia"), "z", "p" }, rows,
                T("Os valores de p já estão ajustados para o número de comparações.", "The p-values are already adjusted for the number of comparisons.", "Los valores p ya están ajustados por el número de comparaciones."));
    }
}

void descriptive_section(Result& r, const std::string& text, const Options& opt) {
    InputTable t = read_input_table(text, opt.text("roles"));
    std::vector<int> cols = t.response_cols();
    // Values typed in one line ("12 13 15"): a single variable
    if (t.rows() == 1 && cols.size() >= 3) {
        std::string col;
        for (int c : cols) col += t.cell(0, c) + "\n";
        t = read_input_table(col, "");
        cols = t.response_cols();
    }
    if (cols.empty()) show_input_error(tr("ui.nao_ha_colunas_numericas_para_analisar"));
    r.title = T("Estatística descritiva", "Descriptive statistics", "Estadística descriptiva");
    if (t.is_long()) r.report += tr("ui.nota_os_testes_de_normalidade_abaixo_usam");
    int shown = 0;
    for (int c : cols) {
        int missing = 0;
        std::vector<double> v = column_values(t, c, &missing);
        std::string name = t.has_header ? t.name(c) : cols.size() == 1 ? T("Variável", "Variable", "Variable") : t.name(c);
        if (v.size() < 3) { r.report += tr("ui.variavel") + name + tr("ui.menos_de_3_valores_validos"); continue; }
        if (missing > 0) r.report += tr("ui.variavel") + name + "': " + fmt_count(missing, tr("ui.valor_ausente_ignorado"), tr("ui.valores_ausentes_ignorados")) + ".\n";
        auto d = core::DescriptiveEngine::compute(v, name);
        auto sw = core::NormalityEngine::run_shapiro_wilk(v);
        auto ks = core::NormalityEngine::run_kolmogorov_smirnov(v);
        r.report += d.formatted_report + "\n\n" + tr("ui.variavel_2") + name + "\n" + sw.formatted_report + "\n\n" + ks.formatted_report + "\n\n";
        if (++shown > 12) continue;              // the report has every variable; the screen, the first ones
        r.table(name, { "", "" }, {
            { "n", std::to_string(d.n) }, { T("Média", "Mean", "Media"), num(d.mean) }, { T("Mediana", "Median", "Mediana"), num(d.median) },
            { T("Moda", "Mode", "Moda"), d.has_mode ? num(d.mode) : "–" }, { T("Mínimo", "Minimum", "Mínimo"), num(d.min_val) }, { T("Máximo", "Maximum", "Máximo"), num(d.max_val) },
            { "Q1", num(d.q1) }, { "Q3", num(d.q3) }, { T("Variância", "Variance", "Varianza"), num(d.variance) }, { T("Desvio padrão", "Std. deviation", "Desv. estándar"), num(d.std_dev) },
            { T("Erro padrão", "Std. error", "Error estándar"), num(d.std_error) }, { "CV (%)", num(d.cv_percent, 2) }, { T("Assimetria", "Skewness", "Asimetría"), num(d.skewness) },
            { T("Curtose", "Kurtosis", "Curtosis"), num(d.kurtosis) } });
        std::vector<std::string> n;
        if (sw.ok) n.push_back("Shapiro-Wilk: W = " + num(sw.statistic) + ", " + pstr(sw.p_value));
        if (ks.ok) n.push_back("Kolmogorov-Smirnov (Lilliefors): D = " + num(ks.statistic) + ", " + pstr(ks.p_value));
        if (sw.ok) n.push_back(sw.p_value < 0.05 ? T("Os dados não seguem a normal (5%).", "The data are not normal (5%).", "Los datos no siguen la normal (5%).")
                                                 : T("Sem evidência contra a normalidade (5%).", "No evidence against normality (5%).", "Sin evidencia contra la normalidad (5%)."));
        r.lines(T("Normalidade: ", "Normality: ", "Normalidad: ") + name, n);
        r.blocks.begin_obj().kstr("type", "hist").kstr("title", T("Histograma: ", "Histogram: ", "Histograma: ") + name);
        r.numbers("values", v);
        r.blocks.end_obj();
    }
    if (!shown) show_input_error(trimmed(r.report));
}

void pca_section(Result& r, const std::string& text, const Options& opt) {
    InputTable t = read_input_table(text, "");
    NumericBlock nb = numeric_block(t);
    if (nb.cols.size() < 2) show_input_error(tr("ui.a_pca_precisa_de_pelo_menos_2_variaveis"));
    if (nb.rows.size() < 3) show_input_error(tr("ui.a_pca_precisa_de_pelo_menos_3_observacoes"));
    std::string note = fmt_count((int)nb.cols.size(), tr("ui.variavel_3"), tr("ui.variaveis_2")) + " (" + join_names(nb.names, 8) + "), " +
                       fmt_count((int)nb.rows.size(), tr("ui.observacao_completa"), tr("ui.observacoes_completas")) + ".\n";
    if (nb.dropped > 0) note += fmt_count(nb.dropped, tr("ui.linha_com_valor_ausente_foi_excluida"), tr("ui.linhas_com_valores_ausentes_foram")) + ".\n";
    auto p = core::MultivariateEngine::run_pca(nb.rows, nb.names, opt.integer("matrix", 0) == 0);
    if (p.eigenvalues.empty()) show_input_error(trimmed(p.formatted_report));
    r.title = T("Componentes principais (PCA)", "Principal components (PCA)", "Componentes principales (PCA)");
    r.report = data_section(note) + p.formatted_report;
    std::vector<std::vector<std::string>> rows;
    size_t m = p.eigenvalues.size();
    ScatterSpec s;
    ScatterSpec::Series se;
    for (size_t i = 0; i < m; ++i) {
        rows.push_back({ "PC" + std::to_string(i + 1), num(p.eigenvalues[i]), num(p.variance_explained_percent[i], 2), num(p.cumulative_variance_percent[i], 2) });
        se.x.push_back((double)i); se.y.push_back(p.variance_explained_percent[i]);
        s.x_names.push_back("PC" + std::to_string(i + 1));
    }
    r.table(T("Variância explicada", "Explained variance", "Varianza explicada"), { "", T("Autovalor", "Eigenvalue", "Autovalor"), "%", T("% acum.", "Cum. %", "% acum.") }, rows);
    s.title = "Scree plot"; s.x_label = T("Componente", "Component", "Componente"); s.y_label = T("Variância explicada (%)", "Explained variance (%)", "Varianza explicada (%)");
    s.series.push_back(se);
    r.plot(s);
    size_t show = std::min<size_t>(m, 4);
    std::vector<std::string> head = { "" };
    for (size_t j = 0; j < show; ++j) head.push_back("PC" + std::to_string(j + 1));
    rows.clear();
    for (size_t i = 0; i < p.loadings.size(); ++i) {
        std::vector<std::string> row = { nb.names[i] };
        for (size_t j = 0; j < show; ++j) row.push_back(num(p.loadings[i][j], 3));
        rows.push_back(row);
    }
    r.table(T("Cargas (correlação com as variáveis)", "Loadings (correlation with the variables)", "Cargas (correlación con las variables)"), head, rows);
    if (m >= 2) {
        std::vector<double> x, y;
        std::vector<std::string> lab;
        for (size_t i = 0; i < p.scores.size(); ++i) { x.push_back(p.scores[i][0]); y.push_back(p.scores[i][1]); lab.push_back(std::to_string(i + 1)); }
        // Row labels come from the first text column, when no line was dropped
        int tc = -1;
        for (int c = 0; c < t.cols() && tc < 0; ++c) if (t.text[c]) tc = c;
        if (tc >= 0 && nb.dropped == 0) for (size_t i = 0; i < lab.size(); ++i) lab[i] = t.cell((int)i, tc);
        if (lab.size() > 40) lab.clear();
        r.scatter(T("Escores das observações", "Observation scores", "Puntajes de las observaciones"), "PC1 (" + num(p.variance_explained_percent[0], 1) + "%)",
                  "PC2 (" + num(p.variance_explained_percent[1], 1) + "%)", x, y, {}, {}, lab);
    }
}

void corr_section(Result& r, const std::string& text, const Options& opt) {
    InputTable t = read_input_table(text, "");
    std::vector<int> cols = t.response_cols();
    if (cols.size() < 2) show_input_error(tr("ui.a_matriz_de_correlacao_precisa_de_pelo"));
    std::vector<std::vector<double>> data;
    std::vector<std::string> names;
    int missing = 0;
    for (int c : cols) {
        std::vector<double> v;
        for (int i = 0; i < t.rows(); ++i) { double x = t.val(i, c); if (std::isnan(x)) ++missing; v.push_back(x); }
        data.push_back(v);
        names.push_back(t.name(c));
    }
    int method = opt.integer("method", 0) == 1 ? 1 : 0, adjust = std::max(0, std::min(3, opt.integer("adjust", 0)));
    auto R = core::corr::run(data, names, method, adjust);
    if (!R.ok) show_input_error(R.error);
    for (const auto& p : R.pairs) if (p.n < 3) show_input_error(tr("ui.o_par") + names[p.i] + " x " + names[p.j] + tr("ui.tem_menos_de_3_observacoes_completas"));
    std::string note = fmt_count((int)cols.size(), tr("ui.variavel_3"), tr("ui.variaveis_2")) + " (" + join_names(names, 8) + "), " + fmt_count(t.rows(), tr("ui.linha_3"), tr("ui.linhas_2")) + ".\n";
    if (missing > 0) note += fmt_count(missing, tr("ui.valor_ausente"), tr("ui.valores_ausentes")) + tr("ui.cada_par_usa_as_linhas_completas_daquele");
    r.report = data_section(note) + R.report;
    r.title = trimmed(tr("ui.correlacoes_de") + (method ? "Spearman" : "Pearson"));
    std::string foot = "* p < " + num(0.05, 2) + "; ** p < " + num(0.01, 2) + (adjust ? tr("ui.p_ajustado_por") + core::corr::adjust_name(adjust) + ")" : "") + ".";
    r.blocks.begin_obj().kstr("type", "heat").kstr("title", r.title).kstr("note", foot).key("names");
    r.strings(names);
    r.blocks.key("r").begin_arr();
    for (const auto& row : R.r) { r.blocks.begin_arr(); for (double v : row) r.blocks.num(v); r.blocks.end_arr(); }
    r.blocks.end_arr().key("p").begin_arr();
    for (const auto& row : R.p_adj) { r.blocks.begin_arr(); for (double v : row) r.blocks.num(v); r.blocks.end_arr(); }
    r.blocks.end_arr().end_obj();
    std::vector<std::vector<std::string>> rows;
    for (const auto& p : R.pairs) rows.push_back({ names[p.i] + " × " + names[p.j], num(p.r, 3), pval(p.p_adj), std::to_string(p.n) });
    r.table(T("Pares", "Pairs", "Pares"), { "", "r", "p", "n" }, rows);
}

// Square matrix of comparisons ("3", "1/3"); an empty or "-" cell takes the reciprocal of the opposite one
void ahp_section(Result& r, const std::string& text) {
    auto value = [](const std::string& s) {
        size_t slash = s.find('/');
        if (slash == std::string::npos) return data::FileIO::parse_number(s);
        return data::FileIO::parse_number(s.substr(0, slash)) / data::FileIO::parse_number(s.substr(slash + 1));
    };
    std::vector<std::vector<std::string>> g;
    std::istringstream in(text);
    std::string line;
    char delim = text.find('\t') != std::string::npos ? '\t' : text.find(';') != std::string::npos ? ';' : ' ';
    while (std::getline(in, line)) {
        if (trimmed(line).empty() || trimmed(line)[0] == '#') continue;
        std::vector<std::string> row;
        std::string cell;
        std::istringstream ls(delim == ' ' ? trimmed(line) : line);
        if (delim == ' ') while (ls >> cell) row.push_back(cell);
        else while (std::getline(ls, cell, delim)) row.push_back(trimmed(cell));
        g.push_back(row);
    }
    if (g.empty()) show_input_error(tr("ui.nao_ha_dados_para_analisar"));
    std::vector<std::string> names;
    bool header = true, side = true;
    for (const auto& c : g[0]) if (!std::isnan(value(c))) header = false;
    if (header) { names = g[0]; g.erase(g.begin()); }
    for (const auto& row : g) if (row.empty() || !std::isnan(value(row[0])) || row[0].empty() || row[0] == "-") side = false;
    if (side) {
        std::vector<std::string> first;
        for (auto& row : g) { first.push_back(row[0]); row.erase(row.begin()); }
        names = first;
    }
    size_t n = g.size();
    std::string shape = T("Informe uma matriz quadrada de comparações, com 2 a 10 critérios.", "Enter a square comparison matrix with 2 to 10 criteria.", "Indique una matriz cuadrada de comparaciones, con 2 a 10 criterios.");
    if (n < 2 || n > 10) show_input_error(shape);
    std::vector<std::vector<double>> m(n, std::vector<double>(n, kNaN));
    for (size_t i = 0; i < n; ++i) {
        if (g[i].size() > n) show_input_error(shape);
        for (size_t j = 0; j < g[i].size(); ++j) m[i][j] = value(g[i][j]);
        if (std::isnan(m[i][i])) m[i][i] = 1.0;
    }
    for (size_t i = 0; i < n; ++i)
        for (size_t j = 0; j < n; ++j) {
            if (std::isnan(m[i][j])) m[i][j] = 1.0 / m[j][i];
            if (!(m[i][j] > 0) || !std::isfinite(m[i][j]))
                show_input_error(T("Falta a comparação entre os critérios ", "Missing comparison between criteria ", "Falta la comparación entre los criterios ") + std::to_string(i + 1) + T(" e ", " and ", " y ") + std::to_string(j + 1) + ".");
        }
    for (size_t i = 0; i < n; ++i)
        for (size_t j = i; j < n; ++j)
            if (std::fabs(m[i][j] * m[j][i] - 1.0) > 0.05)
                show_input_error(T("As comparações ", "Comparisons ", "Las comparaciones ") + std::to_string(i + 1) + "×" + std::to_string(j + 1) +
                                 T(" não são inversas uma da outra (3 e 1/3, por exemplo).", " are not reciprocal (such as 3 and 1/3).", " no son inversas entre sí (3 y 1/3, por ejemplo)."));
    if (names.size() != n) { names.clear(); for (size_t i = 0; i < n; ++i) names.push_back("C" + std::to_string(i + 1)); }
    auto a = core::MultivariateEngine::run_ahp(m, names);
    r.title = "AHP";
    r.report = a.formatted_report;
    std::vector<std::vector<std::string>> rows;
    std::vector<core::TreatmentMean> bars;
    for (size_t i = 0; i < n; ++i) {
        rows.push_back({ names[i], num(100 * a.priority_vector[i], 2) + "%" });
        core::TreatmentMean b{};
        b.label = names[i]; b.mean = 100 * a.priority_vector[i];
        bars.push_back(b);
    }
    r.table(T("Prioridades", "Priorities", "Prioridades"), { "", T("Peso", "Weight", "Peso") }, rows);
    r.bars(T("Peso de cada critério (%)", "Weight of each criterion (%)", "Peso de cada criterio (%)"), "%", bars, false);
    r.lines(T("Consistência", "Consistency", "Consistencia"), { "λ max = " + num(a.lambda_max) + " · CI = " + num(a.consistency_index_ci) + " · CR = " + num(a.consistency_ratio_cr),
        a.is_consistent ? T("Julgamentos consistentes (CR até 0,10).", "Consistent judgments (CR up to 0.10).", "Juicios consistentes (CR hasta 0,10).")
                        : T("Julgamentos inconsistentes: revise as comparações.", "Inconsistent judgments: review the comparisons.", "Juicios inconsistentes: revise las comparaciones.") });
}

void layout_section(Result& r, const Options& opt) {
    int d = std::max(0, std::min(5, opt.integer("design", 0)));
    bool two = d >= 3;
    auto fa = core::layout::parse_factor(opt.text("a"), two ? (d == 5 ? tr("ui.parcela") : "A") : tr("ui.trat_2"), two ? "A" : "T");
    core::layout::Factor fb;
    if (two) fb = core::layout::parse_factor(opt.text("b"), d == 5 ? tr("ui.subparcela") : "B", "B");
    FieldLayout L = core::layout::generate((Design)d, fa, fb, opt.integer("reps", 0), (uint32_t)opt.integer("seed", 1), opt.integer("cols", 0));
    if (!L.error.empty()) show_input_error(L.error);
    if (L.plots.size() > 2000) show_input_error(T("Croqui grande demais para o celular (limite de 2000 parcelas).", "Layout too large for the phone (limit of 2000 plots).", "Croquis demasiado grande para el celular (límite de 2000 parcelas)."));
    r.title = T("Croqui e sorteio", "Field layout", "Croquis y sorteo");
    r.report = layout_report(L);
    r.data = layout_table(L, r.design);
    std::vector<std::vector<std::vector<std::string>>> cell(L.rows, std::vector<std::vector<std::string>>(L.cols));
    std::vector<std::vector<int>> color(L.rows, std::vector<int>(L.cols, -1));
    for (const auto& p : L.plots) {
        auto& c = cell[p.row][p.col];
        if (d == 5) {
            if (c.empty()) c.push_back(p.number.substr(0, p.number.find('.')) + " " + L.fa.levels[p.a]);
            c.push_back(L.fb.levels[p.b]);
        } else { c.push_back(p.number); c.push_back(core::layout::treatment_label(L, p)); }
        color[p.row][p.col] = p.a;
    }
    r.blocks.begin_obj().kstr("type", "field").kstr("title", layout_design_name((Design)d))
        .kstr("note", T("Semente ", "Seed ", "Semilla ") + std::to_string(L.seed) + T(": a mesma semente repete este sorteio.", ": the same seed repeats this draw.", ": la misma semilla repite este sorteo."))
        .kstr("side", d == 2 ? T("Linha", "Row", "Fila") : d == 0 || d == 3 ? "" : T("Bloco", "Block", "Bloque")).key("cells").begin_arr();
    for (int i = 0; i < L.rows; ++i) {
        r.blocks.begin_arr();
        for (int j = 0; j < L.cols; ++j) {
            std::string s;
            for (const auto& x : cell[i][j]) s += (s.empty() ? "" : "\n") + x;
            r.blocks.begin_obj().kstr("t", s).kint("c", color[i][j]).end_obj();
        }
        r.blocks.end_arr();
    }
    r.blocks.end_arr().end_obj();
}

void transform_section(Result& r, const std::string& text, const Options& opt) {
    InputTable t = read_input_table(text, opt.text("roles"));
    std::vector<int> cols = t.response_cols();
    if (cols.empty()) show_input_error(tr("ui.nao_ha_colunas_numericas_para_transformar"));
    using DT = data::DataTransformation;
    static const DT kinds[8] = { DT::Sqrt, DT::SqrtPlusHalf, DT::Log10, DT::Log10PlusOne, DT::ArcSinSqrtPerc, DT::Inverse, DT::Square, DT::InverseSqrt };
    DT kind = kinds[std::max(0, std::min(7, opt.integer("kind", 0)))];
    int invalid = 0;
    std::vector<std::vector<double>> out(t.cols());
    for (int c : cols) {
        std::vector<double> col(t.rows());
        for (int i = 0; i < t.rows(); ++i) col[i] = t.val(i, c);
        out[c] = data::FileIO::apply_transformation(col, kind);
        for (int i = 0; i < t.rows(); ++i) if (std::isnan(out[c][i]) && !std::isnan(col[i])) ++invalid;
    }
    std::ostringstream o;
    std::vector<std::string> head;
    std::vector<std::vector<std::string>> rows;
    for (int c = 0; c < t.cols(); ++c) { head.push_back(t.name(c)); if (t.has_header) o << (c ? "\t" : "") << t.name(c); }
    if (t.has_header) o << "\n";
    for (int i = 0; i < t.rows(); ++i) {
        std::vector<std::string> row;
        for (int c = 0; c < t.cols(); ++c) {
            std::string s = out[c].empty() ? t.cell(i, c) : format_value(out[c][i]);
            row.push_back(s.empty() ? "NA" : s);
            o << (c ? "\t" : "") << row.back();
        }
        o << "\n";
        if (i < 30) rows.push_back(row);
    }
    r.data = o.str();
    r.title = trimmed(data::FileIO::transformation_name(kind));
    std::string note = t.rows() > 30 ? T("Mostrando as 30 primeiras linhas. ", "Showing the first 30 rows. ", "Se muestran las 30 primeras filas. ") : "";
    if (invalid) note += fmt_count(invalid, tr("ui.valor_ficou"), tr("ui.valores_ficaram")) + tr("ui.como_na_porque_a_transformacao_nao_e");
    r.table(r.title, head, rows, note);
    r.report = r.title + "\n\n" + r.data;
}

const char* kAhpSample[3] = { "\tQualidade\tPreço\tPrazo\tGarantia\nQualidade\t1\t3\t5\t7\nPreço\t1/3\t1\t3\t5\nPrazo\t1/5\t1/3\t1\t3\nGarantia\t1/7\t1/5\t1/3\t1\n",
                              "\tQuality\tPrice\tDeadline\tWarranty\nQuality\t1\t3\t5\t7\nPrice\t1/3\t1\t3\t5\nDeadline\t1/5\t1/3\t1\t3\nWarranty\t1/7\t1/5\t1/3\t1\n",
                              "\tCalidad\tPrecio\tPlazo\tGarantía\nCalidad\t1\t3\t5\t7\nPrecio\t1/3\t1\t3\t5\nPlazo\t1/5\t1/3\t1\t3\nGarantía\t1/7\t1/5\t1/3\t1\n" };

// Example table of an ANOVA design ("design") or of a manual topic ("topic")
std::string sample(const Options& opt) {
    std::string s, topic = opt.text("topic");
    if (topic == "ahp") return T(kAhpSample[0], kAhpSample[1], kAhpSample[2]);
    if (topic == "friedman") return "Trat\tBloco\tNota\nA\t1\t3\nA\t2\t4\nA\t3\t2\nA\t4\t3\nB\t1\t7\nB\t2\t8\nB\t3\t9\nB\t4\t7\nC\t1\t5\nC\t2\t5\nC\t3\t6\nC\t4\t4\n";
    if (topic == "mann") return "Trat\tNota\nA\t3\nA\t4\nA\t2\nA\t5\nA\t3\nB\t7\nB\t6\nB\t8\nB\t5\nB\t9\n";
    if (topic == "cochran") return "Trat\tBloco\tValor\nA\t1\t1\nA\t2\t1\nA\t3\t1\nA\t4\t1\nA\t5\t1\nB\t1\t1\nB\t2\t0\nB\t3\t1\nB\t4\t0\nB\t5\t1\nC\t1\t0\nC\t2\t0\nC\t3\t0\nC\t4\t1\nC\t5\t0\n";
    if (!topic.empty()) {
        int i = manual::find_topic(topic);
        if (i >= 0) s = manual::topics()[i].example;
    } else {
        static const int demo[16] = { 0, 1, 2, 3, 3, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 10 };
        s = demo_table(demo[std::max(0, std::min(15, opt.integer("design", 0)))]);
    }
    s.erase(std::remove(s.begin(), s.end(), '\r'), s.end());
    return s;
}

std::string manual_json() {
    Json o;
    o.begin_obj().kbool("ok", true).key("topics").begin_arr();
    for (const auto& t : manual::topics())
        o.begin_obj().kstr("id", t.id).kstr("group", t.group).kstr("title", t.title).kstr("keywords", t.keywords).kstr("body", t.body)
            .kint("tab", t.tab).kint("option", t.option).kbool("sample", t.action == manual::Action::Design || t.action == manual::Action::Data)
            .kbool("design", t.action == manual::Action::Design).end_obj();
    o.end_arr().end_obj();
    return o.text();
}

std::string prompt_json(const std::string& report, const Options& opt) {
    ai::PromptInput in;
    in.mode = (ai::PromptMode)std::max(0, std::min(3, opt.integer("mode", 0)));
    in.report = report;
    in.context = opt.text("context");
    in.question = opt.text("question");
    in.max_chars = (size_t)std::max(1000, opt.integer("max_chars", 16000));
    ai::Prompt p = ai::build_prompt(in);
    Json o;
    o.begin_obj().kbool("ok", true).kstr("system", p.system).kstr("user", p.user).kint("omitted", p.omitted_lines).end_obj();
    return o.text();
}

std::mutex g_lock;       // the language is global in the core

void set_language(int lang) { i18n::set_language(lang == 1 ? i18n::Language::EN : lang == 2 ? i18n::Language::ES : i18n::Language::PT_BR); }

std::string dispatch(const std::string& kind, const std::string& text, const Options& opt) {
    if (kind == "manual") return manual_json();
    if (kind == "prompt") return prompt_json(text, opt);
    if (kind == "sample" || kind == "check") {
        Json o;
        o.begin_obj().kbool("ok", true);
        if (kind == "sample") o.kstr("data", sample(opt));
        else {
            o.key("numbers").begin_arr();
            for (const auto& n : ai::unknown_numbers(text, opt.text("sources"))) o.str(n);
            o.end_arr();
        }
        o.end_obj();
        return o.text();
    }
    Result r;
    if (kind == "anova") anova_section(r, text, opt);
    else if (kind == "regression") regression_section(r, text, opt);
    else if (kind == "nonparam") nonparam_section(r, text, opt);
    else if (kind == "descriptive") descriptive_section(r, text, opt);
    else if (kind == "pca") pca_section(r, text, opt);
    else if (kind == "corrmatrix") corr_section(r, text, opt);
    else if (kind == "ahp") ahp_section(r, text);
    else if (kind == "layout") layout_section(r, opt);
    else if (kind == "transform") transform_section(r, text, opt);
    else throw std::invalid_argument("unknown section: " + kind);
    return r.json();
}

std::string error_json(const std::string& message) {
    Json o;
    o.begin_obj().kbool("ok", false).kstr("error", accents(trimmed(message))).end_obj();
    return o.text();
}

} // namespace
} // namespace mobile
} // namespace datavance

namespace dv {

using namespace datavance;

std::string run(int lang, const std::string& kind, const std::string& text, const OptionMap& options) {
    std::lock_guard<std::mutex> lock(mobile::g_lock);
    mobile::set_language(lang);
    std::string out;
    try {
        out = mobile::dispatch(kind, text, mobile::Options{ options });
    } catch (const std::exception& e) {
        out = mobile::error_json(e.what());
    } catch (...) {
        out = mobile::error_json("?");
    }
    mobile::g_means = nullptr;
    return out;
}

std::string docx(int lang, const std::string& report) {
    std::lock_guard<std::mutex> lock(mobile::g_lock);
    mobile::set_language(lang);
    return data::docx::build_docx(report, data::docx::Options{});
}

} // namespace dv
