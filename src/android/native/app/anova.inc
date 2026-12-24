// The ANOVA section of the Windows program (ui/main_window.cpp), returning an Output instead of filling the window.

void run_anova(const InputTable& t, const Options& opt, Output& out) {
    if (t.rows() == 0) {
        show_input_error(tr("ui.nao_ha_dados_para_analisar_cole_ou_digite"));
        return;
    }

    int design_idx = opt.integer("design", 0);
    double alpha = opt.alpha();
    core::MeanTestType mt = mean_test_from_combo(opt.integer("test", 0));
    const int f_trats = 0, f_reps = 0, f_blocks = 0;     // sizes always come from the table

    core::AnovaResult res;
    std::string note, response, joint_header, joint_tail, rm_section;
    std::function<core::AnovaResult(const ValueMap&)> runner;   // same design on a transformed response
    const ValueMap identity = [](double v) { return v; };

    if (design_idx >= 14) { // ANCOVA DIC (14) / DBC (15)
        bool blocks = design_idx == 15;
        if (!t.is_long()) {
            show_input_error(std::string(tr("ui.para_a_ancova_informe_as_colunas_trat")) + (blocks ? tr("ui.bloco_4") : "") +
                             tr("ui.covariavel_e_resposta_formato_longo_com"));
            return;
        }
        LongLayout L = blocks ? map_long_layout(t, { Role::Trt, Role::Blk }) : map_long_layout(t, { Role::Trt });
        if (!L.error.empty()) { show_input_error(L.error); return; }
        std::vector<int> nums;
        for (int c : t.response_cols()) {
            bool used = false;
            for (const auto& kv : L.col) if (kv.second == c) used = true;
            if (!used) nums.push_back(c);
        }
        if (nums.size() < 2) {
            show_input_error(tr("ui.a_ancova_precisa_de_duas_colunas"));
            return;
        }
        int cx = nums[0];
        for (int c : nums) {
            std::string nm = normalize_name(t.name(c));
            if (nm.rfind("cov", 0) == 0 || nm.find("estande") != std::string::npos || nm.find("inicial") != std::string::npos || nm.find("initial") != std::string::npos ||
                nm.find("densidad") != std::string::npos || (nm.find("stand") != std::string::npos && nm.find("standard") == std::string::npos) || nm == "x") { cx = c; break; }
        }
        int cy = -1;
        for (int c : nums) if (c != cx) { cy = c; break; }
        Factor ft = make_factor(t, L.col[Role::Trt]);
        Factor fb;
        if (blocks) fb = make_factor(t, L.col[Role::Blk]);
        std::vector<double> xv(t.rows()), yv(t.rows());
        for (int r = 0; r < t.rows(); ++r) { xv[r] = t.val(r, cx); yv[r] = t.val(r, cy); }
        auto R = core::ancova::run(ft.idx, blocks ? fb.idx : std::vector<int>{}, xv, yv, ft.levels,
                                   blocks ? fb.levels : std::vector<std::string>{}, t.name(cx), t.name(cy), alpha);
        if (!R.ok) { show_input_error(R.error); return; }
        std::string report = tr("ui.leitura_dos_dados_tratamentos_em") + t.name(L.col[Role::Trt]) + "'" +
                             (blocks ? tr("ui.blocos_em_2") + t.name(L.col[Role::Blk]) + "'" : std::string()) + tr("ui.covariavel") + t.name(cx) +
                             tr("ui.resposta") + t.name(cy) + "'.\n";
        if (nums.size() > 2) report += tr("ui.outras_colunas_numericas_ignoradas_a");
        report += "\n" + R.report;
        std::string es = core::es::effects_report(R.anova, alpha);
        if (!es.empty()) report += "\n" + es;
        out.report = report;
        out.anova = R.anova;
        out.fitted = R.fitted;
        out.residuals = R.residuals;
        for (auto& m : R.anova.treatment_means) out.adjusted.push_back(m);
        out.ancova = true;
        return;
    }

    if (design_idx == 0) { // DIC
        Groups g = build_groups(t, f_trats, f_reps);
        if (!g.error.empty()) { show_input_error(g.error); return; }
        if (g.data.size() < 2) { show_input_error(tr("ui.o_dic_precisa_de_pelo_menos_2_tratamentos")); return; }
        size_t n_total = 0;
        bool balanced = true;
        for (const auto& grp : g.data) { n_total += grp.size(); if (grp.size() != g.data[0].size()) balanced = false; }
        if (n_total <= g.data.size()) { show_input_error(tr("ui.sao_necessarias_repeticoes_o_numero_de")); return; }
        response = g.response;
        note = g.note + fmt_count((int)g.data.size(), "tratamento", tr("ui.tratamentos_4")) + ", " + std::to_string(n_total) + tr("ui.observacoes") +
               (balanced ? " (" + fmt_count((int)g.data[0].size(), tr("ui.repeticao"), tr("ui.repeticoes_3")) + tr("ui.cada") : tr("ui.numero_de_repeticoes_diferente_entre"));
        runner = [g](const ValueMap& f) { auto d = g.data; map_values(d, f); return core::AnovaEngine::run_crd(d, g.names); };
        res = runner(identity);
    } else if (design_idx == 1) { // DBC
        TwoWay w = build_two_way(t, f_trats, f_blocks > 0 ? f_blocks : f_reps);
        if (!w.error.empty()) { show_input_error(w.error); return; }
        if (w.data.size() < 2 || w.data[0].size() < 2) { show_input_error(tr("ui.o_dbc_precisa_de_pelo_menos_2_tratamentos")); return; }
        response = w.response;
        note = w.note + fmt_count((int)w.data.size(), "tratamento", tr("ui.tratamentos_4")) + tr("ui.em_2") + fmt_count((int)w.data[0].size(), tr("ui.bloco_5"), tr("ui.blocos_3")) + ".\n";
        runner = [w](const ValueMap& f) {
            auto d = w.data; map_values(d, f);
            return w.n_missing > 0 ? core::AnovaEngine::run_rcbd_missing(d, w.trt_names, w.blk_names)
                                   : core::AnovaEngine::run_rcbd(d, w.trt_names, w.blk_names);
        };
        res = runner(identity);
    } else if (design_idx == 2) { // DQL
        std::vector<std::vector<double>> dql;
        std::vector<std::vector<int>> latin;
        std::vector<std::string> trt_names;
        if (t.is_long()) {
            LongLayout L = map_long_layout(t, { Role::Row, Role::Col, Role::Trt });
            if (!L.error.empty()) { show_input_error(L.error); return; }
            Factor fr = make_factor(t, L.col[Role::Row]);
            Factor fc = make_factor(t, L.col[Role::Col]);
            Factor ft = make_factor(t, L.col[Role::Trt]);
            int n = (int)ft.levels.size();
            if (n < 3 || (int)fr.levels.size() != n || (int)fc.levels.size() != n) {
                show_input_error(tr("ui.no_quadrado_latino_o_numero_de_linhas") + std::to_string(fr.levels.size()) + tr("ui.linhas") + std::to_string(fc.levels.size()) +
                                 tr("ui.colunas") + std::to_string(n) + tr("ui.tratamentos_5"));
                return;
            }
            dql.assign(n, std::vector<double>(n, kNaN));
            latin.assign(n, std::vector<int>(n, -1));
            for (int r = 0; r < t.rows(); ++r) {
                if (fr.idx[r] < 0 || fc.idx[r] < 0 || ft.idx[r] < 0) continue;
                if (latin[fr.idx[r]][fc.idx[r]] >= 0) {
                    show_input_error(tr("ui.a_celula_linha") + fr.levels[fr.idx[r]] + tr("ui.coluna_3") + fc.levels[fc.idx[r]] + tr("ui.aparece_mais_de_uma_vez"));
                    return;
                }
                dql[fr.idx[r]][fc.idx[r]] = t.val(r, L.response);
                latin[fr.idx[r]][fc.idx[r]] = ft.idx[r];
            }
            for (int i = 0; i < n; ++i)
                for (int j = 0; j < n; ++j)
                    if (latin[i][j] < 0) {
                        show_input_error(tr("ui.falta_a_linha") + fr.levels[i] + tr("ui.coluna_3") + fc.levels[j] + tr("ui.na_tabela_mesmo_para_uma_parcela_perdida"));
                        return;
                    }
            trt_names = ft.levels;
            note = L.note + tr("ui.formato_longo_linhas_em") + t.name(L.col[Role::Row]) + tr("ui.colunas_em") + t.name(L.col[Role::Col]) +
                   tr("ui.tratamentos_em") + t.name(L.col[Role::Trt]) + tr("ui.quadrado") + std::to_string(n) + " x " + std::to_string(n) + ".\n";
        } else {
            std::vector<int> num = t.response_cols();
            std::vector<double> vals;
            if (num.size() == 1) for (int r = 0; r < t.rows(); ++r) vals.push_back(t.val(r, num[0]));
            else for (int r = 0; r < t.rows(); ++r) for (int c : num) vals.push_back(t.val(r, c));
            int n = (int)std::lround(std::sqrt((double)vals.size()));
            if (n < 3 || n * n != (int)vals.size()) {
                show_input_error(tr("ui.para_o_quadrado_latino_informe_as_colunas") + std::to_string(vals.size()) + tr("ui.valores_sem_a_identificacao_dos"));
                return;
            }
            dql.assign(n, std::vector<double>(n));
            latin.assign(n, std::vector<int>(n));
            for (int i = 0; i < n; ++i)
                for (int j = 0; j < n; ++j) { dql[i][j] = vals[i * n + j]; latin[i][j] = (i + j) % n; }
            note = tr("ui.atencao_os_dados_nao_identificam_os");
        }
        bool dql_missing = false;
        for (const auto& row : dql) for (double v : row) if (std::isnan(v)) dql_missing = true;
        runner = [dql, latin, trt_names, dql_missing](const ValueMap& f) {
            auto d = dql; map_values(d, f);
            return dql_missing ? core::AnovaEngine::run_latin_square_missing(d, latin, trt_names)
                               : core::AnovaEngine::run_latin_square(d, latin, trt_names);
        };
        res = runner(identity);
    } else if (design_idx >= 12) { // Analise conjunta DIC (12) / DBC (13)
        bool by_block = design_idx == 13;
        JointLayout w = build_joint(t, by_block);
        if (!w.error.empty()) { show_input_error(w.error); return; }
        auto ja = core::AnovaEngine::run_joint(w.data, by_block, w.loc_names, w.trt_names);
        if (!ja.error.empty()) { show_input_error(ja.error); return; }
        response = w.response;
        note = w.note;
        joint_header = ja.header_report;
        std::ostringstream o;
        o << tr("ui.locais_aleatorios_amostra_de_ambientes_f")
          << std::fixed << std::setprecision(4) << ja.f_trt_random << ", p = "
          << (ja.p_trt_random < 0.0001 ? std::string("< 0.0001") : format_value(ja.p_trt_random)) << ".\n"
          << tr("ui.o_quadro_acima_trata_os_locais_como_fixos");
        joint_tail = o.str();
        res = ja.joint;
    } else if (design_idx >= 10) { // Parcelas subdivididas no tempo DIC (10) / DBC (11)
        bool by_block = design_idx == 11;
        ThreeWay w = build_crossed(t, by_block, f_trats, f_blocks, f_reps, tr("ui.tratamento_2"), tr("ui.tempo"));
        if (!w.error.empty()) { show_input_error(w.error); return; }
        int a = (int)w.data.size(), b = (int)w.data[0].size(), r = (int)w.data[0][0].size();
        if (a < 2 || b < 2 || r < 2) {
            show_input_error(tr("ui.sao_necessarios_pelo_menos_2_tratamentos") + std::string(by_block ? tr("ui.blocos_4") : tr("ui.repeticoes_5")));
            return;
        }
        if (w.n_missing > 0) {
            show_input_error(tr("ui.ha") + fmt_count(w.n_missing, tr("ui.valor_faltando"), tr("ui.valores_faltando")) +
                             tr("ui.parcelas_subdivididas_no_tempo_exigem"));
            return;
        }
        response = w.response;
        note = w.note;
        res = core::AnovaEngine::run_split_plot_time(w.data, by_block, w.a_label, w.b_label, w.a_names, w.b_names);
        // Multivariate tests, polynomial contrasts in time and the profile chart
        auto rmr = core::rm::analyze(w.data, by_block, w.a_names, w.b_names, w.a_label, w.b_label, alpha);
        if (rmr.ok) {
            rm_section = rmr.report;
            ScatterSpec ps;
            const std::string& resp = w.response;
            ps.title = tr("ui.perfis_no_tempo") + (resp.empty() ? std::string(tr("ui.medias")) : resp) + tr("ui.por") + w.a_label;
            ps.x_label = w.b_label;
            ps.y_label = (resp.empty() ? std::string(tr("ui.default_ylabel")) : resp) + tr("ui.erro_padrao");
            ps.note = tr("ui.barras_erro_padrao_da_media_das") + std::string(by_block ? tr("ui.parcelas_blocos") : tr("ui.repeticoes_6")) + tr("ui.em_cada_tempo");
            std::vector<int> ord(rmr.t);
            for (int j = 0; j < rmr.t; ++j) ord[j] = j;
            std::sort(ord.begin(), ord.end(), [&](int u, int v) { return rmr.scores[u] < rmr.scores[v]; });
            for (int i = 0; i < rmr.a; ++i) {
                ScatterSpec::Series se;
                se.name = i < (int)w.a_names.size() ? w.a_names[i] : "T" + std::to_string(i + 1);
                for (int j : ord) { se.x.push_back(rmr.scores[j]); se.y.push_back(rmr.cell_mean[i][j]); se.err.push_back(rmr.cell_se[i][j]); }
                ps.series.push_back(se);
            }
            if (!rmr.numeric_times) for (int j : ord) ps.x_names.push_back(j < (int)w.b_names.size() ? w.b_names[j] : std::to_string(j + 1));
            out.profile = ps;
        }
    } else if (design_idx >= 8) { // Fatorial + adicional DIC (8) / DBC (9)
        AdditionalLayout w = build_additional(t, design_idx == 9);
        if (!w.error.empty()) { show_input_error(w.error); return; }
        response = w.response;
        note = w.note;
        bool blocks = design_idx == 9;
        runner = [w, blocks](const ValueMap& f) {
            auto d = w.data; auto ad = w.additional; map_values(d, f); map_values(ad, f);
            return core::AnovaEngine::run_factorial_2_additional(d, ad, blocks, w.a_label, w.b_label, w.a_names, w.b_names, w.add_label);
        };
        res = runner(identity);
    } else if (design_idx >= 6) { // Fatorial triplo DIC (6) / DBC (7)
        FourWay w = build_triple(t, design_idx == 7);
        if (!w.error.empty()) { show_input_error(w.error); return; }
        if (w.data.empty() || w.data[0].empty() || w.data[0][0].empty() || w.data[0][0][0].size() < 2) {
            show_input_error(tr("ui.o_fatorial_triplo_precisa_de_pelo_menos_2"));
            return;
        }
        response = w.response;
        note = w.note;
        bool blocks = design_idx == 7;
        runner = [w, blocks](const ValueMap& f) {
            auto d = w.data; map_values(d, f);
            return core::AnovaEngine::run_factorial_3(d, blocks, w.a_label, w.b_label, w.c_label, w.a_names, w.b_names, w.c_names);
        };
        res = runner(identity);
    } else { // Fatorial DIC (3), Fatorial DBC (4), Parcelas subdivididas (5)
        bool split = design_idx == 5;
        bool by_block = design_idx == 4 || split;
        ThreeWay w = build_crossed(t, by_block, f_trats, f_blocks, f_reps,
                                   split ? tr("ui.parcela_a") : tr("ui.fator_a"), split ? tr("ui.subparcela_b") : tr("ui.fator_b_2"));
        if (!w.error.empty()) { show_input_error(w.error); return; }
        int a = (int)w.data.size(), b = (int)w.data[0].size(), r = (int)w.data[0][0].size();
        if (a < 2 || b < 2 || r < 2) {
            show_input_error(tr("ui.sao_necessarios_pelo_menos_2_niveis_de"));
            return;
        }
        response = w.response;
        note = w.note;
        if (split && w.n_missing > 0) {
            show_input_error(tr("ui.ha") + fmt_count(w.n_missing, tr("ui.parcela_sem_valor"), tr("ui.parcelas_sem_valor")) +
                             tr("ui.a_estimacao_de_parcelas_perdidas_ainda"));
            return;
        }
        if (split) {
            res = core::AnovaEngine::run_split_plot(w.data, w.a_label, w.b_label, w.a_names, w.b_names);   // two error strata: no Box-Cox
        } else {
            runner = [w, by_block](const ValueMap& f) {
                auto d = w.data; map_values(d, f);
                return w.n_missing > 0 ? core::AnovaEngine::run_factorial_2_missing(d, by_block, w.a_label, w.b_label, w.a_names, w.b_names)
                                       : core::AnovaEngine::run_factorial_2(d, by_block, w.a_label, w.b_label, w.a_names, w.b_names);
            };
            res = runner(identity);
        }
    }

    if (!res.error_message.empty()) { show_input_error(res.error_message); return; }
    if (res.table.empty() || res.treatment_means.empty()) {
        show_input_error(tr("ui.nao_foi_possivel_calcular_a_anova_com"));
        return;
    }

    std::string report = data_section(note) + joint_header + core::AnovaEngine::format_datavance_report(res, rm_section) + joint_tail;
    out.response = response;
    if (runner) report += box_cox_section(res, runner);

    bool want_reg = opt.integer("reg", 1) != 0;
    core::TreatmentRegressionResult chart_reg;   // model shown in the regression chart

    if (design_idx <= 2) {
        if (want_reg) {
            std::string rs = regression_on_levels(res.treatment_means, res.ms_error, res.df_error, alpha, tr("ui.tratamentos_2"), &chart_reg);
            if (!rs.empty()) {
                report += "\n" + rs;
                if (res.n_missing > 0) report += tr("ui.com_parcelas_perdidas_a_regressao_usa_as");
                report += tr("ui.nota_com_tratamentos_quantitativos_doses");
            }
        }
        int control = 0;
        if (mt == core::MeanTestType::Dunnett) {      // name or number of the control
            std::string c = trim_copy(opt.text("control", "1"));
            control = -1;
            for (size_t i = 0; i < res.treatment_means.size(); ++i) if (res.treatment_means[i].label == c) control = (int)i;
            if (control < 0) control = opt.integer("control", 1) - 1;
        }
        if (control < 0 || control >= (int)res.treatment_means.size())
            show_input_error(tr("ui.o_tratamento_controle_deve_ser_um_numero") + std::to_string(res.treatment_means.size()) + ".");
        auto mean_test_res = core::MeanTestEngine::run_test(mt, res, alpha, control);
        record_means("", mean_test_res);
        report += "\n\n" + mean_test_res.formatted_output;
    } else if (design_idx == 6 || design_idx == 7) {
        report += triple_followup(mt, res, alpha, want_reg, &chart_reg);
    } else {
        bool split = design_idx == 5 || design_idx == 10 || design_idx == 11;
        bool joint = design_idx >= 12;   // A = Locais, compared with Blocos/Locais (DBC)
        double ms_a = split || joint ? res.ms_error_a : res.ms_error;
        // Levels of A within each level of B (split plot): combined error with Satterthwaite's df
        double ms_comb = res.ms_error;
        int df_comb = res.df_error;
        if (split && res.levels_b > 1) {
            double b = res.levels_b, num = res.ms_error_a + (b - 1.0) * res.ms_error;
            ms_comb = num / b;
            double den = res.ms_error_a * res.ms_error_a / std::max(1, res.df_error_a) +
                         std::pow((b - 1.0) * res.ms_error, 2) / std::max(1, res.df_error);
            df_comb = den > 0.0 ? std::max(1, (int)std::floor(num * num / den + 0.5)) : res.df_error;
        }
        int df_a = split || joint ? res.df_error_a : res.df_error;
        const core::AnovaRow* inter = find_interaction_row(res);
        bool inter_sig = inter && inter->p_value < alpha;

        report += tr("ui.comparacao_de_medias_dos_fatores");
        if (inter_sig) {
            std::ostringstream pq;
            if (inter->p_value < 0.0001) pq << "< 0.0001"; else pq << std::fixed << std::setprecision(4) << inter->p_value;
            report += tr("ui.a_interacao_foi_significativa_p") + std::string(inter->p_value < 0.0001 ? "" : "= ") + pq.str() + tr("ui.as_medias_dos_fatores_isolados_devem_ser");
        }
        // Factor names as shown in the ANOVA table
        std::string fa = tr("ui.fator_a"), fb = tr("ui.fator_b_2");
        int n_factor = 0;
        for (const auto& row : res.table) {
            if (!row.has_f || row.kind != core::RowKind::Factor) continue;
            if (n_factor == 0) fa = row.source; else if (n_factor == 1) fb = row.source;
            ++n_factor;
        }
        report += run_means_on(mt, res, res.factor_a_means, ms_a, df_a, alpha,
                               tr("ui.medias_de") + fa + (split ? tr("ui.testadas_com_o_erro_a") : ""));
        report += run_means_on(mt, res, res.factor_b_means, res.ms_error, res.df_error, alpha,
                               tr("ui.medias_de") + fb + (split ? tr("ui.testadas_com_o_erro_b") : ""));

        if (inter_sig && res.levels_a > 0 && res.levels_b > 0 &&
            (int)res.treatment_means.size() == res.levels_a * res.levels_b) {
            // Desdobramento: B within each level of A, and A within each level of B (same residual)
            for (int i = 0; i < res.levels_a; ++i) {
                std::vector<core::TreatmentMean> cells;
                for (int j = 0; j < res.levels_b; ++j) cells.push_back(res.treatment_means[i * res.levels_b + j]);
                std::string lvl = i < (int)res.names_a.size() ? res.names_a[i] : ("A" + std::to_string(i + 1));
                report += run_means_on(mt, res, cells, res.ms_error, res.df_error, alpha, tr("ui.desdobramento") + fb + tr("ui.dentro_de") + lvl);
            }
            for (int j = 0; j < res.levels_b; ++j) {
                std::vector<core::TreatmentMean> cells;
                for (int i = 0; i < res.levels_a; ++i) cells.push_back(res.treatment_means[i * res.levels_b + j]);
                std::string lvl = j < (int)res.names_b.size() ? res.names_b[j] : ("B" + std::to_string(j + 1));
                report += run_means_on(mt, res, cells, ms_comb, df_comb, alpha, tr("ui.desdobramento") + fa + tr("ui.dentro_de") + lvl +
                                       (split ? tr("ui.erro_combinado_gl_de_satterthwaite") + std::to_string(df_comb) + ")" : ""));
            }
            if (split) {
                std::ostringstream o;
                o << std::fixed << std::setprecision(4) << ms_comb;
                report += "\n" + fb + tr("ui.dentro_de_cada") + fa + tr("ui.usa_o_erro_b") + fa + tr("ui.dentro_de_cada") + fb + tr("ui.usa_o_erro_combinado_qm_qm_erro_a") + std::to_string(res.levels_b) + tr("ui.1_qm_erro_b") +
                          std::to_string(res.levels_b) + " = " + o.str() + tr("ui.com_gl_de_satterthwaite") + std::to_string(df_comb) + ".\n";
            }
        }

        // Regression for quantitative factors (levels written as numbers: 0, 50, 100...)
        if (want_reg) {
            std::string rs;
            bool a_num = numeric_levels(res.factor_a_means).size() >= 3;
            bool b_num = numeric_levels(res.factor_b_means).size() >= 3;
            bool cells_ok = res.levels_a > 0 && res.levels_b > 0 &&
                            (int)res.treatment_means.size() == res.levels_a * res.levels_b;
            if (!inter_sig) {
                if (a_num) rs += regression_on_levels(res.factor_a_means, ms_a, df_a, alpha,
                                                      fa + (split ? tr("ui.erro_a") : ""), &chart_reg);
                if (b_num) rs += regression_on_levels(res.factor_b_means, res.ms_error, res.df_error, alpha,
                                                      fb, chart_reg.ok ? nullptr : &chart_reg);
            } else if (cells_ok) {
                // Interaction: regression of the quantitative factor within each level of the other
                if (b_num) {
                    for (int i = 0; i < res.levels_a; ++i) {
                        std::vector<core::TreatmentMean> cells;
                        for (int j = 0; j < res.levels_b; ++j) {
                            core::TreatmentMean c = res.treatment_means[i * res.levels_b + j];
                            c.label = res.factor_b_means[j].label;
                            cells.push_back(c);
                        }
                        std::string lvl = i < (int)res.names_a.size() ? res.names_a[i] : ("A" + std::to_string(i + 1));
                        rs += regression_on_levels(cells, res.ms_error, res.df_error, alpha, fb + tr("ui.dentro_de") + lvl);
                    }
                }
                if (a_num) {
                    for (int j = 0; j < res.levels_b; ++j) {
                        std::vector<core::TreatmentMean> cells;
                        for (int i = 0; i < res.levels_a; ++i) {
                            core::TreatmentMean c = res.treatment_means[i * res.levels_b + j];
                            c.label = res.factor_a_means[i].label;
                            cells.push_back(c);
                        }
                        std::string lvl = j < (int)res.names_b.size() ? res.names_b[j] : ("B" + std::to_string(j + 1));
                        rs += regression_on_levels(cells, ms_comb, df_comb, alpha, fa + tr("ui.dentro_de") + lvl + (split ? tr("ui.erro_combinado") : ""));
                    }
                }
            }
            if (!rs.empty()) report += tr("ui.regressao_nos_fatores_quantitativos") + rs;
            if (!rs.empty() && res.n_missing > 0)
                report += tr("ui.com_parcelas_perdidas_a_regressao_usa_as");
        }
    }

    if (res.has_additional) {
        const core::AnovaRow* cr = nullptr;
        for (const auto& row : res.table) if (row.kind == core::RowKind::Contrast) cr = &row;
        double mf = 0.0;
        int nf = 0;
        for (const auto& tm : res.treatment_means) { mf += tm.sum; nf += tm.n; }
        mf = nf > 0 ? mf / nf : 0.0;
        std::ostringstream o;
        o << tr("ui.contraste_fatorial_vs_tratamento");
        o << tr("ui.media_do_fatorial") << std::fixed << std::setprecision(4) << mf << tr("ui.media_de") << res.additional_mean.label
          << "' = " << res.additional_mean.mean << tr("ui.diferenca") << (mf - res.additional_mean.mean) << "\n";
        if (cr) {
            o << "F = " << std::setprecision(4) << cr->f_calc << "   p = " << (cr->p_value < 0.0001 ? std::string("< 0.0001") : format_value(cr->p_value))
              << (cr->p_value < alpha ? tr("ui.o_fatorial_difere_do_tratamento_adicional")
                                      : tr("ui.o_fatorial_nao_difere_do_tratamento"));
        }
        report += o.str();
        // Each factorial combination against the additional treatment (Dunnett)
        core::AnovaResult tmp = res;
        tmp.treatment_means.push_back(res.additional_mean);
        auto dn = core::MeanTestEngine::run_test(core::MeanTestType::Dunnett, tmp, alpha, (int)tmp.treatment_means.size() - 1);
        std::string bar(64, '-');
        record_means(tr("ui.cada_combinacao_do_fatorial_vs") + res.additional_mean.label + "'", dn);
        report += "\n" + bar + tr("ui.cada_combinacao_do_fatorial_vs") + res.additional_mean.label + tr("ui.teste_de_dunnett") + bar + "\n" +
                  dn.formatted_output;
    }

    // The regression chart shows the treatment means and the suggested model
    if (chart_reg.ok && chart_reg.suggested_degree > 0) {
        bool balanced = std::all_of(chart_reg.n.begin(), chart_reg.n.end(), [&](int v) { return v == chart_reg.n[0]; });
        if (balanced) {
            out.x = chart_reg.levels;
            out.y = chart_reg.means;
            out.regression = core::RegressionEngine::fit_polynomial(chart_reg.levels, chart_reg.means, chart_reg.suggested_degree);
            report += tr("ui.o_grafico_curva_de_regressao_secao") + chart_reg.title +
                      tr("ui.e_o_modelo_indicado");
        }
    }

    {
        core::AnovaResult es_res = res;
        if (res.has_additional) es_res.treatment_means.push_back(res.additional_mean);
        std::string es = core::es::effects_report(es_res, alpha);
        if (!es.empty()) report += "\n\n" + es;
    }

    out.report = report;
    out.anova = res;
    if (res.has_additional) out.anova.treatment_means.push_back(res.additional_mean);
    out.fitted = res.fitted;
    out.residuals = res.residuals;
}

