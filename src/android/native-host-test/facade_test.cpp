// Desktop check of the Android facade: compiles the shared core + dv_facade.cpp with the
// project's MinGW toolchain and prints the JSON of each entry point.
// Build: src/android/native-host-test/run.bat
#include "dv_facade.h"

#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <string>
#include <vector>

using namespace datavance::mobile;

static int failures = 0;

static void expect(bool cond, const char* what) {
    std::printf("[%s] %s\n", cond ? " OK " : "FAIL", what);
    if (!cond) ++failures;
}

static bool contains(const std::string& s, const std::string& part) { return s.find(part) != std::string::npos; }

static int count(const std::string& s, const std::string& part) {
    int n = 0;
    for (size_t p = s.find(part); p != std::string::npos; p = s.find(part, p + part.size())) ++n;
    return n;
}

// Number that follows the first occurrence of `key` (NaN when absent)
static double num_after(const std::string& s, const std::string& key) {
    size_t p = s.find(key);
    return p == std::string::npos ? NAN : std::strtod(s.c_str() + p + key.size(), nullptr);
}

static bool near(double got, double want) { return std::fabs(got - want) <= 1e-6 * std::fmax(1.0, std::fabs(want)); }

int main() {
    // DIC demo of the desktop app: 4 treatments x 5 replicates
    std::vector<std::vector<double>> dic = {
        {35, 19, 31, 15, 30}, {40, 35, 46, 41, 33}, {39, 27, 20, 29, 45}, {27, 12, 13, 28, 30}};
    std::string a = anova_json("DIC", dic, {}, 0, 0.05, 0);
    std::printf("%.600s...\n\n", a.c_str());
    expect(contains(a, "\"ok\":true"), "ANOVA DIC ok");
    expect(contains(a, "\"means\":["), "ANOVA DIC has ranked means");
    expect(contains(a, "\"group\":\"a"), "Tukey letters present");

    // DBC with one missing plot
    std::vector<std::vector<double>> dbc = {
        {9.2, 13.4, 11.0, 9.2}, {21.1, 27.0, 26.4, 25.7}, {22.6, 29.9, NAN, 25.1}, {15.4, 11.9, 10.1, 12.3}};
    std::string b = anova_json("DBC", dbc, {"T1", "T2", "T3", "T4"}, 2, 0.05, 0);
    expect(contains(b, "\"ok\":true") && contains(b, "\"missing\":1"), "ANOVA DBC with missing plot");

    std::string bad = anova_json("DBC", {{1, 2}, {3}}, {}, 0, 0.05, 0);
    expect(contains(bad, "\"ok\":false"), "DBC ragged matrix rejected");

    // Reference values below are the ones test_runner.cpp checks against R
    std::vector<std::vector<int>> L = {{0, 1, 2, 3}, {1, 2, 3, 0}, {2, 3, 0, 1}, {3, 0, 1, 2}};
    std::string q = latin_json({{12, 15, 18, 11}, {14, NAN, 13, 17}, {16, 13, 19, 12}, {11, 17, 14, 20}}, L, {"A", "B", "C", "D"}, 0, 0.05);
    expect(near(num_after(q, "\"ss\":"), 83.22222222) && near(num_after(q, "\"p\":"), 0.01712166278) && contains(q, "\"dfError\":5"),
           "Latin square with missing plot matches R");
    std::string qc = latin_json({{12, 15, 18, 11}, {14, 16, 13, 17}, {16, 13, 19, 12}, {11, 17, 14, 20}}, L, {}, 0, 0.05);
    expect(contains(qc, "\"ok\":true") && near(num_after(qc, "\"levene\":{\"f\":"), 0.4444444444), "Complete Latin square, Levene matches R");
    auto badL = L; badL[0][0] = 1;
    expect(contains(latin_json({{1, 2, 3, 4}, {1, 2, 3, 4}, {1, 2, 3, 4}, {1, 2, 3, 4}}, badL, {}, 0, 0.05), "\"ok\":false"), "Invalid square rejected");

    std::vector<std::vector<double>> fc = {{20, 22, 21}, {25, NAN, 26}, {30, 31, 29}, {28, 27, NAN}, {18, 19, 17}, {33, 35, 34}};
    std::string f = factorial_json(fc, true, "Adubo", "Dose", {"a1", "a2", "a3"}, {"b1", "b2"}, 0, 0.05);
    expect(near(num_after(f, "\"source\":\"Adubo\",\"df\":2,\"ss\":"), 92.90769231) &&
           near(num_after(f, "\"source\":\"Adubo x Dose\",\"df\":2,\"ss\":"), 235.8686869) && contains(f, "\"dfError\":8"),
           "Factorial in blocks with missing plots matches R");
    expect(contains(f, "\"interactionSignificant\":true") && count(f, "\"within\":\"\"") == 2 && count(f, "\"within\":") == 7 &&
           contains(f, "\"factor\":\"Dose\",\"within\":\"a2\"") && contains(f, "Desdobramento: Adubo dentro de b1"),
           "Significant interaction is split both ways");
    std::string fu = factorial_json({{20, 22, 21, 23}, {25, 24}, {30, 31, 29}, {28, 27, 30, 26}, {18, 19}, {33, 35, 34}}, false,
                                    "A", "B", {"1", "2", "3"}, {"1", "2"}, 0, 0.05);
    expect(near(num_after(fu, "\"source\":\"A x B\",\"df\":2,\"ss\":"), 226.2746637) && contains(fu, "\"dfError\":12"),
           "Unbalanced factorial in DIC matches R");
    std::string fn = factorial_json({{10, 11, 12}, {12, 13, 14}, {20, 21, 22}, {22, 23, 24.5}}, false, "A", "B", {"1", "2"}, {"1", "2"}, 0, 0.05);
    expect(contains(fn, "\"interactionSignificant\":false") && count(fn, "\"within\":") == 2, "No split without interaction");
    expect(contains(factorial_json({{1, 2}, {1, 2}, {1, 2}}, false, "A", "B", {"1", "2"}, {"1", "2"}, 0, 0.05), "\"ok\":false"), "Incomplete factorial rejected");

    std::string d = descriptive_json({4.1, 5.2, 6.3, 5.5, 4.9, 5.0, 6.1, 5.8}, "Altura");
    expect(contains(d, "\"ok\":true") && contains(d, "\"shapiro\":{"), "Descriptive + Shapiro-Wilk");

    std::string r = regression_json({0, 50, 100, 150, 200}, {20, 31, 38, 40, 37}, 2);
    std::printf("%.400s...\n\n", r.c_str());
    expect(contains(r, "\"ok\":true") && contains(r, "\"critical\":{"), "Quadratic regression with critical point");
    expect(contains(r, "\"type\":\"Ponto de Maximo\""), "Downward parabola reports a maximum");
    std::string up = regression_json({0, 50, 100, 150, 200}, {40, 31, 25, 24, 28}, 2);
    expect(contains(up, "\"type\":\"Ponto de Minimo\""), "Upward parabola reports a minimum");

    std::string demos = demos_json();
    expect(contains(demos, "DEMODIC") && contains(demos, "DEMODBC") && contains(demos, "DEMOQUA") && contains(demos, "\"levelsA\":3,\"levelsB\":4"), "Demo datasets exported");

    std::printf("\n%d falha(s)\n", failures);
    return failures == 0 ? 0 : 1;
}
