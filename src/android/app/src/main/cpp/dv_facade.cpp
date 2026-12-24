#include "dv_facade.h"

#include "anova.h"
#include "mean_tests.h"
#include "descriptive.h"
#include "normality.h"
#include "regression.h"
#include "demo_data.h"

#include <algorithm>
#include <cmath>
#include <cstdio>
#include <exception>
#include <sstream>

namespace datavance {
namespace mobile {

namespace {

// ---------------------------------------------------------------- minimal JSON writer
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

std::string error_json(const std::string& message) {
    Json j;
    j.begin_obj().kbool("ok", false).kstr("error", message).end_obj();
    return j.text();
}

core::MeanTestType mean_test_from_code(int code) {
    switch (code) {
        case 1: return core::MeanTestType::Duncan;
        case 2: return core::MeanTestType::ScottKnott;
        case 3: return core::MeanTestType::Dunnett;
        case 4: return core::MeanTestType::SNK;
        case 5: return core::MeanTestType::StudentT;
        case 6: return core::MeanTestType::Bonferroni;
        case 7: return core::MeanTestType::Scheffe;
        case 8: return core::MeanTestType::GamesHowell;
        case 9: return core::MeanTestType::WallerDuncan;
        default: return core::MeanTestType::Tukey;
    }
}

bool has_nan(const std::vector<std::vector<double>>& m) {
    for (const auto& row : m)
        for (double v : row)
            if (std::isnan(v)) return true;
    return false;
}

void write_normality(Json& j, const char* k, const core::NormalityResult& r) {
    j.key(k).begin_obj()
        .kstr("test", r.test_name)
        .kstr("statName", r.stat_name)
        .knum("statistic", r.statistic)
        .knum("p", r.p_value)
        .kstr("conclusion", r.conclusion)
        .end_obj();
}

double fixed_alpha(double alpha) { return alpha == 0.01 ? 0.01 : 0.05; }

// Summary, ANOVA table: opens the document
void write_anova_head(Json& j, const core::AnovaResult& res) {
    j.begin_obj().kbool("ok", true)
        .kstr("design", res.design_name)
        .knum("grandMean", res.grand_mean)
        .knum("cv", res.cv_percent)
        .knum("msError", res.ms_error)
        .kint("dfError", res.df_error)
        .kint("totalN", res.total_n)
        .kint("missing", res.n_missing);

    j.key("table").begin_arr();
    for (const auto& row : res.table) {
        j.begin_obj()
            .kstr("source", row.source)
            .kint("df", row.df)
            .knum("ss", row.ss)
            .knum("ms", row.ms)
            .kbool("hasF", row.has_f);
        if (row.has_f) j.knum("f", row.f_calc).knum("p", row.p_value).kstr("sig", row.significance);
        j.end_obj();
    }
    j.end_arr();
}

void write_mean_test(Json& j, const core::MeanComparisonResult& mt, double alpha) {
    j.key("meanTest").begin_obj()
        .kstr("name", mt.test_name)
        .knum("alpha", alpha)
        .knum("dms", mt.dms_value)
        .end_obj();
}

// Ranked means with the letters of the chosen test (fallback: original order)
void write_means(Json& j, const core::MeanComparisonResult& mt, const std::vector<core::TreatmentMean>& original, double alpha) {
    const bool strict = alpha < 0.03;
    const auto& ranked = mt.ranked_means.empty() ? original : mt.ranked_means;
    j.key("means").begin_arr();
    for (const auto& m : ranked) {
        j.begin_obj()
            .kint("id", m.id)
            .kstr("label", m.label)
            .knum("mean", m.mean)
            .kint("n", m.n)
            .knum("sd", m.std_dev)
            .knum("se", m.std_error)
            .kstr("group", strict ? m.group_1 : m.group_5)
            .end_obj();
    }
    j.end_arr();
}

// Assumptions on the model residuals
void write_assumptions(Json& j, const core::AnovaResult& res, const std::vector<std::vector<double>>& groups) {
    if (res.residuals.size() >= 3) write_normality(j, "residualNormality", core::NormalityEngine::run_shapiro_wilk(res.residuals));
    if (groups.size() >= 2) {
        auto lv = core::AnovaEngine::levene_test(groups);
        if (lv.ok) j.key("levene").begin_obj().knum("f", lv.f).kint("df1", lv.df1).kint("df2", lv.df2).knum("p", lv.p).end_obj();
    }
}

// Document of the designs with a single treatment factor (DIC, DBC, DQL)
std::string one_factor_json(core::AnovaResult& res, int mean_test, double alpha, int control_index) {
    if (!res.error_message.empty()) return error_json(res.error_message);
    if (res.table.empty() || res.treatment_means.empty())
        return error_json("Nao foi possivel calcular a ANOVA com estes dados.");
    alpha = fixed_alpha(alpha);
    if (control_index < 0 || control_index >= (int)res.treatment_means.size()) control_index = 0;
    core::MeanComparisonResult mt = core::MeanTestEngine::run_test(mean_test_from_code(mean_test), res, alpha, control_index);

    Json j;
    write_anova_head(j, res);
    write_mean_test(j, mt, alpha);
    write_means(j, mt, res.treatment_means, alpha);
    write_assumptions(j, res, res.treatment_groups);
    j.kstr("report", core::AnovaEngine::format_datavance_report(res) + "\n\n" + mt.formatted_output);
    j.end_obj();
    return j.text();
}

} // namespace

// ---------------------------------------------------------------- ANOVA + mean test
std::string anova_json(const std::string& design,
                       const std::vector<std::vector<double>>& data,
                       const std::vector<std::string>& treatment_names,
                       int mean_test, double alpha, int control_index) {
    try {
        if (data.size() < 2) return error_json("Informe pelo menos 2 tratamentos.");

        core::AnovaResult res;
        if (design == "DBC") {
            size_t blocks = data[0].size();
            for (const auto& row : data)
                if (row.size() != blocks) return error_json("No DBC todos os tratamentos precisam ter o mesmo numero de blocos.");
            if (blocks < 2) return error_json("Informe pelo menos 2 blocos.");
            res = has_nan(data) ? core::AnovaEngine::run_rcbd_missing(data, treatment_names)
                                : core::AnovaEngine::run_rcbd(data, treatment_names);
        } else {
            std::vector<std::vector<double>> clean;
            for (const auto& row : data) {
                std::vector<double> r;
                for (double v : row) if (std::isfinite(v)) r.push_back(v);
                if (r.empty()) return error_json("Ha tratamento sem nenhuma observacao.");
                clean.push_back(std::move(r));
            }
            res = core::AnovaEngine::run_crd(clean, treatment_names);
        }
        return one_factor_json(res, mean_test, alpha, control_index);
    } catch (const std::exception& e) {
        return error_json(std::string("Falha no calculo: ") + e.what());
    } catch (...) {
        return error_json("Falha inesperada no calculo.");
    }
}

// ---------------------------------------------------------------- Latin square
std::string latin_json(const std::vector<std::vector<double>>& data,
                       const std::vector<std::vector<int>>& treatments,
                       const std::vector<std::string>& treatment_names,
                       int mean_test, double alpha) {
    try {
        const size_t t = data.size();
        if (t < 3) return error_json("O quadrado latino precisa de pelo menos 3 tratamentos.");
        if (treatments.size() != t) return error_json("O quadrado latino precisa ter o mesmo numero de linhas, colunas e tratamentos.");
        for (size_t i = 0; i < t; ++i)
            if (data[i].size() != t || treatments[i].size() != t)
                return error_json("O quadrado latino precisa ter o mesmo numero de linhas, colunas e tratamentos.");
        core::AnovaResult res = has_nan(data) ? core::AnovaEngine::run_latin_square_missing(data, treatments, treatment_names)
                                              : core::AnovaEngine::run_latin_square(data, treatments, treatment_names);
        return one_factor_json(res, mean_test, alpha, 0);
    } catch (const std::exception& e) {
        return error_json(std::string("Falha no calculo: ") + e.what());
    } catch (...) {
        return error_json("Falha inesperada no calculo.");
    }
}

// ---------------------------------------------------------------- factorial A x B
std::string factorial_json(const std::vector<std::vector<double>>& cells, bool blocks,
                           const std::string& factor_a, const std::string& factor_b,
                           const std::vector<std::string>& levels_a, const std::vector<std::string>& levels_b,
                           int mean_test, double alpha) {
    try {
        const size_t a = levels_a.size(), b = levels_b.size();
        if (a < 2 || b < 2) return error_json("Sao necessarios pelo menos 2 niveis de cada fator.");
        if (cells.size() != a * b) return error_json("Dados do fatorial incompletos.");
        size_t r = 0;
        for (const auto& c : cells) r = std::max(r, c.size());
        if (r < 2) return error_json("Sao necessarias pelo menos 2 repeticoes (ou blocos).");

        std::vector<std::vector<std::vector<double>>> data(a, std::vector<std::vector<double>>(b));
        std::vector<std::vector<double>> groups(a * b);
        bool missing = false;
        for (size_t i = 0; i < a * b; ++i) {
            std::vector<double> c = cells[i];
            if (blocks && c.size() != r) return error_json("No fatorial em blocos todas as combinacoes precisam ter o mesmo numero de blocos.");
            c.resize(r, std::nan(""));
            for (double v : c) { if (std::isnan(v)) missing = true; else groups[i].push_back(v); }
            data[i / b][i % b] = std::move(c);
        }

        core::AnovaResult res = missing
            ? core::AnovaEngine::run_factorial_2_missing(data, blocks, factor_a, factor_b, levels_a, levels_b)
            : core::AnovaEngine::run_factorial_2(data, blocks, factor_a, factor_b, levels_a, levels_b);
        if (!res.error_message.empty()) return error_json(res.error_message);
        const size_t inter = blocks ? 3 : 2;   // rows: [Blocos], A, B, A x B, Residuo, Total
        if (res.table.size() <= inter || res.treatment_means.size() != a * b)
            return error_json("Nao foi possivel calcular a ANOVA com estes dados.");

        alpha = fixed_alpha(alpha);
        const auto type = mean_test_from_code(mean_test);
        const bool inter_sig = res.table[inter].p_value < alpha;

        Json j;
        write_anova_head(j, res);
        j.kbool("interactionSignificant", inter_sig);
        std::string report = core::AnovaEngine::format_datavance_report(res) + "\n\nCOMPARACAO DE MEDIAS DOS FATORES\n";
        if (inter_sig)
            report += "A interacao foi significativa: as medias dos fatores isolados devem ser interpretadas\n"
                      "com cautela; veja o desdobramento abaixo.\n";

        // Same follow-up as the desktop program: main effects, then the slices when the interaction is significant
        core::MeanComparisonResult first;
        j.key("comparisons").begin_arr();
        auto compare = [&](const std::string& factor, const std::string& within, const std::vector<core::TreatmentMean>& means) {
            core::AnovaResult tmp = res;
            tmp.treatment_means = means;
            core::MeanComparisonResult mt = core::MeanTestEngine::run_test(type, tmp, alpha);
            j.begin_obj().kstr("factor", factor).kstr("within", within).knum("dms", mt.dms_value);
            write_means(j, mt, means, alpha);
            j.end_obj();
            const std::string bar(64, '-');
            report += "\n" + bar + "\n" + (within.empty() ? "Medias de " + factor : "Desdobramento: " + factor + " dentro de " + within) +
                      "\n" + bar + "\n" + mt.formatted_output;
            if (first.test_name.empty()) first = mt;
        };
        compare(factor_a, "", res.factor_a_means);
        compare(factor_b, "", res.factor_b_means);
        if (inter_sig) {
            for (size_t i = 0; i < a; ++i) {
                std::vector<core::TreatmentMean> m;
                for (size_t k = 0; k < b; ++k) { m.push_back(res.treatment_means[i * b + k]); m.back().label = res.names_b[k]; }
                compare(factor_b, res.names_a[i], m);
            }
            for (size_t k = 0; k < b; ++k) {
                std::vector<core::TreatmentMean> m;
                for (size_t i = 0; i < a; ++i) { m.push_back(res.treatment_means[i * b + k]); m.back().label = res.names_a[i]; }
                compare(factor_a, res.names_b[k], m);
            }
        }
        j.end_arr();

        write_mean_test(j, first, alpha);
        write_means(j, core::MeanComparisonResult(), res.treatment_means, alpha);
        write_assumptions(j, res, groups);
        j.kstr("report", report).end_obj();
        return j.text();
    } catch (const std::exception& e) {
        return error_json(std::string("Falha no calculo: ") + e.what());
    } catch (...) {
        return error_json("Falha inesperada no calculo.");
    }
}

// ---------------------------------------------------------------- descriptive + normality
std::string descriptive_json(const std::vector<double>& values, const std::string& name) {
    try {
        std::vector<double> v;
        for (double x : values) if (std::isfinite(x)) v.push_back(x);
        if (v.size() < 2) return error_json("Informe pelo menos 2 valores numericos.");

        core::DescriptiveStats s = core::DescriptiveEngine::compute(v, name.empty() ? "Variavel" : name);
        Json j;
        j.begin_obj().kbool("ok", true)
            .kint("n", s.n).knum("sum", s.sum).knum("mean", s.mean).knum("median", s.median)
            .kbool("hasMode", s.has_mode).knum("mode", s.mode)
            .knum("min", s.min_val).knum("max", s.max_val).knum("range", s.range)
            .knum("q1", s.q1).knum("q3", s.q3).knum("iqr", s.iqr)
            .knum("variance", s.variance).knum("sd", s.std_dev).knum("se", s.std_error)
            .knum("cv", s.cv_percent).knum("skewness", s.skewness).knum("kurtosis", s.kurtosis);

        std::string report = s.formatted_report;
        if (v.size() >= 3) {
            auto sw = core::NormalityEngine::run_shapiro_wilk(v);
            write_normality(j, "shapiro", sw);
            report += "\n\n" + sw.formatted_report;
        }
        auto ks = core::NormalityEngine::run_kolmogorov_smirnov(v);
        write_normality(j, "ks", ks);
        report += "\n\n" + ks.formatted_report;

        j.kstr("report", report).end_obj();
        return j.text();
    } catch (const std::exception& e) {
        return error_json(std::string("Falha no calculo: ") + e.what());
    } catch (...) {
        return error_json("Falha inesperada no calculo.");
    }
}

// ---------------------------------------------------------------- regression
std::string regression_json(const std::vector<double>& x, const std::vector<double>& y, int degree) {
    try {
        if (x.size() != y.size()) return error_json("X e Y precisam ter o mesmo numero de valores.");
        std::vector<double> xs, ys;
        for (size_t i = 0; i < x.size(); ++i)
            if (std::isfinite(x[i]) && std::isfinite(y[i])) { xs.push_back(x[i]); ys.push_back(y[i]); }
        degree = std::max(1, std::min(4, degree));
        if ((int)xs.size() < degree + 2) return error_json("Poucos pares (X, Y) para o grau escolhido.");

        core::RegressionResult r = core::RegressionEngine::fit_polynomial(xs, ys, degree);
        if (!r.error_message.empty()) return error_json(r.error_message);

        double pr = 0, pt = 0, pp = 1, rc5 = 0, rc1 = 0;
        core::RegressionEngine::compute_correlation(xs, ys, pr, pt, pp, rc5, rc1);

        Json j;
        j.begin_obj().kbool("ok", true)
            .kstr("model", r.model_name)
            .kstr("equation", r.equation_str)
            .knum("r2", r.r_squared).knum("r2adj", r.r_squared_adj)
            .knum("f", r.f_calc).knum("p", r.p_value).kstr("sig", r.significance)
            .knum("see", r.standard_error_est)
            .knum("pearsonR", pr).knum("pearsonP", pp);

        j.key("coefficients").begin_arr();
        for (const auto& c : r.coefficients)
            j.begin_obj().kstr("name", c.name).knum("estimate", c.estimate).knum("se", c.std_error)
                .knum("t", c.t_calc).knum("p", c.p_value).kstr("sig", c.significance).end_obj();
        j.end_arr();

        if (!r.critical_point_type.empty())
            j.key("critical").begin_obj().knum("x", r.x_critical).knum("y", r.y_critical)
                .kstr("type", r.critical_point_type).end_obj();

        auto mm = std::minmax_element(xs.begin(), xs.end());
        double lo = *mm.first, hi = *mm.second;
        j.key("curve").begin_arr();
        const int steps = 80;
        for (int i = 0; i <= steps; ++i) {
            double xv = lo + (hi - lo) * i / steps;
            j.begin_arr().num(xv).num(core::RegressionEngine::predict(r, xv)).end_arr();
        }
        j.end_arr();

        j.kstr("report", core::RegressionEngine::format_report(r)).end_obj();
        return j.text();
    } catch (const std::exception& e) {
        return error_json(std::string("Falha no calculo: ") + e.what());
    } catch (...) {
        return error_json("Falha inesperada no calculo.");
    }
}

// ---------------------------------------------------------------- demos
std::string demos_json() {
    Json j;
    j.begin_arr();
    for (const auto& d : data::DemoDataRepo::get_all_demos()) {
        const bool fat = d.design_type == "FATORIAL";
        if (d.design_type != "DIC" && d.design_type != "DBC" && d.design_type != "DQL" && !fat) continue;
        const int k = d.k_treatments;
        const int cols = d.design_type == "DBC" ? d.b_blocks : d.r_replicates;
        if (k <= 0 || cols <= 0 || (int)d.values.size() < k * cols) continue;
        j.begin_obj().kstr("id", d.id).kstr("title", d.title).kstr("description", d.description)
            .kstr("design", d.design_type).kint("levelsA", d.levels_a).kint("levelsB", d.levels_b);
        j.key("data").begin_arr();
        for (int t = 0; t < k; ++t) {
            j.begin_arr();
            for (int c = 0; c < cols; ++c) j.num(d.values[t * cols + c]);
            j.end_arr();
        }
        j.end_arr().end_obj();
    }
    j.end_arr();
    return j.text();
}

} // namespace mobile
} // namespace datavance
