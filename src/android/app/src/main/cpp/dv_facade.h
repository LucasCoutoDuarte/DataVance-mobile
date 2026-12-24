#pragma once
// Facade between the DataVance statistical core (src/core) and the Android app.
// Plain C++ only (no JNI, no Android headers): every function takes simple vectors
// and returns a UTF-8 JSON document, so the same code is tested on the desktop
// (native-host-test) and called from Kotlin through jni_bridge.cpp.

#include <string>
#include <vector>

namespace datavance {
namespace mobile {

// Mean test codes shared with Kotlin (MeanTest enum, same order as core::MeanTestType).
// 0 Tukey, 1 Duncan, 2 Scott-Knott, 3 Dunnett, 4 SNK, 5 t (DMS), 6 Bonferroni,
// 7 Scheffe, 8 Games-Howell, 9 Waller-Duncan

// design: "DIC" (data = one vector of replicates per treatment, sizes may differ)
//         "DBC" (data[treatment][block]; NaN = missing plot, estimated by least squares)
std::string anova_json(const std::string& design,
                       const std::vector<std::vector<double>>& data,
                       const std::vector<std::string>& treatment_names,
                       int mean_test, double alpha, int control_index);

// DQL: data[row][column] and treatments[row][column] (0-based treatment index; NaN = missing plot).
std::string latin_json(const std::vector<std::vector<double>>& data,
                       const std::vector<std::vector<int>>& treatments,
                       const std::vector<std::string>& treatment_names,
                       int mean_test, double alpha);

// Factorial A x B in DIC (blocks = false) or DBC. cells[i * levels_b.size() + j] holds the
// replicates (or blocks) of level i of A with level j of B; NaN = missing plot.
// Besides the ANOVA it returns "comparisons": the means of A and of B and, when the interaction
// is significant at alpha, each factor within every level of the other.
std::string factorial_json(const std::vector<std::vector<double>>& cells, bool blocks,
                           const std::string& factor_a, const std::string& factor_b,
                           const std::vector<std::string>& levels_a, const std::vector<std::string>& levels_b,
                           int mean_test, double alpha);

// Descriptive statistics plus Shapiro-Wilk and Kolmogorov-Smirnov.
std::string descriptive_json(const std::vector<double>& values, const std::string& name);

// Polynomial regression of degree 1 to 4, Pearson correlation and a sampled curve.
std::string regression_json(const std::vector<double>& x, const std::vector<double>& y, int degree);

// Built-in example datasets (DIC, DBC, DQL and FATORIAL), from src/data/demo_data.h.
std::string demos_json();

} // namespace mobile
} // namespace datavance
