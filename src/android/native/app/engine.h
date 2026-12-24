#pragma once
// The analyses of DataVance behind one call: the data table as text and the options in, a JSON with
// tables, chart data and the full report out. No JNI and no window here, so it is tested on the computer.

#include <map>
#include <string>

namespace dv {

using OptionMap = std::map<std::string, std::string>;

// kind: anova, regression, correlation, nonparam, descriptive, pca, corrmatrix, ahp, layout, transform,
//       sample, manual, prompt, check.   lang: 0 pt-BR, 1 en, 2 es.   Never throws.
std::string run(int lang, const std::string& kind, const std::string& text, const OptionMap& options);

// Word document of a report (bytes of the .docx)
std::string docx(int lang, const std::string& report);

} // namespace dv
