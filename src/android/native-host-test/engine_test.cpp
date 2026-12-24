// Checks of the engine on the computer: the values come from R (the same references as the Windows test suite).
#include "../native/app/engine.h"
#include <cstdio>
#include <cstring>
#include <fstream>
#include <sstream>

static int failures = 0;
static void check(const char* name, const std::string& json, std::initializer_list<const char*> parts, bool ok = true) {
    bool good = json.find(ok ? "\"ok\":true" : "\"ok\":false") != std::string::npos;
    std::string missing;
    for (const char* p : parts) if (json.find(p) == std::string::npos) { good = false; missing += std::string(" [") + p + "]"; }
    if (!good) ++failures;
    std::printf("[%s] %s%s\n", good ? " OK " : "FAIL", name, missing.c_str());
    if (!good) std::printf("     %s\n", json.substr(0, 700).c_str());
}
static std::string sample(int design, int lang = 0) {
    std::string j = dv::run(lang, "sample", "", { { "design", std::to_string(design) } }), o;
    size_t i = j.find("\"data\":\"") + 8;
    for (; i < j.size() && j[i] != '"'; ++i) {
        if (j[i] != '\\') { o += j[i]; continue; }
        ++i;
        o += j[i] == 'n' ? '\n' : j[i] == 't' ? '\t' : j[i];
    }
    return o;
}

int main(int argc, char** argv) {
    if (argc > 1) {      // writes every result to a folder, for inspection
        for (int lang = 0; lang < 3; ++lang)
            for (int d = 0; d < 16; ++d) {
                std::string base = std::string(argv[1]) + "/" + std::to_string(d) + "_" + std::to_string(lang);
                std::ofstream(base + ".txt", std::ios::binary) << sample(d, lang);
                std::ofstream(base + ".json", std::ios::binary) << dv::run(lang, "anova", sample(d, lang), { { "design", std::to_string(d) } });
            }
        std::ofstream(std::string(argv[1]) + "/manual.json", std::ios::binary) << dv::run(0, "manual", "", {});
        std::ofstream(std::string(argv[1]) + "/r.docx", std::ios::binary) << dv::docx(0, "Título\n\nTexto");
    }
    for (int lang = 0; lang < 3; ++lang)
        for (int d = 0; d < 16; ++d) {
            std::string name = "ANOVA design " + std::to_string(d) + " lang " + std::to_string(lang);
            check(name.c_str(), dv::run(lang, "anova", sample(d, lang), { { "design", std::to_string(d) } }), { "\"type\":\"table\"", "\"type\":\"bars\"", "Q-Q" });
        }
    check("DIC F and p", dv::run(0, "anova", sample(0), { { "design", "0" } }), { "F = 3,99, p = 0,0267 (significativo a 5%)", "CV 27,87%", "15,0033" });
    check("Unbalanced DIC", dv::run(0, "anova", "Trat\tValor\nA\t1\nA\t2\nA\t4\nB\t7\nB\t9\n", { { "design", "0" } }), { "\"Tratamentos\",\"1\"" });
    check("Roles given by the app", dv::run(0, "anova", "Esp\tBl\tValor\n20\t1\t5\n20\t2\t6\n40\t1\t8\n40\t2\t9.5\n60\t1\t7\n60\t2\t7.7\n", { { "design", "1" }, { "roles", "Trt,Blk,-" } }), { "Blocos", "\"2\"" });
    check("Contrasts and planning", dv::run(0, "anova", sample(1), { { "design", "1" }, { "contrasts", "T1 vs T2 T3\n1 -1 0 0 0 0 0 0" }, { "delta", "20" } }), { "p Scheffé", "Quantas repetições" });
    // References of the previous facade test, all from R
    check("Latin square with a missing plot", dv::run(0, "anova", "L\tC\tT\tV\n1\t1\tA\t12\n1\t2\tB\t15\n1\t3\tC\t18\n1\t4\tD\t11\n2\t1\tB\t14\n2\t2\tC\tNA\n2\t3\tD\t13\n2\t4\tA\t17\n3\t1\tC\t16\n3\t2\tD\t13\n3\t3\tA\t19\n3\t4\tB\t12\n4\t1\tD\t11\n4\t2\tA\t17\n4\t3\tB\t14\n4\t4\tC\t20\n", { { "design", "2" }, { "roles", "Row,Col,Trt,-" } }), { "83,22", "p = 0,0171", "\"5\"" });
    const char* fb = "Blk\tAdubo\tDose\tV\n1\ta1\tb1\t20\n2\ta1\tb1\t22\n3\ta1\tb1\t21\n1\ta1\tb2\t25\n2\ta1\tb2\tNA\n3\ta1\tb2\t26\n1\ta2\tb1\t30\n2\ta2\tb1\t31\n3\ta2\tb1\t29\n1\ta2\tb2\t28\n2\ta2\tb2\t27\n3\ta2\tb2\tNA\n1\ta3\tb1\t18\n2\ta3\tb1\t19\n3\ta3\tb1\t17\n1\ta3\tb2\t33\n2\ta3\tb2\t35\n3\ta3\tb2\t34\n";
    check("Factorial in blocks with missing plots", dv::run(0, "anova", fb, { { "design", "4" }, { "roles", "Blk,A,B,-" } }), { "92,91", "235,87", "\"8\"" });
    check("Unbalanced factorial in DIC", dv::run(0, "anova", "A\tB\tV\n1\t1\t20\n1\t1\t22\n1\t1\t21\n1\t1\t23\n1\t2\t25\n1\t2\t24\n2\t1\t30\n2\t1\t31\n2\t1\t29\n2\t2\t28\n2\t2\t27\n2\t2\t30\n2\t2\t26\n3\t1\t18\n3\t1\t19\n3\t2\t33\n3\t2\t35\n3\t2\t34\n", { { "design", "3" }, { "roles", "A,B,-" } }), { "226,27", "\"12\"" });
    check("Dunnett by name", dv::run(0, "anova", sample(1), { { "design", "1" }, { "test", "3" }, { "control", "2" } }), { "Testemunha", "Teste de Dunnett" });
    for (int t = 0; t < 10; ++t) check(("Mean test " + std::to_string(t)).c_str(), dv::run(0, "anova", sample(0), { { "design", "0" }, { "test", std::to_string(t) } }), { "bars" });
    check("Regression on the levels", dv::run(0, "anova", "Dose\tBloco\tY\n0\t1\t3.1\n0\t2\t3.6\n50\t1\t4.4\n50\t2\t5.1\n100\t1\t5.9\n100\t2\t5.6\n150\t1\t5.7\n150\t2\t6.5\n", { { "design", "1" } }), { "Regressão nos níveis" });
    check("Phone spacing", dv::run(0, "regression", "0    20\n50   31\n100  38\n150  40\n200  37", { { "model", "1" } }), { "19,8857" });
    check("Accents", dv::run(0, "anova", "Trat\tValor\nA\tx\nB\ty\n", { { "design", "0" } }), { "numérica" }, false);
    check("Dunnett control", dv::run(0, "anova", sample(0), { { "design", "0" }, { "test", "3" }, { "control", "9" } }), {}, false);
    const char* xy = "Dose\tY\n0\t20\n50\t31\n100\t38\n150\t40\n200\t37\n";
    check("Quadratic regression", dv::run(0, "regression", xy, { { "model", "1" } }), { "Y = 19,8857 + 0,274571·X - 0,000942857·X²", "0,9996", "Ponto de máximo" });
    for (int m = 0; m < 10; ++m) check(("Regression model " + std::to_string(m)).c_str(), dv::run(2, "regression", m >= 7 ? "x y\n0 2.1\n1 5.5\n2 8.5\n3 10.3\n4 11.7\n5 12.1\n6 11.9\n7 12.1\n8 12\n9 11.9" : "x y\n0 2.1\n1 3.9\n2 6.8\n3 10.9\n4 15.2\n5 18.1\n6 20.2\n7 21.0\n8 21.3\n9 21.6", { { "model", std::to_string(m) } }), { "scatter" });
    for (const char* topic : { "naoparam", "descritiva", "pca", "correlacao", "naolinear", "regressao", "doses" }) {
        std::string j = dv::run(0, "sample", "", { { "topic", topic } });
        check(topic, j, { "EXEMPLO" });
    }
    for (int t = 0; t < 5; ++t) {
        static const char* topic[] = { "naoparam", "mann", "friedman", "naoparam", "cochran" };
        std::string j = dv::run(0, "sample", "", { { "topic", topic[t] } }), o;
        for (size_t i = j.find("\"data\":\"") + 8; j[i] != '"'; ++i) { if (j[i] == '\\') { ++i; o += j[i] == 'n' ? '\n' : '\t'; } else o += j[i]; }
        check((std::string("Sample of nonparametric test ") + std::to_string(t)).c_str(), dv::run(0, "nonparam", o, { { "test", std::to_string(t) } }), { "p " });
    }
    const char* np = "Trat Bloco Nota\nA 1 3\nA 2 4\nA 3 2\nB 1 7\nB 2 8\nB 3 9\nC 1 5\nC 2 5\nC 3 6";
    check("Kruskal-Wallis", dv::run(0, "nonparam", np, { { "test", "0" } }), { "7,2605", "Comparações duas a duas" });      // kruskal.test
    check("Friedman", dv::run(1, "nonparam", np, { { "test", "2" } }), { "6.0000", "0.0498" });                               // friedman.test
    check("Bartlett", dv::run(0, "nonparam", np, { { "test", "3" } }), { "p = " });
    check("Mann-Whitney", dv::run(0, "nonparam", "Controle Novo\n1 5\n2 6\n3 7\n4 9", { { "test", "1" } }), { "U = 0,0000" });
    check("Cochran", dv::run(0, "nonparam", "T1 T2 T3\n1 1 0\n1 0 0\n1 1 0\n1 1 1\n1 0 0", { { "test", "4" } }), { "Q = " });
    check("Descriptive in one line", dv::run(0, "descriptive", "12,5 13,1 12,9 14 13,3", {}), { "13,1600", "hist" });
    const char* mv = "Cult Altura Massa Teor\nx1 1 2 9\nx2 2 4.1 7\nx3 3 6.2 8\nx4 4 7.9 3\nx5 5 10.1 2";
    check("PCA", dv::run(0, "pca", mv, {}), { "Scree", "PC1", "x5" });
    check("Correlation matrix", dv::run(0, "corrmatrix", mv, { { "method", "0" }, { "adjust", "1" } }), { "heat", "Altura × Massa" });
    std::string ahp = "- 3 5 7\n- 1 3 5\n- - 1 3\n- - - 1";
    check("AHP with the reciprocals filled", dv::run(0, "ahp", ahp, {}), { "56,38%", "consistentes" });
    check("AHP not reciprocal", dv::run(0, "ahp", "1 3\n2 1", {}), { "inversas" }, false);
    for (int d = 0; d < 6; ++d) check(("Layout " + std::to_string(d)).c_str(), dv::run(0, "layout", "", { { "design", std::to_string(d) }, { "a", "4" }, { "b", "Dose: 0; 50" }, { "reps", "3" }, { "seed", "42" } }), { "field", "set.seed(42)", "\"data\":\"#" });
    check("Transform", dv::run(0, "transform", "Trat Valor\nA 4\nA 9\nB 16", { { "kind", "0" } }), { "Trat\\tValor\\nA\\t2\\nA\\t3\\nB\\t4" });
    check("Manual", dv::run(1, "manual", "", {}), { "\"id\":\"ancova\"" });
    check("Prompt", dv::run(0, "prompt", "F = 3,99", { { "mode", "3" }, { "question", "Qual o melhor?" } }), { "Qual o melhor?", "F = 3,99" });
    check("Numbers check", dv::run(0, "check", "CV de 27,9% e média 88,4", { { "sources", "CV 27.87 mean 30" } }), { "[\"88,4\"]" });
    check("Empty data", dv::run(2, "anova", "", {}), {}, false);
    check("Unknown section", dv::run(0, "x", "", {}), {}, false);
    if (dv::docx(0, "Teste").substr(0, 2) != "PK") { ++failures; std::puts("[FAIL] docx"); }
    std::printf("\n%d falha(s)\n", failures);
    return failures ? 1 : 0;
}
