// Reading of the data table and follow-up of the ANOVA: the code of the Windows program (ui/main_window.cpp).

const double kNaN = std::numeric_limits<double>::quiet_NaN();

// Role of a column, inferred from its header name
enum class Role { None, Trt, Blk, Rep, Row, Col, A, B, C, Loc };

// Lower case letters and digits, without accents ("Época" -> "epoca", "Año" -> "ano")
std::string normalize_name(const std::string& s) {
    std::string out;
    for (size_t i = 0; i < s.size(); ++i) {
        unsigned char ch = s[i];
        if (ch == 0xC3 && i + 1 < s.size()) {     // U+00C0 to U+00FF
            static const char plain[] = "aaaaaaaceeeeiiiidnooooo ouuuuy saaaaaaaceeeeiiiidnooooo ouuuuy y";
            unsigned char c2 = s[++i];
            if (c2 >= 0x80 && c2 <= 0xBF && plain[c2 - 0x80] != ' ') out += plain[c2 - 0x80];
            continue;
        }
        if (ch >= 0x80) continue;
        if (std::isalnum(ch)) out += (char)std::tolower(ch);
    }
    return out;
}

bool starts_with(const std::string& s, const char* p) {
    return s.rfind(p, 0) == 0;
}

Role role_from_name(const std::string& name) {
    std::string n = normalize_name(name);
    if (n.empty()) return Role::None;
    if (n == "a" || n == "fa" || n == "fatora" || n == "fator1" || n == "factora" || n == "factor1") return Role::A;
    if (n == "b" || n == "fb" || n == "fatorb" || n == "fator2" || n == "factorb" || n == "factor2") return Role::B;
    if (n == "c" || n == "fc" || n == "fatorc" || n == "fator3" || n == "factorc" || n == "factor3") return Role::C;
    // Names with digits are treatment columns of a wide table ("Trat1", "T2")
    for (char ch : n) if (std::isdigit((unsigned char)ch)) return Role::None;
    if (starts_with(n, "subp")) return Role::B;
    // Experiment of a joint analysis: Local, Ano, Safra, Ambiente, Experimento...
    if (starts_with(n, "local") || starts_with(n, "ambiente") || n == "amb" || n == "ano" || n == "anos" || starts_with(n, "safra") ||
        starts_with(n, "experimento") || n == "exp" || n == "site" || starts_with(n, "municip") || n == "cidade" || n == "fazenda" ||
        n == "env" || n == "environment" || n == "location" || n == "locations" || n == "year" || n == "years" || starts_with(n, "season") ||
        starts_with(n, "campana") || starts_with(n, "zafra") || n == "sitio" || n == "lugar" || n == "trial" || n == "experiment" || n == "farm") return Role::Loc;
    // Time of evaluation (split plot in time): Tempo, Dia(s), Epoca, Avaliacao, Semana, Mes, DAS/DAP/DAE/DAT
    if (starts_with(n, "tempo") || n == "dia" || n == "dias" || starts_with(n, "epoca") || starts_with(n, "avalia") ||
        starts_with(n, "semana") || n == "mes" || n == "meses" || n == "das" || n == "dap" || n == "dae" || n == "dat" ||
        n == "time" || n == "times" || n == "day" || n == "days" || n == "week" || n == "weeks" || n == "month" || n == "months" ||
        starts_with(n, "tiempo") || starts_with(n, "evalua")) return Role::B;
    if (starts_with(n, "parc") || n == "plot" || n == "mainplot" || n == "wholeplot") return Role::A;
    if (starts_with(n, "trat") || n == "trt" || starts_with(n, "treat")) return Role::Trt;
    if (starts_with(n, "dose") || starts_with(n, "dosag") || starts_with(n, "nivel") || starts_with(n, "niveis") || starts_with(n, "dosis") || n == "level" || n == "levels") return Role::Trt;
    if (starts_with(n, "bloc") || starts_with(n, "bloq") || n == "bl" || n == "block") return Role::Blk;
    if (starts_with(n, "rep")) return Role::Rep;
    if (starts_with(n, "lin") || n == "row" || n == "rows" || n == "fila" || n == "filas") return Role::Row;
    if (starts_with(n, "colun") || n == "col" || starts_with(n, "column")) return Role::Col;
    return Role::None;
}

struct InputTable {
    data::DataMatrix m;
    std::vector<bool> numeric;   // column holds numbers (missing cells allowed)
    std::vector<bool> text;      // column holds labels
    std::vector<Role> role;
    bool has_header = false;

    int rows() const { return m.rows; }
    int cols() const { return m.cols; }
    double val(int r, int c) const {
        if (r < 0 || r >= m.rows || c < 0 || c >= (int)m.values[r].size()) return kNaN;
        return m.values[r][c];
    }
    std::string cell(int r, int c) const {
        if (r < 0 || r >= (int)m.raw_cells.size() || c < 0 || c >= (int)m.raw_cells[r].size()) return "";
        std::string s = m.raw_cells[r][c];
        while (!s.empty() && (s.back() == ' ' || s.back() == '\r')) s.pop_back();
        while (!s.empty() && s.front() == ' ') s.erase(s.begin());
        return s;
    }
    std::string name(int c) const {
        return (c >= 0 && c < (int)m.col_names.size()) ? m.col_names[c] : ("Col " + std::to_string(c + 1));
    }
    int find_role(Role r) const {
        for (int c = 0; c < cols(); ++c) if (role[c] == r) return c;
        return -1;
    }
    // Numeric columns that are not design factors (candidate response variables)
    std::vector<int> response_cols() const {
        std::vector<int> v;
        for (int c = 0; c < cols(); ++c) if (numeric[c] && role[c] == Role::None) v.push_back(c);
        return v;
    }
    bool is_long() const {
        if (cols() < 2) return false;
        for (int c = 0; c < cols(); ++c) if (role[c] != Role::None || text[c]) return true;
        return false;
    }
};

// roles: "A,B,Blk,-" when the caller already knows what each column is (names stay free)
InputTable read_input_table(const std::string& text, const std::string& roles) {
    InputTable t;
    t.m = data::FileIO::parse_table_text(text);
    int nc = t.m.cols;
    t.numeric.assign(nc, false);
    t.text.assign(nc, false);
    t.role.assign(nc, Role::None);
    for (int c = 0; c < nc; ++c) {
        if (c < (int)t.m.col_names.size() && t.m.col_names[c] != "Col " + std::to_string(c + 1)) t.has_header = true;
    }
    for (int c = 0; c < nc; ++c) {
        int n_num = 0, n_txt = 0;
        for (int r = 0; r < t.m.rows; ++r) {
            std::string s = t.cell(r, c);
            if (s.empty()) continue;
            bool ok = false;
            data::FileIO::parse_number(s, &ok);
            if (ok) ++n_num;
            else if (!std::isnan(t.val(r, c)) || (s != "NA" && s != "na" && s != "." && s != "-" && s != "NaN")) ++n_txt;
        }
        t.numeric[c] = n_num > 0 && n_txt == 0;
        t.text[c] = n_txt > 0;
    }
    if (t.has_header) {
        for (int c = 0; c < nc; ++c) t.role[c] = role_from_name(t.m.col_names[c]);
    }
    if (!roles.empty()) {
        static const std::map<std::string, Role> by_name = { { "Trt", Role::Trt }, { "Blk", Role::Blk }, { "Rep", Role::Rep },
            { "Row", Role::Row }, { "Col", Role::Col }, { "A", Role::A }, { "B", Role::B } };
        std::istringstream in(roles);
        std::string r;
        for (int c = 0; c < nc && std::getline(in, r, ','); ++c) {
            auto it = by_name.find(r);
            t.role[c] = it == by_name.end() ? Role::None : it->second;
        }
    }
    return t;
}

// A factor column turned into level indices (levels in order of first appearance)
struct Factor {
    std::vector<std::string> levels;
    std::vector<int> idx;   // per row, -1 when empty
};

Factor make_factor(const InputTable& t, int c) {
    Factor f;
    f.idx.assign(t.rows(), -1);
    std::map<std::string, int> pos;
    for (int r = 0; r < t.rows(); ++r) {
        std::string s = t.cell(r, c);
        if (s.empty()) continue;
        auto it = pos.find(s);
        if (it == pos.end()) {
            int id = (int)f.levels.size();
            pos[s] = id;
            f.levels.push_back(s);
            f.idx[r] = id;
        } else {
            f.idx[r] = it->second;
        }
    }
    return f;
}

std::string fmt_count(int n, const std::string& singular, const std::string& plural) {
    return std::to_string(n) + " " + (n == 1 ? singular : plural);
}

std::string join_names(const std::vector<std::string>& v, size_t max_items = 6) {
    std::string s;
    for (size_t i = 0; i < v.size() && i < max_items; ++i) {
        if (i) s += ", ";
        s += v[i];
    }
    if (v.size() > max_items) s += ", ...";
    return s;
}

std::vector<std::string> default_names(const char* prefix, int n) {
    std::vector<std::string> v;
    for (int i = 0; i < n; ++i) v.push_back(std::string(prefix) + std::to_string(i + 1));
    return v;
}

// Factor columns and response for a long-format table.
// needed: roles the design requires, in the order unnamed label columns fill them.
struct LongLayout {
    std::map<Role, int> col;   // role -> column
    int response = -1;
    std::string note;
    std::string error;
};

LongLayout map_long_layout(const InputTable& t, const std::vector<Role>& needed) {
    LongLayout L;
    std::vector<bool> used(t.cols(), false);
    bool factorial = std::find(needed.begin(), needed.end(), Role::B) != needed.end();
    auto is_factor_role = [](Role r) { return r == Role::A || r == Role::B || r == Role::C; };
    for (Role r : needed) {
        int c = t.find_role(r);
        // Accepted aliases
        if (c < 0 && r == Role::Trt) c = t.find_role(Role::A);
        if (c < 0 && r == Role::A && !factorial) c = t.find_role(Role::Trt);
        if (c >= 0 && !used[c]) { L.col[r] = c; used[c] = true; }
    }
    // Unnamed label columns (and, in factorials, a Trat/Dose column) fill the remaining roles, left to right
    for (Role r : needed) {
        if (L.col.count(r)) continue;
        for (int c = 0; c < t.cols(); ++c) {
            if (used[c]) continue;
            bool label = t.text[c] && t.role[c] == Role::None;
            bool trt_as_factor = factorial && is_factor_role(r) && t.role[c] == Role::Trt;
            if (label || trt_as_factor) { L.col[r] = c; used[c] = true; break; }
        }
    }
    // A split-plot or factorial in blocks may call its blocks "Rep"
    for (Role r : needed) {
        if (!L.col.count(r) && r == Role::Blk) {
            int c = t.find_role(Role::Rep);
            if (c >= 0 && !used[c]) {
                L.col[r] = c; used[c] = true;
                L.note += tr("ui.a_coluna") + t.name(c) + tr("ui.foi_usada_como_blocos");
            }
        }
    }
    for (Role r : needed) {
        if (!L.col.count(r)) {
            std::string what = tr("ui.fator");
            switch (r) {
                case Role::Trt: what = tr("ui.trat_tratamentos"); break;
                case Role::Blk: what = tr("ui.bloco"); break;
                case Role::Row: what = tr("ui.linha"); break;
                case Role::Col: what = tr("ui.coluna"); break;
                case Role::A: what = tr("ui.a_fator_a_parcela"); break;
                case Role::B: what = tr("ui.b_fator_b_subparcela"); break;
                case Role::C: what = tr("ui.c_fator_c"); break;
                case Role::Loc: what = tr("ui.local_ou_ano_safra_ambiente"); break;
                default: break;
            }
            L.error = std::string(tr("ui.falta_a_coluna")) + what + tr("ui.nomeie_as_colunas_na_primeira_linha_ex");
            return L;
        }
    }
    std::vector<int> resp;
    for (int c : t.response_cols()) if (!used[c]) resp.push_back(c);
    if (resp.empty()) {
        L.error = tr("ui.nenhuma_coluna_numerica_de_resposta_foi");
        return L;
    }
    L.response = resp[0];
    if (resp.size() > 1) {
        std::vector<std::string> others;
        for (size_t i = 1; i < resp.size(); ++i) others.push_back(t.name(resp[i]));
        L.note += tr("ui.variavel_resposta_analisada") + t.name(L.response) + tr("ui.outras_colunas_numericas_ignoradas") +
                  join_names(others) + tr("ui.para_analisa_las_deixe_a_coluna_desejada");
    }
    return L;
}

// Groups of observations (one per treatment), for DIC, Kruskal-Wallis, Bartlett, Mann-Whitney
struct Groups {
    std::string response;       // name of the response column (long format)
    std::vector<std::vector<double>> data;
    std::vector<std::string> names;
    std::string note;
    std::string error;
};

// Treatments x blocks matrix, for DBC, Friedman, Cochran
struct TwoWay {
    std::string response;       // name of the response column (long format)
    std::vector<std::vector<double>> data;   // [treatment][block]
    std::vector<std::string> trt_names;
    std::vector<std::string> blk_names;
    std::string note;
    std::string error;
    int n_missing = 0;          // plots without a value (estimated in the ANOVA)
};

// groups_hint: number of groups for a single column of values (0 = unknown)
Groups build_groups(const InputTable& t, int groups_hint, int reps_hint) {
    Groups g;
    if (t.rows() == 0) { g.error = tr("ui.nao_ha_dados_cole_ou_digite_os_valores_na"); return g; }
    int missing = 0;
    if (t.is_long()) {
        LongLayout L = map_long_layout(t, { Role::Trt });
        if (!L.error.empty()) { g.error = L.error; return g; }
        Factor f = make_factor(t, L.col[Role::Trt]);
        g.names = f.levels;
        g.data.assign(f.levels.size(), {});
        for (int r = 0; r < t.rows(); ++r) {
            double v = t.val(r, L.response);
            if (f.idx[r] < 0) continue;
            if (std::isnan(v)) { ++missing; continue; }
            g.data[f.idx[r]].push_back(v);
        }
        g.note = L.note + tr("ui.formato_longo_grupos_na_coluna") + t.name(L.col[Role::Trt]) + tr("ui.resposta_em") + t.name(L.response) + "'.\n"; g.response = t.name(L.response);
    } else {
        std::vector<int> num = t.response_cols();
        if (num.size() >= 2) {
            for (int c : num) {
                std::vector<double> col;
                for (int r = 0; r < t.rows(); ++r) {
                    double v = t.val(r, c);
                    if (std::isnan(v)) { ++missing; continue; }
                    col.push_back(v);
                }
                g.data.push_back(col);
                g.names.push_back(t.has_header ? t.name(c) : "T" + std::to_string(g.names.size() + 1));
            }
            g.note = tr("ui.formato_largo_cada_coluna_e_um_tratamento");
        } else if (num.size() == 1) {
            std::vector<double> vals;
            for (int r = 0; r < t.rows(); ++r) {
                double v = t.val(r, num[0]);
                if (!std::isnan(v)) vals.push_back(v); else ++missing;
            }
            int k = groups_hint;
            if (k < 2) { g.error = tr("ui.informe_o_numero_de_tratamentos_grupos_ou"); return g; }
            int n = (int)vals.size();
            int r = reps_hint > 0 ? reps_hint : (n % k == 0 ? n / k : 0);
            if (r <= 0 || r * k != n) {
                g.error = tr("ui.coluna_unica_com") + std::to_string(n) + tr("ui.valores_nao_se_divide_em") + std::to_string(k) +
                          tr("ui.grupos") + (reps_hint > 0 ? tr("ui.de") + std::to_string(reps_hint) + tr("ui.repeticoes_2") : tr("ui.iguais")) +
                          tr("ui.confira_os_campos_ou_use_o_formato_longo");
                return g;
            }
            for (int i = 0; i < k; ++i) {
                g.data.emplace_back(vals.begin() + i * r, vals.begin() + (i + 1) * r);
                g.names.push_back("T" + std::to_string(i + 1));
            }
            g.note = tr("ui.coluna_unica_valores_lidos_em_sequencia") + fmt_count(k, tr("ui.grupo"), tr("ui.grupos_2")) + tr("ui.de") +
                     fmt_count(r, tr("ui.valor"), tr("ui.valores")) + tr("ui.t1_primeiro");
        } else {
            g.error = tr("ui.nenhuma_coluna_numerica_foi_encontrada");
            return g;
        }
    }
    // Drop empty groups (levels whose values are all missing)
    for (size_t i = g.data.size(); i-- > 0;) {
        if (g.data[i].empty()) {
            g.note += tr("ui.grupo_2") + g.names[i] + tr("ui.sem_valores_validos_foi_ignorado");
            g.data.erase(g.data.begin() + i);
            g.names.erase(g.names.begin() + i);
        }
    }
    if (missing > 0) g.note += fmt_count(missing, tr("ui.valor_ausente_na_ou_vazio_foi_ignorado"), tr("ui.valores_ausentes_na_ou_vazios_foram")) + ".\n";
    return g;
}

TwoWay build_two_way(const InputTable& t, int groups_hint, int blocks_hint) {
    TwoWay w;
    if (t.rows() == 0) { w.error = tr("ui.nao_ha_dados_cole_ou_digite_os_valores_na"); return w; }
    if (t.is_long()) {
        LongLayout L = map_long_layout(t, { Role::Trt, Role::Blk });
        if (!L.error.empty()) { w.error = L.error; return w; }
        Factor ft = make_factor(t, L.col[Role::Trt]);
        Factor fb = make_factor(t, L.col[Role::Blk]);
        w.trt_names = ft.levels;
        w.blk_names = fb.levels;
        w.data.assign(ft.levels.size(), std::vector<double>(fb.levels.size(), kNaN));
        for (int r = 0; r < t.rows(); ++r) {
            if (ft.idx[r] < 0 || fb.idx[r] < 0) continue;
            double& cellv = w.data[ft.idx[r]][fb.idx[r]];
            if (!std::isnan(cellv)) {
                w.error = tr("ui.ha_mais_de_uma_observacao_para_o") + ft.levels[ft.idx[r]] + tr("ui.no_bloco") +
                          fb.levels[fb.idx[r]] + tr("ui.em_blocos_cada_tratamento_aparece_uma_vez");
                return w;
            }
            cellv = t.val(r, L.response);
        }
        w.note = L.note + tr("ui.formato_longo_tratamentos_em") + t.name(L.col[Role::Trt]) + tr("ui.blocos_em") +
                 t.name(L.col[Role::Blk]) + tr("ui.resposta_em") + t.name(L.response) + "'.\n"; w.response = t.name(L.response);
    } else {
        std::vector<int> num = t.response_cols();
        if (num.size() >= 2) {
            w.data.assign(num.size(), std::vector<double>(t.rows(), kNaN));
            for (size_t i = 0; i < num.size(); ++i) {
                w.trt_names.push_back(t.has_header ? t.name(num[i]) : "T" + std::to_string(i + 1));
                for (int r = 0; r < t.rows(); ++r) w.data[i][r] = t.val(r, num[i]);
            }
            w.blk_names = default_names("B", t.rows());
            w.note = tr("ui.formato_largo_cada_coluna_e_um_tratamento_2");
        } else if (num.size() == 1) {
            std::vector<double> vals;
            for (int r = 0; r < t.rows(); ++r) vals.push_back(t.val(r, num[0]));
            int k = groups_hint;
            int n = (int)vals.size();
            int b = blocks_hint > 0 ? blocks_hint : (k > 0 && n % k == 0 ? n / k : 0);
            if (k < 2 || b < 2 || k * b != n) {
                w.error = tr("ui.coluna_unica_com") + std::to_string(n) + tr("ui.valores_mas_sao_necessarios_tratamentos_x") +
                          std::to_string(std::max(k, 0)) + " x " + std::to_string(std::max(b, 0)) + tr("ui.confira_os_campos_ou_use_o_formato_longo_2");
                return w;
            }
            w.data.assign(k, std::vector<double>(b, kNaN));
            for (int i = 0; i < k; ++i)
                for (int j = 0; j < b; ++j) w.data[i][j] = vals[i * b + j];
            w.trt_names = default_names("T", k);
            w.blk_names = default_names("B", b);
            w.note = tr("ui.coluna_unica_valores_do_tratamento_1_em");
        } else {
            w.error = tr("ui.nenhuma_coluna_numerica_foi_encontrada");
            return w;
        }
    }
    for (size_t i = 0; i < w.data.size(); ++i)
        for (size_t j = 0; j < w.data[i].size(); ++j)
            if (std::isnan(w.data[i][j])) ++w.n_missing;
    return w;
}

// Two crossed factors with replicates or blocks: data[a][b][r]
struct ThreeWay {
    std::string response;       // name of the response column (long format)
    std::vector<std::vector<std::vector<double>>> data;
    std::vector<std::string> a_names, b_names;
    std::string a_label = tr("ui.fator_a"), b_label = tr("ui.fator_b_2");
    std::string note;
    std::string error;
    int n_missing = 0;          // plots without a value (DBC) or absent replicates (DIC)
};

ThreeWay build_crossed(const InputTable& t, bool by_block, int a_hint, int b_hint, int r_hint,
                       const std::string& a_default, const std::string& b_default) {
    ThreeWay w;
    w.a_label = a_default;
    w.b_label = b_default;
    if (t.rows() == 0) { w.error = tr("ui.nao_ha_dados_cole_ou_digite_os_valores_na"); return w; }
    if (t.is_long()) {
        std::vector<Role> need = { Role::A, Role::B };
        if (by_block) need.push_back(Role::Blk);
        LongLayout L = map_long_layout(t, need);
        if (!L.error.empty()) { w.error = L.error; return w; }
        Factor fa = make_factor(t, L.col[Role::A]);
        Factor fb = make_factor(t, L.col[Role::B]);
        w.a_names = fa.levels;
        w.b_names = fb.levels;
        if (t.has_header) {
            w.a_label = t.name(L.col[Role::A]);
            w.b_label = t.name(L.col[Role::B]);
        }
        int na = (int)fa.levels.size(), nb = (int)fb.levels.size();
        if (by_block) {
            Factor fk = make_factor(t, L.col[Role::Blk]);
            int nk = (int)fk.levels.size();
            w.data.assign(na, std::vector<std::vector<double>>(nb, std::vector<double>(nk, kNaN)));
            for (int r = 0; r < t.rows(); ++r) {
                if (fa.idx[r] < 0 || fb.idx[r] < 0 || fk.idx[r] < 0) continue;
                double& cellv = w.data[fa.idx[r]][fb.idx[r]][fk.idx[r]];
                if (!std::isnan(cellv)) {
                    w.error = tr("ui.ha_mais_de_uma_observacao_para") + fa.levels[fa.idx[r]] + " x " + fb.levels[fb.idx[r]] +
                              tr("ui.no_bloco_2") + fk.levels[fk.idx[r]] + "'.";
                    return w;
                }
                cellv = t.val(r, L.response);
            }
            for (int i = 0; i < na; ++i)
                for (int j = 0; j < nb; ++j)
                    for (int k = 0; k < nk; ++k)
                        if (std::isnan(w.data[i][j][k])) ++w.n_missing;
            w.note = L.note + tr("ui.formato_longo") + w.a_label + " (" + std::to_string(na) + tr("ui.niveis_x") + w.b_label + " (" +
                     std::to_string(nb) + tr("ui.niveis_blocos_em") + t.name(L.col[Role::Blk]) + "' (" + std::to_string(nk) +
                     tr("ui.resposta_em_2") + t.name(L.response) + "'.\n"; w.response = t.name(L.response);
        } else {
            std::vector<std::vector<std::vector<double>>> cells(na, std::vector<std::vector<double>>(nb));
            int missing = 0;
            for (int r = 0; r < t.rows(); ++r) {
                if (fa.idx[r] < 0 || fb.idx[r] < 0) continue;
                double v = t.val(r, L.response);
                if (std::isnan(v)) { ++missing; continue; }
                cells[fa.idx[r]][fb.idx[r]].push_back(v);
            }
            size_t reps = 0;
            for (int i = 0; i < na; ++i)
                for (int j = 0; j < nb; ++j) reps = std::max(reps, cells[i][j].size());
            for (int i = 0; i < na; ++i)
                for (int j = 0; j < nb; ++j) {
                    if (cells[i][j].empty()) {
                        w.error = tr("ui.a_combinacao") + fa.levels[i] + " x " + fb.levels[j] + tr("ui.nao_tem_nenhuma_observacao_todas_as");
                        return w;
                    }
                    w.n_missing += (int)(reps - cells[i][j].size());
                    cells[i][j].resize(reps, kNaN);
                }
            w.data = cells;
            w.note = L.note + tr("ui.formato_longo") + w.a_label + " (" + std::to_string(na) + tr("ui.niveis_x") + w.b_label + " (" +
                     std::to_string(nb) + tr("ui.niveis") + fmt_count((int)reps, tr("ui.repeticao"), tr("ui.repeticoes_3")) + tr("ui.resposta_em_3") +
                     t.name(L.response) + "'.\n"; w.response = t.name(L.response);
            if (missing > 0) w.note += fmt_count(missing, tr("ui.valor_ausente_ignorado"), tr("ui.valores_ausentes_ignorados")) + ".\n";
        }
    } else {
        std::vector<int> num = t.response_cols();
        if (num.size() != 1) {
            w.error = tr("ui.para_fatorial_e_parcelas_subdivididas_use");
            return w;
        }
        std::vector<double> vals;
        for (int r = 0; r < t.rows(); ++r) vals.push_back(t.val(r, num[0]));
        int a = a_hint, b = b_hint, r = r_hint;
        int n = (int)vals.size();
        if (a < 2 || b < 2 || r < 2 || a * b * r != n) {
            w.error = tr("ui.coluna_unica_com") + std::to_string(n) + tr("ui.valores_mas_os_campos_indicam") + std::to_string(std::max(a, 0)) +
                      " x " + std::to_string(std::max(b, 0)) + " x " + std::to_string(std::max(r, 0)) + " = " +
                      std::to_string(std::max(a, 0) * std::max(b, 0) * std::max(r, 0)) + tr("ui.valores_confira_os_campos_ou_use_o");
            return w;
        }
        for (double v : vals) if (std::isnan(v)) ++w.n_missing;
        w.data.assign(a, std::vector<std::vector<double>>(b, std::vector<double>(r)));
        int idx = 0;
        for (int i = 0; i < a; ++i)
            for (int j = 0; j < b; ++j)
                for (int k = 0; k < r; ++k) w.data[i][j][k] = vals[idx++];
        w.a_names = default_names("A", a);
        w.b_names = default_names("B", b);
        w.note = tr("ui.coluna_unica_valores_lidos_na_ordem_a1_b1");
    }
    return w;
}

// Factorial A x B plus an additional treatment: rows whose A (or B) is "Testemunha", "Adicional",
// "Controle"... or empty belong to the additional treatment
struct AdditionalLayout {
    std::string response;       // name of the response column (long format)
    std::vector<std::vector<std::vector<double>>> data;   // data[a][b][rep or block]
    std::vector<double> additional;
    std::vector<std::string> a_names, b_names;
    std::string a_label = tr("ui.fator_a"), b_label = tr("ui.fator_b_2"), add_label = tr("ui.adicional");
    std::string note, error;
};

bool is_additional_label(const std::string& raw) {
    std::string n = normalize_name(raw);
    if (n.empty() || raw == "-") return true;
    for (const char* k : { "adicional", "testemunha", "controle", "control", "padrao", "ad", "test", "check" })
        if (n == k) return true;
    return starts_with(n, "testem") || starts_with(n, "adicion") || starts_with(n, "testig") || starts_with(n, "addition");
}

AdditionalLayout build_additional(const InputTable& t, bool by_block) {
    AdditionalLayout w;
    if (t.rows() == 0) { w.error = tr("ui.nao_ha_dados_cole_ou_digite_os_valores_na"); return w; }
    if (!t.is_long()) {
        w.error = tr("ui.use_o_formato_longo_por_exemplo_fonte");
        return w;
    }
    std::vector<Role> need = { Role::A, Role::B };
    if (by_block) need.push_back(Role::Blk);
    LongLayout L = map_long_layout(t, need);
    if (!L.error.empty()) { w.error = L.error; return w; }
    int ca = L.col[Role::A], cb = L.col[Role::B];
    if (t.has_header) { w.a_label = t.name(ca); w.b_label = t.name(cb); }
    std::map<std::string, int> pa, pb, pk;
    std::vector<int> ia(t.rows(), -1), ib(t.rows(), -1), ik(t.rows(), 0);
    std::vector<char> is_add(t.rows(), 0);
    std::vector<std::string> blk_levels;
    bool any_add = false;
    for (int r = 0; r < t.rows(); ++r) {
        std::string sa = t.cell(r, ca), sb = t.cell(r, cb);
        if (is_additional_label(sa) || is_additional_label(sb)) {
            if (sa.empty() && sb.empty() && std::isnan(t.val(r, L.response))) continue;
            is_add[r] = 1;
            if (!any_add) {
                std::string lbl = !sa.empty() && is_additional_label(sa) && normalize_name(sa).size() > 0 ? sa
                                : (!sb.empty() && is_additional_label(sb) && normalize_name(sb).size() > 0 ? sb : tr("ui.adicional"));
                w.add_label = lbl;
            }
            any_add = true;
        } else {
            if (!pa.count(sa)) { pa[sa] = (int)w.a_names.size(); w.a_names.push_back(sa); }
            if (!pb.count(sb)) { pb[sb] = (int)w.b_names.size(); w.b_names.push_back(sb); }
            ia[r] = pa[sa]; ib[r] = pb[sb];
        }
        if (by_block) {
            std::string sk = t.cell(r, L.col[Role::Blk]);
            if (!pk.count(sk)) { pk[sk] = (int)blk_levels.size(); blk_levels.push_back(sk); }
            ik[r] = pk[sk];
        }
    }
    if (!any_add) {
        w.error = tr("ui.nao_encontrei_o_tratamento_adicional_nas") + t.name(ca) + tr("ui.ou_deixe_essa_celula_vazia");
        return w;
    }
    int na = (int)w.a_names.size(), nb = (int)w.b_names.size();
    if (by_block) {
        int nk = (int)blk_levels.size();
        w.data.assign(na, std::vector<std::vector<double>>(nb, std::vector<double>(nk, kNaN)));
        w.additional.assign(nk, kNaN);
        for (int r = 0; r < t.rows(); ++r) {
            double v = t.val(r, L.response);
            double* cellv = is_add[r] ? &w.additional[ik[r]] : (ia[r] >= 0 ? &w.data[ia[r]][ib[r]][ik[r]] : nullptr);
            if (!cellv) continue;
            if (!std::isnan(*cellv)) {
                w.error = std::string(tr("ui.ha_mais_de_uma_observacao_para")) + (is_add[r] ? w.add_label : w.a_names[ia[r]] + " x " + w.b_names[ib[r]]) +
                          tr("ui.no_bloco_2") + blk_levels[ik[r]] + "'.";
                return w;
            }
            *cellv = v;
        }
        w.note = L.note + tr("ui.formato_longo") + w.a_label + " (" + std::to_string(na) + ") x " + w.b_label + " (" + std::to_string(nb) +
                 tr("ui.niveis_tratamento_adicional") + w.add_label + "', " + std::to_string(nk) + tr("ui.blocos_resposta_em") + t.name(L.response) + "'.\n"; w.response = t.name(L.response);
    } else {
        w.data.assign(na, std::vector<std::vector<double>>(nb));
        for (int r = 0; r < t.rows(); ++r) {
            double v = t.val(r, L.response);
            if (is_add[r]) w.additional.push_back(v);
            else if (ia[r] >= 0) w.data[ia[r]][ib[r]].push_back(v);
        }
        w.note = L.note + tr("ui.formato_longo") + w.a_label + " (" + std::to_string(na) + ") x " + w.b_label + " (" + std::to_string(nb) +
                 tr("ui.niveis_tratamento_adicional") + w.add_label + "' (" + fmt_count((int)w.additional.size(), tr("ui.repeticao"), tr("ui.repeticoes_3")) +
                 tr("ui.resposta_em_2") + t.name(L.response) + "'.\n"; w.response = t.name(L.response);
    }
    return w;
}

// Joint analysis: data[local][trat][bloco ou rep] from the long format Local, Trat, [Bloco], Valor
struct JointLayout {
    std::string response;       // name of the response column (long format)
    std::vector<std::vector<std::vector<double>>> data;
    std::vector<std::string> loc_names, trt_names;
    std::string loc_label = tr("ui.locais"), trt_label = tr("ui.tratamentos_2"), note, error;
};

JointLayout build_joint(const InputTable& t, bool by_block) {
    JointLayout w;
    if (t.rows() == 0) { w.error = tr("ui.nao_ha_dados_cole_ou_digite_os_valores_na"); return w; }
    if (!t.is_long()) {
        w.error = tr("ui.use_o_formato_longo_por_exemplo_local");
        return w;
    }
    std::vector<Role> need = { Role::Loc, Role::Trt };
    if (by_block) need.push_back(Role::Blk);
    LongLayout L = map_long_layout(t, need);
    if (!L.error.empty()) { w.error = L.error; return w; }
    int cl = L.col[Role::Loc], ct = L.col[Role::Trt];
    if (t.has_header) { w.loc_label = t.name(cl); w.trt_label = tr("ui.tratamentos_2"); }
    std::map<std::string, int> pl, pt, pk;
    std::vector<std::string> blk;
    struct Obs { int l, i, k; double v; };
    std::vector<Obs> obs;
    for (int r = 0; r < t.rows(); ++r) {
        std::string sl = t.cell(r, cl), st = t.cell(r, ct);
        double v = t.val(r, L.response);
        if (sl.empty() && st.empty()) continue;
        if (!pl.count(sl)) { pl[sl] = (int)w.loc_names.size(); w.loc_names.push_back(sl); }
        if (!pt.count(st)) { pt[st] = (int)w.trt_names.size(); w.trt_names.push_back(st); }
        int k = 0;
        if (by_block) {
            std::string sk = t.cell(r, L.col[Role::Blk]);
            if (!pk.count(sk)) { pk[sk] = (int)blk.size(); blk.push_back(sk); }
            k = pk[sk];
        }
        obs.push_back({ pl[sl], pt[st], k, v });
    }
    int nl = (int)w.loc_names.size(), nt = (int)w.trt_names.size();
    if (by_block) {
        int nk = (int)blk.size();
        w.data.assign(nl, std::vector<std::vector<double>>(nt, std::vector<double>(nk, kNaN)));
        std::vector<std::vector<std::vector<int>>> seen(nl, std::vector<std::vector<int>>(nt, std::vector<int>(nk, 0)));
        for (const auto& o : obs) {
            if (seen[o.l][o.i][o.k]++) {
                w.error = tr("ui.ha_mais_de_uma_observacao_para_o") + w.trt_names[o.i] + tr("ui.no_bloco") + blk[o.k] +
                          tr("ui.de_2") + w.loc_names[o.l] + "'.";
                return w;
            }
            w.data[o.l][o.i][o.k] = o.v;
        }
        for (int l = 0; l < nl; ++l)
            for (int i = 0; i < nt; ++i)
                for (int k = 0; k < nk; ++k)
                    if (!seen[l][i][k]) {
                        w.error = tr("ui.falta_o_tratamento") + w.trt_names[i] + tr("ui.no_bloco") + blk[k] + tr("ui.de_2") + w.loc_names[l] +
                                  tr("ui.todos_os_locais_precisam_dos_mesmos");
                        return w;
                    }
        w.note = L.note + tr("ui.formato_longo") + std::to_string(nl) + tr("ui.locais_coluna") + w.loc_label + "') x " + std::to_string(nt) + tr("ui.tratamentos_3") +
                 t.name(ct) + "') x " + std::to_string(nk) + tr("ui.blocos_resposta_em") + t.name(L.response) + "'.\n"; w.response = t.name(L.response);
    } else {
        w.data.assign(nl, std::vector<std::vector<double>>(nt));
        for (const auto& o : obs) w.data[o.l][o.i].push_back(o.v);
        size_t r0 = w.data[0][0].size();
        for (int l = 0; l < nl; ++l)
            for (int i = 0; i < nt; ++i)
                if (w.data[l][i].size() != r0) {
                    w.error = tr("ui.o_tratamento") + w.trt_names[i] + tr("ui.em") + w.loc_names[l] + tr("ui.tem") + std::to_string(w.data[l][i].size()) +
                              tr("ui.repeticoes_a_analise_conjunta_precisa_do") + std::to_string(r0) + tr("ui.em_todos");
                    return w;
                }
        w.note = L.note + tr("ui.formato_longo") + std::to_string(nl) + tr("ui.locais_coluna") + w.loc_label + "') x " + std::to_string(nt) + tr("ui.tratamentos_3") +
                 t.name(ct) + "') x " + std::to_string(r0) + tr("ui.repeticoes_resposta_em") + t.name(L.response) + "'.\n"; w.response = t.name(L.response);
    }
    return w;
}

// Three crossed factors with replicates or blocks: data[a][b][c][r] (long format only)
struct FourWay {
    std::string response;       // name of the response column (long format)
    std::vector<std::vector<std::vector<std::vector<double>>>> data;
    std::vector<std::string> a_names, b_names, c_names;
    std::string a_label = tr("ui.fator_a"), b_label = tr("ui.fator_b_2"), c_label = tr("ui.fator_c");
    std::string note;
    std::string error;
};

FourWay build_triple(const InputTable& t, bool by_block) {
    FourWay w;
    if (t.rows() == 0) { w.error = tr("ui.nao_ha_dados_cole_ou_digite_os_valores_na"); return w; }
    if (!t.is_long()) {
        w.error = tr("ui.para_o_fatorial_triplo_use_o_formato");
        return w;
    }
    std::vector<Role> need = { Role::A, Role::B, Role::C };
    if (by_block) need.push_back(Role::Blk);
    LongLayout L = map_long_layout(t, need);
    if (!L.error.empty()) { w.error = L.error; return w; }
    Factor fa = make_factor(t, L.col[Role::A]);
    Factor fb = make_factor(t, L.col[Role::B]);
    Factor fc = make_factor(t, L.col[Role::C]);
    w.a_names = fa.levels; w.b_names = fb.levels; w.c_names = fc.levels;
    if (t.has_header) {
        w.a_label = t.name(L.col[Role::A]);
        w.b_label = t.name(L.col[Role::B]);
        w.c_label = t.name(L.col[Role::C]);
    }
    int na = (int)fa.levels.size(), nb = (int)fb.levels.size(), nc = (int)fc.levels.size();
    auto combo = [&](int i, int j, int k) { return fa.levels[i] + " x " + fb.levels[j] + " x " + fc.levels[k]; };
    if (by_block) {
        Factor fk = make_factor(t, L.col[Role::Blk]);
        int nk = (int)fk.levels.size();
        w.data.assign(na, std::vector<std::vector<std::vector<double>>>(nb, std::vector<std::vector<double>>(nc, std::vector<double>(nk, kNaN))));
        std::vector<char> seen(na * nb * nc * std::max(nk, 1), 0);
        for (int r = 0; r < t.rows(); ++r) {
            if (fa.idx[r] < 0 || fb.idx[r] < 0 || fc.idx[r] < 0 || fk.idx[r] < 0) continue;
            size_t key = ((size_t)(fa.idx[r] * nb + fb.idx[r]) * nc + fc.idx[r]) * nk + fk.idx[r];
            if (seen[key]) {
                w.error = tr("ui.ha_mais_de_uma_observacao_para") + combo(fa.idx[r], fb.idx[r], fc.idx[r]) + tr("ui.no_bloco_2") + fk.levels[fk.idx[r]] + "'.";
                return w;
            }
            seen[key] = 1;
            w.data[fa.idx[r]][fb.idx[r]][fc.idx[r]][fk.idx[r]] = t.val(r, L.response);
        }
        for (int i = 0; i < na; ++i)
            for (int j = 0; j < nb; ++j)
                for (int k = 0; k < nc; ++k)
                    for (int l = 0; l < nk; ++l)
                        if (std::isnan(w.data[i][j][k][l])) {
                            w.error = tr("ui.falta_o_valor_de") + combo(i, j, k) + tr("ui.no_bloco_2") + fk.levels[l] + tr("ui.o_fatorial_triplo_precisa_estar_completo");
                            return w;
                        }
        w.note = L.note + tr("ui.formato_longo") + w.a_label + " (" + std::to_string(na) + ") x " + w.b_label + " (" + std::to_string(nb) +
                 ") x " + w.c_label + " (" + std::to_string(nc) + tr("ui.niveis_blocos_em") + t.name(L.col[Role::Blk]) + "' (" +
                 std::to_string(nk) + tr("ui.resposta_em_2") + t.name(L.response) + "'.\n"; w.response = t.name(L.response);
    } else {
        w.data.assign(na, std::vector<std::vector<std::vector<double>>>(nb, std::vector<std::vector<double>>(nc)));
        int missing = 0;
        for (int r = 0; r < t.rows(); ++r) {
            if (fa.idx[r] < 0 || fb.idx[r] < 0 || fc.idx[r] < 0) continue;
            double v = t.val(r, L.response);
            if (std::isnan(v)) { ++missing; continue; }
            w.data[fa.idx[r]][fb.idx[r]][fc.idx[r]].push_back(v);
        }
        size_t reps = w.data[0][0][0].size();
        for (int i = 0; i < na; ++i)
            for (int j = 0; j < nb; ++j)
                for (int k = 0; k < nc; ++k)
                    if (w.data[i][j][k].size() != reps) {
                        w.error = tr("ui.o_fatorial_triplo_esta_desbalanceado") + combo(i, j, k) + tr("ui.tem_2") + std::to_string(w.data[i][j][k].size()) +
                                  tr("ui.repeticoes_e") + combo(0, 0, 0) + tr("ui.tem_2") + std::to_string(reps) +
                                  tr("ui.no_fatorial_triplo_todas_as_combinacoes");
                        return w;
                    }
        w.note = L.note + tr("ui.formato_longo") + w.a_label + " (" + std::to_string(na) + ") x " + w.b_label + " (" + std::to_string(nb) +
                 ") x " + w.c_label + " (" + std::to_string(nc) + tr("ui.niveis") + fmt_count((int)reps, tr("ui.repeticao"), tr("ui.repeticoes_3")) +
                 tr("ui.resposta_em_3") + t.name(L.response) + "'.\n"; w.response = t.name(L.response);
        if (missing > 0) w.note += fmt_count(missing, tr("ui.valor_ausente_ignorado"), tr("ui.valores_ausentes_ignorados")) + ".\n";
    }
    return w;
}

// Numeric variables (excluding design factors) with listwise deletion
struct NumericBlock {
    std::vector<std::vector<double>> rows;   // complete rows only
    std::vector<std::string> names;
    std::vector<int> cols;
    int dropped = 0;
};

NumericBlock numeric_block(const InputTable& t) {
    NumericBlock nb;
    nb.cols = t.response_cols();
    for (int c : nb.cols) nb.names.push_back(t.name(c));
    for (int r = 0; r < t.rows(); ++r) {
        std::vector<double> row;
        bool ok = true;
        for (int c : nb.cols) {
            double v = t.val(r, c);
            if (std::isnan(v)) { ok = false; break; }
            row.push_back(v);
        }
        if (ok) nb.rows.push_back(row); else ++nb.dropped;
    }
    return nb;
}

std::vector<double> column_values(const InputTable& t, int c, int* missing) {
    std::vector<double> v;
    for (int r = 0; r < t.rows(); ++r) {
        double x = t.val(r, c);
        if (std::isnan(x)) { if (missing) ++*missing; continue; }
        v.push_back(x);
    }
    return v;
}

std::string format_value(double v) {
    if (std::isnan(v)) return "NA";
    std::ostringstream oss;
    oss << std::setprecision(10) << v;
    return oss.str();
}

std::string data_section(const std::string& note) {
    if (note.empty()) return "";
    return tr("ui.leitura_dos_dados") + note + "\n";
}

const core::AnovaRow* find_interaction_row(const core::AnovaResult& res) {
    for (const auto& row : res.table) {
        if (row.has_f && row.kind == core::RowKind::Interaction) return &row;
    }
    return nullptr;
}

std::string run_means_on(core::MeanTestType mt, const core::AnovaResult& base,
                         const std::vector<core::TreatmentMean>& means,
                         double ms, int df, double alpha, const std::string& title) {
    if (means.size() < 2 || df <= 0 || ms <= 0.0) return "";
    core::AnovaResult tmp = base;
    tmp.treatment_means = means;
    tmp.ms_error = ms;
    tmp.df_error = df;
    auto r = core::MeanTestEngine::run_test(mt, tmp, alpha);
    record_means(title, r);
    std::string bar(64, '-');
    return "\n" + bar + "\n" + title + "\n" + bar + "\n" + r.formatted_output;
}

// Numeric value of every treatment label ("0", "50", "1,5"); empty when any label is not a number
std::vector<double> numeric_levels(const std::vector<core::TreatmentMean>& means) {
    std::vector<double> v;
    for (const auto& m : means) {
        bool ok = false;
        double x = data::FileIO::parse_number(m.label, &ok);
        if (!ok || std::isnan(x)) return {};
        v.push_back(x);
    }
    return v;
}

// Regression on the levels of one quantitative factor; empty text when not applicable
std::string regression_on_levels(const std::vector<core::TreatmentMean>& means, double ms, int df,
                                 double alpha, const std::string& title,
                                 core::TreatmentRegressionResult* out = nullptr) {
    std::vector<double> lv = numeric_levels(means);
    if (lv.size() < 3) return "";
    std::vector<double> m;
    std::vector<int> n;
    for (const auto& t : means) { m.push_back(t.mean); n.push_back(t.n); }
    auto r = core::RegressionEngine::treatment_regression(lv, m, n, ms, df, title, alpha);
    if (!r.ok) return tr("ui.regressao_nos_niveis_de") + title + tr("ui.nao_calculada") + r.error_message + "\n";
    if (out) *out = r;
    return "\n" + r.formatted_report;
}

// Transformation of the response used by the Box-Cox search (applied to every non-missing value)
using ValueMap = std::function<double(double)>;
inline void map_values(double& v, const ValueMap& f) { if (!std::isnan(v)) v = f(v); }
template <class T> void map_values(std::vector<T>& v, const ValueMap& f) { for (auto& x : v) map_values(x, f); }

// Box-Cox section of the ANOVA report; runner reruns the same design on a transformed response
std::string box_cox_section(const core::AnovaResult& res, const std::function<core::AnovaResult(const ValueMap&)>& runner) {
    std::vector<double> y;
    for (size_t i = 0; i < res.residuals.size() && i < res.fitted.size(); ++i) y.push_back(res.fitted[i] + res.residuals[i]);
    std::string bar(89, '-');
    std::string head = bar + tr("ui.transformacao_de_box_cox_sugestao") + bar + "\n";
    for (double v : y) if (!(v > 0.0)) return head + tr("ui.nao_calculada_a_box_cox_exige_todos_os");
    auto sse = [&](double l) {
        ValueMap f = l == 0.0 ? ValueMap([](double v) { return std::log(v); }) : ValueMap([l](double v) { return std::pow(v, l); });
        core::AnovaResult r = runner(f);
        return r.error_message.empty() ? r.ms_error * r.df_error : std::numeric_limits<double>::quiet_NaN();
    };
    auto bc = core::AnovaEngine::box_cox(y, sse);
    if (!bc.ok) return head + tr("ui.nao_calculada_2") + bc.error + ".\n\n";
    std::ostringstream o;
    o << head << std::fixed << std::setprecision(3);
    o << tr("ui.lambda_estimado") << bc.lambda << tr("ui.ic_95") << (bc.ci_low_open ? "<= " : "") << bc.ci_low << " ; "
      << (bc.ci_high_open ? ">= " : "") << bc.ci_high << "]\n";
    if (!bc.transform_needed) {
        o << tr("ui.o_ic_contem_lambda_1_os_dados_nao");
        return o.str();
    }
    o << tr("ui.o_ic_nao_contem_lambda_1_uma");
    o << tr("ui.transformacao_sugerida_lambda") << std::setprecision(1) << bc.suggested << "): " << bc.suggested_name;
    if (!bc.suggested_in_ci) o << tr("ui.nenhum_lambda_usual_cai_no_ic_esta_e_a");
    o << "\n";
    // Assumptions after the suggested transformation
    double l = bc.suggested;
    ValueMap f = l == 0.0 ? ValueMap([](double v) { return std::log(v); }) : ValueMap([l](double v) { return std::pow(v, l); });
    core::AnovaResult r2 = runner(f);
    if (r2.error_message.empty()) {
        auto sw0 = core::NormalityEngine::run_shapiro_wilk(res.residuals);
        auto sw1 = core::NormalityEngine::run_shapiro_wilk(r2.residuals);
        auto lv0 = core::AnovaEngine::levene_test(res.treatment_groups);
        auto lv1 = core::AnovaEngine::levene_test(r2.treatment_groups);
        auto pf = [](double p) { std::ostringstream q; if (p < 0.0001) q << "<0.0001"; else q << std::fixed << std::setprecision(4) << p; return q.str(); };
        o << tr("ui.dados_originais_transformados");
        o << tr("ui.shapiro_wilk_p") << std::left << std::setw(19) << pf(sw0.p_value) << pf(sw1.p_value) << "\n";
        if (lv0.ok && lv1.ok) o << tr("ui.levene_p") << std::setw(19) << pf(lv0.p) << pf(lv1.p) << "\n";
        o << std::right;
    }
    std::string where;
    if (l == 0.5) where = tr("ui.raiz_quadrada_sqrt_x_2");
    else if (l == 0.0) where = tr("ui.logaritmo_log10_x_2");
    else if (l == -1.0) where = tr("ui.inversa_1_x_2");
    else if (l == 2.0) where = tr("ui.quadrado_x_2_2");
    else if (l == -0.5) where = tr("ui.inversa_da_raiz_1_sqrt_x_2");
    if (!where.empty()) o << tr("ui.para_aplicar_secao_dados_transformacao") << where << tr("ui.aplicar_e_rode_a_anova_de_novo");
    o << tr("ui.ao_publicar_apresente_as_medias_na_escala");
    return o.str();
}

// Mean comparisons, unfolding and regression for the triple factorial
std::string triple_followup(core::MeanTestType mt, const core::AnovaResult& res, double alpha, bool want_reg,
                            core::TreatmentRegressionResult* chart) {
    int lv[3] = { res.levels_a, res.levels_b, res.levels_c };
    if (lv[0] < 2 || lv[1] < 2 || lv[2] < 2 || (int)res.treatment_means.size() != lv[0] * lv[1] * lv[2]) return "";
    const std::vector<std::string>* names[3] = { &res.names_a, &res.names_b, &res.names_c };
    const std::vector<core::TreatmentMean>* main[3] = { &res.factor_a_means, &res.factor_b_means, &res.factor_c_means };
    int r = res.treatment_means[0].n;
    auto pfmt = [](double p) {
        if (p < 0.0001) return std::string("< 0.0001");
        std::ostringstream o;
        o << std::fixed << std::setprecision(4) << p;
        return o.str();
    };

    // Factor names and p-values from the table: A, B, C, AB, AC, BC, ABC
    std::vector<const core::AnovaRow*> rows;
    for (const auto& row : res.table) if (row.has_f && row.kind != core::RowKind::Block) rows.push_back(&row);
    if (rows.size() != 7) return "";
    std::string fn[3] = { rows[0]->source, rows[1]->source, rows[2]->source };
    auto sig = [&](int idx) { return rows[idx]->p_value < alpha; };
    // pair (x, y) -> row index of the double interaction
    auto pair_row = [](int x, int y) { int lo = std::min(x, y), hi = std::max(x, y); return lo == 0 ? (hi == 1 ? 3 : 4) : 5; };
    bool s3 = sig(6);
    auto involved = [&](int x) {
        if (s3) return true;
        for (int y = 0; y < 3; ++y) if (y != x && sig(pair_row(x, y))) return true;
        return false;
    };
    auto cell = [&](int i, int j, int k) { return res.treatment_means[(i * lv[1] + j) * lv[2] + k].mean; };
    // Means of factor x with the others fixed (level >= 0) or averaged (-1)
    auto slice = [&](int x, int fix[3]) {
        std::vector<core::TreatmentMean> out;
        int n_avg = 1;
        for (int f = 0; f < 3; ++f) if (f != x && fix[f] < 0) n_avg *= lv[f];
        for (int l = 0; l < lv[x]; ++l) {
            double sum = 0.0;
            int cnt = 0;
            int idx[3];
            for (int i = 0; i < lv[0]; ++i)
                for (int j = 0; j < lv[1]; ++j)
                    for (int k = 0; k < lv[2]; ++k) {
                        idx[0] = i; idx[1] = j; idx[2] = k;
                        if (idx[x] != l) continue;
                        bool ok = true;
                        for (int f = 0; f < 3; ++f) if (f != x && fix[f] >= 0 && idx[f] != fix[f]) ok = false;
                        if (!ok) continue;
                        sum += cell(i, j, k);
                        ++cnt;
                    }
            core::TreatmentMean m;
            m.id = l + 1;
            m.label = (*names[x])[l];
            m.mean = cnt > 0 ? sum / cnt : 0.0;
            m.n = r * n_avg;
            m.sum = m.mean * m.n;
            m.std_dev = 0.0;
            m.std_error = std::sqrt(res.ms_error / m.n);
            out.push_back(m);
        }
        return out;
    };
    auto fixed_text = [&](int fix[3], int x) {
        std::string t;
        for (int f = 0; f < 3; ++f) {
            if (f == x || fix[f] < 0) continue;
            if (!t.empty()) t += tr("ui.e");
            t += fn[f] + " = " + (*names[f])[fix[f]];
        }
        return t;
    };

    std::string out = tr("ui.comparacao_de_medias_dos_fatores");
    if (s3) out += tr("ui.a_interacao_tripla_foi_significativa_p") + pfmt(rows[6]->p_value) +
                   tr("ui.interprete_os_fatores_dentro_de_cada");
    for (int x = 0; x < 3; ++x)
        out += run_means_on(mt, res, *main[x], res.ms_error, res.df_error, alpha,
                            tr("ui.medias_de") + fn[x] + (involved(x) ? tr("ui.fator_envolvido_em_interacao") : ""));

    std::string unf;
    if (s3) {
        unf += tr("ui.desdobramento_da_interacao_tripla") + rows[6]->source + "\n";
        for (int x = 0; x < 3; ++x) {
            int y = (x + 1) % 3, z = (x + 2) % 3;
            for (int ly = 0; ly < lv[y]; ++ly)
                for (int lz = 0; lz < lv[z]; ++lz) {
                    int fix[3] = { -1, -1, -1 };
                    fix[y] = ly; fix[z] = lz;
                    unf += run_means_on(mt, res, slice(x, fix), res.ms_error, res.df_error, alpha,
                                        fn[x] + tr("ui.dentro_de") + fixed_text(fix, x));
                }
        }
    } else {
        for (int x = 0; x < 3; ++x)
            for (int y = x + 1; y < 3; ++y) {
                int pr = pair_row(x, y);
                if (!sig(pr)) continue;
                int z = 3 - x - y;
                unf += tr("ui.desdobramento_da_interacao") + rows[pr]->source + " (p = " + pfmt(rows[pr]->p_value) +
                       tr("ui.medias_sobre_os_niveis_de") + fn[z] + ")\n";
                for (int pass = 0; pass < 2; ++pass) {
                    int u = pass == 0 ? x : y, v = pass == 0 ? y : x;
                    for (int lvv = 0; lvv < lv[v]; ++lvv) {
                        int fix[3] = { -1, -1, -1 };
                        fix[v] = lvv;
                        unf += run_means_on(mt, res, slice(u, fix), res.ms_error, res.df_error, alpha,
                                            fn[u] + tr("ui.dentro_de") + fixed_text(fix, u));
                    }
                }
            }
    }
    out += unf;

    if (want_reg) {
        std::string rs;
        for (int x = 0; x < 3; ++x) {
            if (numeric_levels(*main[x]).size() < 3) continue;
            if (!involved(x)) {
                rs += regression_on_levels(*main[x], res.ms_error, res.df_error, alpha, fn[x], chart && !chart->ok ? chart : nullptr);
            } else if (s3) {
                int y = (x + 1) % 3, z = (x + 2) % 3;
                for (int ly = 0; ly < lv[y]; ++ly)
                    for (int lz = 0; lz < lv[z]; ++lz) {
                        int fix[3] = { -1, -1, -1 };
                        fix[y] = ly; fix[z] = lz;
                        rs += regression_on_levels(slice(x, fix), res.ms_error, res.df_error, alpha, fn[x] + tr("ui.dentro_de") + fixed_text(fix, x));
                    }
            } else {
                for (int y = 0; y < 3; ++y) {
                    if (y == x || !sig(pair_row(x, y))) continue;
                    for (int ly = 0; ly < lv[y]; ++ly) {
                        int fix[3] = { -1, -1, -1 };
                        fix[y] = ly;
                        rs += regression_on_levels(slice(x, fix), res.ms_error, res.df_error, alpha, fn[x] + tr("ui.dentro_de") + fixed_text(fix, x));
                    }
                }
            }
        }
        if (!rs.empty()) out += tr("ui.regressao_nos_fatores_quantitativos") + rs;
    }
    return out;
}

// The combo boxes list the tests in this order: Tukey, Scott-Knott, Duncan, Dunnett, SNK, t,
// Bonferroni, Scheffe, Games-Howell, Waller-Duncan
core::MeanTestType mean_test_from_combo(int idx) {
    switch (idx) {
        case 1: return core::MeanTestType::ScottKnott;
        case 2: return core::MeanTestType::Duncan;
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

using core::layout::Design;
using core::layout::FieldLayout;

const std::string& layout_design_name(Design d) {
    switch (d) {
        case Design::DIC: return tr("ui.delineamento_inteiramente_casualizado_dic");
        case Design::DBC: return tr("ui.delineamento_em_blocos_casualizados_dbc");
        case Design::DQL: return tr("ui.delineamento_em_quadrado_latino_dql");
        case Design::FactorialDIC: return tr("ui.fatorial_a_x_b_inteiramente_casualizado");
        case Design::FactorialDBC: return tr("ui.fatorial_a_x_b_em_blocos_casualizados");
        default: return tr("ui.parcelas_subdivididas_em_blocos");
    }
}

// Text drawing of the field: one box per plot (number on the first line, treatment below)
std::string draw_croqui(const FieldLayout& L) {
    bool split = L.design == Design::SplitPlot;
    int b = split ? (int)L.fb.levels.size() : 0;
    int lines = split ? 1 + b : 2;
    std::vector<std::vector<std::vector<std::string>>> cell(L.rows, std::vector<std::vector<std::string>>(L.cols));
    for (const auto& p : L.plots) {
        auto& c = cell[p.row][p.col];
        if (split) {
            if (c.empty()) c.push_back(p.number.substr(0, p.number.find('.')) + "  " + L.fa.levels[p.a]);
            c.push_back(" ." + p.number.substr(p.number.find('.') + 1) + " " + L.fb.levels[p.b]);
        } else {
            c.push_back(p.number);
            c.push_back(core::layout::treatment_label(L, p));
        }
    }
    size_t w = 6;
    for (const auto& row : cell) for (const auto& c : row) for (const auto& t : c) w = std::max(w, i18n::text_width(t));
    w += 2;
    if (L.design == Design::DQL) w = std::max(w, i18n::text_width(tr("ui.coluna_2") + std::to_string(L.cols)) - 1);
    auto fit = [](std::string s, size_t n) { return s + std::string(n - std::min(n, i18n::text_width(s)), ' '); };
    bool row_labels = L.design != Design::DIC && L.design != Design::FactorialDIC;
    std::string side = L.design == Design::DQL ? tr("ui.linha_2") : tr("ui.bloco_2");
    size_t lab_w = row_labels ? i18n::text_width(side) + 4 : 2;
    std::string sep = std::string(lab_w, ' ') + "+";
    for (int j = 0; j < L.cols; ++j) sep += std::string(w, '-') + "+";
    std::ostringstream o;
    if (L.design == Design::DQL) {
        o << std::string(lab_w, ' ');
        for (int j = 0; j < L.cols; ++j) o << fit(tr("ui.coluna_2") + std::to_string(j + 1), w + 1);
        o << "\n";
    }
    o << sep << "\n";
    for (int i = 0; i < L.rows; ++i) {
        for (int k = 0; k < lines; ++k) {
            std::string lab = (row_labels && k == 0) ? side + std::to_string(i + 1) : "";
            o << fit(lab, lab_w) << "|";
            for (int j = 0; j < L.cols; ++j) {
                std::string t = k < (int)cell[i][j].size() ? " " + cell[i][j][k] : "";
                o << fit(t, w) << "|";
            }
            o << "\n";
        }
        o << sep << "\n";
    }
    return o.str();
}

std::string r_seed_text(uint32_t seed) {
    long long s = seed > 2147483647u ? (long long)seed - 4294967296LL : (long long)seed;
    return std::to_string(s);
}

std::string trim_copy(const std::string& x) {
    size_t i = x.find_first_not_of(" \t\r\n");
    if (i == std::string::npos) return "";
    size_t j = x.find_last_not_of(" \t\r\n");
    return x.substr(i, j - i + 1);
}
std::string lower_copy(std::string s) { for (auto& c : s) c = (char)std::tolower((unsigned char)c); return s; }

// One line of the contrasts box -> (name, coefficients) or an error message
bool parse_contrast_line(const std::string& raw, const std::vector<core::TreatmentMean>& tm,
                         std::string& name, std::vector<double>& coef, std::string& err) {
    std::string line = trim_copy(raw);
    int t = (int)tm.size();
    std::string body = line;
    name.clear();
    size_t colon = line.find(':');
    if (colon != std::string::npos) { name = trim_copy(line.substr(0, colon)); body = trim_copy(line.substr(colon + 1)); }
    if (name.empty()) name = body;
    // Group syntax: "T1 T2 vs T3" / "T1, T2 x T3"
    std::string lb = lower_copy(body);
    size_t sep = std::string::npos, sep_len = 0;
    for (const char* s : { " vs. ", " vs ", " versus ", " x ", " contra " }) {
        size_t pos = lb.find(s);
        if (pos != std::string::npos) { sep = pos; sep_len = std::strlen(s); break; }
    }
    if (sep != std::string::npos) {
        auto find_trt = [&](const std::string& item) -> int {
            std::string it = lower_copy(trim_copy(item));
            for (int i = 0; i < t; ++i) if (lower_copy(trim_copy(tm[i].label)) == it) return i;
            bool digits = !it.empty() && std::all_of(it.begin(), it.end(), [](char c) { return c >= '0' && c <= '9'; });
            if (digits) { int k = std::stoi(it); if (k >= 1 && k <= t) return k - 1; }
            return -1;
        };
        auto parse_group = [&](const std::string& g, std::vector<int>& idx) -> bool {
            std::string s = trim_copy(g);
            int whole = find_trt(s);
            if (whole >= 0) { idx.push_back(whole); return true; }
            bool commas = s.find(',') != std::string::npos || s.find(';') != std::string::npos;
            std::string cur;
            auto flush = [&]() {
                std::string x = trim_copy(cur);
                cur.clear();
                if (x.empty()) return true;
                int k = find_trt(x);
                if (k < 0) { err = tr("ui.tratamento") + x + tr("ui.nao_encontrado"); return false; }
                idx.push_back(k);
                return true;
            };
            for (char c : s) {
                if (c == ',' || c == ';' || (!commas && (c == ' ' || c == '\t'))) { if (!flush()) return false; }
                else cur += c;
            }
            return flush();
        };
        std::vector<int> g1, g2;
        if (!parse_group(body.substr(0, sep), g1) || !parse_group(body.substr(sep + sep_len), g2)) return false;
        if (g1.empty() || g2.empty()) { err = tr("ui.cada_lado_do_vs_precisa_de_pelo_menos_um"); return false; }
        for (int a : g1) for (int b : g2) if (a == b) { err = tr("ui.o_tratamento_2") + tm[a].label + tr("ui.aparece_nos_dois_lados"); return false; }
        coef.assign(t, 0.0);
        int n1 = (int)g1.size(), n2 = (int)g2.size();
        int g = 1;
        for (int d = std::min(n1, n2); d >= 1; --d) if (n1 % d == 0 && n2 % d == 0) { g = d; break; }
        for (int a : g1) coef[a] += n2 / g;
        for (int b : g2) coef[b] -= n1 / g;
        return true;
    }
    // Coefficient syntax: "3 -1 -1 -1" (also 1/2)
    coef.clear();
    std::string cur;
    auto flush = [&]() -> bool {
        std::string x = trim_copy(cur);
        cur.clear();
        if (x.empty()) return true;
        try {
            size_t slash = x.find('/');
            double v = slash == std::string::npos ? std::stod(x) : std::stod(x.substr(0, slash)) / std::stod(x.substr(slash + 1));
            coef.push_back(v);
            return true;
        } catch (...) { err = tr("ui.nao_entendi") + x + tr("ui.use_t1_vs_t2_t3_ou_coeficientes_como_3_1"); return false; }
    };
    for (char c : body) {
        if (c == ' ' || c == '\t' || c == ';' || c == ',') { if (!flush()) return false; }
        else cur += c;
    }
    return flush();
}
static std::string demo_table(int demo_index) {
    if (demo_index == 9 || demo_index == 10) {
        // 5 hibridos de milho em 4 blocos; covariavel = estande inicial (plantas por parcela, contado antes dos tratamentos agirem)
        static const int x[20] = { 46, 54, 55, 52, 44, 44, 44, 53, 46, 52, 51, 55, 44, 56, 54, 48, 44, 55, 45, 51 };
        static const int y[20] = { 7778, 9117, 8721, 8196, 8564, 8269, 8634, 9258, 7712, 8221, 8568, 8316, 8987, 9899, 9281, 9240, 7996, 8762, 7557, 8556 };
        const char* hib[5] = { "AG 8088", "DKB 390", "P 30F53", "BM 3066", "2B 688" };
        bool blocks = demo_index == 10;
        std::ostringstream oss;
        oss << tr("ui.demo_ancova_5_hibridos_de_milho") << (blocks ? tr("ui.em_4_blocos") : tr("ui.4_repeticoes")) << "\r\n"
            << tr("ui.covariavel_estande_inicial_plantas")
            << (blocks ? tr("ui.hibrido_bloco_estande_produtividade") : tr("ui.hibrido_estande_produtividade"));
        for (int i = 0; i < 20; ++i) {
            oss << hib[i / 4] << "\t";
            if (blocks) oss << (i % 4 + 1) << "\t";
            oss << x[i] << "\t" << y[i] << "\r\n";
        }
        return oss.str();
    }
    if (demo_index == 8) {
        // 5 cultivares de soja em 3 locais, blocos ao acaso com 4 blocos em cada local
        static const double v[60] = { 54.5, 56.7, 53.3, 54.5, 61.5, 56.5, 57.5, 56.4, 60.3, 59.7, 62.3, 58.1, 56.1, 56.2, 55.6, 56.2, 58.8, 55, 59.7, 58, 51.2, 50, 51.6, 49.5, 57.1, 54, 57.6, 56.8, 49.7, 48.1, 50.8, 51.2, 60.3, 57.4, 58.7, 56.9, 51.2, 48.3, 49.5, 51.2, 62.3, 57.2, 59.2, 61.4, 61.1, 61.4, 59.9, 59.7, 62.6, 62.4, 65.6, 62.7, 62.4, 58.6, 60.1, 57.9, 67, 64.3, 65.2, 64.8 };
        const char* loc[3] = { "Rio Verde", "Jatai", "Montividiu" };
        const char* cult[5] = { "BRS 7280", "M 8372", "TMG 2381", "NS 7901", "Olimpo" };
        std::ostringstream oss;
        oss << tr("ui.demo_analise_conjunta_5_cultivares_em_3")
            << tr("ui.produtividade_de_soja_sc_ha_mesmos")
            << tr("ui.local_cultivar_bloco_produtividade");
        int idx = 0;
        for (int l = 0; l < 3; ++l)
            for (int i = 0; i < 5; ++i)
                for (int k = 0; k < 4; ++k)
                    oss << loc[l] << "\t" << cult[i] << "\t" << (k + 1) << "\t" << format_value(v[idx++]) << "\r\n";
        return oss.str();
    }
    if (demo_index == 7) {
        // Altura de plantas (cm) em 3 adubacoes, medida nas mesmas parcelas aos 0, 15, 30, 45 e 60 dias; 4 blocos
        static const double v[60] = { 9.6, 9.7, 7.1, 12.2, 15.2, 13, 13.8, 17.9, 22.3, 17.4, 18.6, 24, 25.4, 23.2, 24.4, 27.7, 33.1, 28.8, 30.6, 32.1, 9.1, 10.1, 7.6, 10.5, 16.8, 18.1, 15.3, 20.5, 22.4, 23.4, 22.7, 27, 27.1, 28.7, 30.2, 34.3, 32.3, 33.2, 37.3, 40.5, 8.7, 9.4, 9.1, 11.6, 15.7, 18.9, 20.2, 20.2, 23.9, 28.7, 27.6, 26.9, 31, 35.6, 34, 35.1, 40, 39.7, 40.8, 42.5 };
        const std::string trt[3] = { tr("ui.controle"), tr("ui.organico"), tr("ui.mineral") };
        const char* dias[5] = { "0", "15", "30", "45", "60" };
        std::ostringstream oss;
        oss << tr("ui.demo_parcelas_subdivididas_no_tempo_em")
            << tr("ui.altura_de_plantas_cm_em_3_adubacoes")
            << tr("ui.adubacao_dias_bloco_altura");
        int idx = 0;
        for (int i = 0; i < 3; ++i)
            for (int j = 0; j < 5; ++j)
                for (int l = 0; l < 4; ++l)
                    oss << trt[i] << "\t" << dias[j] << "\t" << (l + 1) << "\t" << format_value(v[idx++]) << "\r\n";
        return oss.str();
    }
    if (demo_index == 6) {
        // Fonte de N (2) x Dose (3) + testemunha sem adubo, 4 blocos
        static const double v[24] = { 36.7, 37.3, 38.4, 35.9, 42.8, 41.1, 43.9, 43.6, 46.5, 45.0, 45.1, 45.1, 38.4, 40.0, 37.5, 39.2, 46.2, 46.1, 44.6, 48.2, 48.7, 48.6, 48.5, 48.4 };
        static const double ad[4] = { 25.6, 26.2, 27.9, 26.4 };
        const std::string fonte[2] = { tr("ui.ureia"), tr("ui.sulfato") };
        const char* dose[3] = { "50", "100", "150" };
        std::ostringstream oss;
        oss << tr("ui.demo_fatorial_2_x_3_tratamento_adicional")
            << tr("ui.fonte_de_n_ureia_sulfato_x_dose_50_100")
            << tr("ui.fonte_dose_bloco_valor");
        int idx = 0;
        for (int i = 0; i < 2; ++i)
            for (int j = 0; j < 3; ++j)
                for (int l = 0; l < 4; ++l)
                    oss << fonte[i] << "\t" << dose[j] << "\t" << (l + 1) << "\t" << format_value(v[idx++]) << "\r\n";
        for (int l = 0; l < 4; ++l) oss << tr("ui.testemunha_0") << (l + 1) << "\t" << format_value(ad[l]) << "\r\n";
        return oss.str();
    }
    if (demo_index == 5) {
        // Fatorial triplo em blocos: Adubo (2) x Dose (3, numerica) x Cultivar (2), 3 blocos
        static const double v[36] = {
            20.9, 23.1, 23.2, 23.0, 23.1, 23.7, 27.4, 28.8, 26.2, 27.3, 29.9, 29.2, 30.4, 30.7, 29.2, 30.3, 33.6, 30.5,
            24.3, 24.8, 25.4, 26.6, 27.0, 26.7, 32.2, 33.4, 33.3, 33.7, 32.7, 34.4, 34.7, 36.6, 35.0, 37.5, 37.6, 38.0 };
        const std::string adubo[2] = { tr("ui.sem"), tr("ui.com") };
        const char* dose[3] = { "0", "50", "100" };
        const char* cult[2] = { "C1", "C2" };
        std::ostringstream oss;
        oss << tr("ui.demo_fatorial_triplo_2_x_3_x_2_em_blocos")
            << tr("ui.adubo_organico_sem_com_x_dose_de_n_0_50")
            << tr("ui.adubo_dose_cultivar_bloco_valor");
        int idx = 0;
        for (int i = 0; i < 2; ++i)
            for (int j = 0; j < 3; ++j)
                for (int k = 0; k < 2; ++k)
                    for (int l = 0; l < 3; ++l)
                        oss << adubo[i] << "\t" << dose[j] << "\t" << cult[k] << "\t" << (l + 1) << "\t" << format_value(v[idx++]) << "\r\n";
        return oss.str();
    }
    auto demos = data::DemoDataRepo::get_all_demos();
    if (demo_index < 0 || demo_index >= (int)demos.size()) return "";
    const auto& d = demos[demo_index];

    std::ostringstream oss;
    oss << "# " << d.title << "\r\n# " << d.description << "\r\n";
    const auto& v = d.values;
    if (d.design_type == "DIC") {
        oss << tr("ui.trat_valor");
        for (int i = 0; i < d.k_treatments; ++i)
            for (int r = 0; r < d.r_replicates; ++r)
                oss << "T" << (i + 1) << "\t" << format_value(v[i * d.r_replicates + r]) << "\r\n";
    } else if (d.design_type == "DBC") {
        oss << tr("ui.trat_bloco_valor");
        for (int i = 0; i < d.k_treatments; ++i)
            for (int b = 0; b < d.b_blocks; ++b)
                oss << "T" << (i + 1) << "\t" << (b + 1) << "\t" << format_value(v[i * d.b_blocks + b]) << "\r\n";
    } else if (d.design_type == "DQL") {
        int t = d.k_treatments;
        oss << tr("ui.linha_coluna_trat_valor");
        for (int r = 0; r < t; ++r)
            for (int c = 0; c < t; ++c)
                oss << (r + 1) << "\t" << (c + 1) << "\tT" << ((r + c) % t + 1) << "\t" << format_value(v[r * t + c]) << "\r\n";
    } else if (d.design_type == "FATORIAL") {
        int a = d.levels_a, b = d.levels_b, r = d.r_replicates;
        oss << tr("ui.a_b_rep_valor_2");
        int idx = 0;
        for (int i = 0; i < a; ++i)
            for (int j = 0; j < b; ++j)
                for (int k = 0; k < r; ++k)
                    oss << "A" << (i + 1) << "\tB" << (j + 1) << "\t" << (k + 1) << "\t" << format_value(v[idx++]) << "\r\n";
    } else { // PARCELAS
        int a = d.levels_a, b = d.levels_b, r = d.b_blocks;
        oss << tr("ui.parcela_subparcela_bloco_valor_2");
        int idx = 0;
        for (int i = 0; i < a; ++i)
            for (int j = 0; j < b; ++j)
                for (int k = 0; k < r; ++k)
                    oss << "A" << (i + 1) << "\tB" << (j + 1) << "\t" << (k + 1) << "\t" << format_value(v[idx++]) << "\r\n";
    }
    return oss.str();
}

static bool read_xy(const InputTable& t, std::vector<double>& x, std::vector<double>& y,
                    std::string& note, std::string& xname, std::string& yname) {
    // Block/replicate/row/column codes are not variables; a Dose/Trat column can be X
    std::vector<int> num;
    for (int c = 0; c < t.cols(); ++c) {
        if (!t.numeric[c]) continue;
        Role r = t.role[c];
        if (r == Role::Blk || r == Role::Rep || r == Role::Row || r == Role::Col) continue;
        num.push_back(c);
    }
    x.clear(); y.clear();
    int dropped = 0;
    if (num.size() >= 2) {
        int cx = num[0], cy = num[1];
        xname = t.name(cx); yname = t.name(cy);
        for (int r = 0; r < t.rows(); ++r) {
            double vx = t.val(r, cx), vy = t.val(r, cy);
            if (std::isnan(vx) || std::isnan(vy)) { ++dropped; continue; }
            x.push_back(vx); y.push_back(vy);
        }
        note = "X = '" + xname + "', Y = '" + yname + "'.";
        if (num.size() > 2) note += tr("ui.outras_colunas_numericas_foram_ignoradas");
        note += "\n";
    } else if (num.size() == 1) {
        xname = tr("ui.ordem_2"); yname = t.name(num[0]);
        int i = 0;
        for (int r = 0; r < t.rows(); ++r) {
            ++i;
            double vy = t.val(r, num[0]);
            if (std::isnan(vy)) { ++dropped; continue; }
            x.push_back((double)i); y.push_back(vy);
        }
        note = tr("ui.apenas_uma_coluna_numerica_x_ordem_das");
    } else {
        return false;
    }
    if (dropped > 0) note += fmt_count(dropped, tr("ui.linha_com_valor_ausente_foi_ignorada"), tr("ui.linhas_com_valor_ausente_foram_ignoradas")) + ".\n";
    return true;
}

