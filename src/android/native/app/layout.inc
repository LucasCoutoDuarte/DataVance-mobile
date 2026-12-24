// Report of the drawn layout and its field book, as in the Windows program.
std::string layout_report(const FieldLayout& L) {
    Design design = L.design;
    int d = (int)design;
    bool two = d >= 3;
    int na = (int)L.fa.levels.size(), nb = (int)L.fb.levels.size();
    std::string bar(89, '=');
    std::ostringstream o;
    o << bar << tr("ui.datavance_croqui_e_sorteio_do_experimento") << bar << "\n\n";
    o << tr("ui.delineamento_2") << layout_design_name(design) << "\n";
    o << (two ? tr("ui.fator_a") : tr("ui.tratamentos_2")) << " (" << L.fa.name << "): ";
    for (int i = 0; i < na; ++i) o << (i ? "; " : "") << L.fa.levels[i];
    o << "\n";
    if (two) {
        o << tr("ui.fator_b_3") << L.fb.name << "): ";
        for (int i = 0; i < nb; ++i) o << (i ? "; " : "") << L.fb.levels[i];
        o << "\n";
    }
    o << (design == Design::DQL ? tr("ui.linhas_e_colunas") : (d == 0 || d == 3 ? tr("ui.repeticoes_4") : tr("ui.blocos_2"))) << L.reps
      << tr("ui.parcelas") << (design == Design::SplitPlot ? std::to_string(L.plots.size() / nb) + " (" + std::to_string(L.plots.size()) + tr("ui.subparcelas")
                                                      : std::to_string(L.plots.size())) << "\n";
    o << tr("ui.semente_do_sorteio") << L.seed << tr("ui.guarde_a_a_mesma_semente_gera_o_mesmo");

    o << tr("ui.croqui_da_area");
    if (design == Design::DIC || design == Design::FactorialDIC) o << tr("ui.parcelas_numeradas_da_esquerda_para_a");
    else if (design == Design::SplitPlot) o << tr("ui.cada_caixa_e_uma_parcela_com_o_nivel_de_a");
    else if (design != Design::DQL) o << tr("ui.cada_linha_e_um_bloco_parcelas_101_102_no");
    o << "\n\n" << draw_croqui(L) << "\n";

    // Field book
    o << tr("ui.caderno_de_campo_copie_para_a_planilha_ou");
    std::string hdr = tr("ui.parcela");
    if (design == Design::DBC || design == Design::FactorialDBC || design == Design::SplitPlot) hdr += tr("ui.bloco_3");
    if (design == Design::DQL) hdr += tr("ui.linha_coluna");
    hdr += "\t" + L.fa.name;
    if (two) hdr += "\t" + L.fb.name;
    o << hdr << tr("ui.valor_2");
    for (const auto& p : L.plots) {
        o << p.number;
        if (design == Design::DBC || design == Design::FactorialDBC || design == Design::SplitPlot) o << "\t" << p.block + 1;
        if (design == Design::DQL) o << "\t" << p.row + 1 << "\t" << p.col + 1;
        o << "\t" << L.fa.levels[p.a];
        if (two) o << "\t" << L.fb.levels[p.b];
        o << "\t\n";
    }
    std::string sd = r_seed_text(L.seed);
    o << tr("ui.para_conferir_no_r_gera_a_mesma_ordem_de");
    switch (design) {
        case Design::DIC: case Design::FactorialDIC:
            o << "set.seed(" << sd << "); rep(1:" << na * std::max(nb, 1) << ", each = " << L.reps << ")[sample(" << L.plots.size() << ")]\n"; break;
        case Design::DBC: case Design::FactorialDBC:
            o << "set.seed(" << sd << "); for (k in 1:" << L.reps << ") print(sample(" << na * std::max(nb, 1) << "))\n"; break;
        case Design::DQL:
            o << "set.seed(" << sd << "); rr <- sample(" << na << "); cc <- sample(" << na << "); lab <- sample(" << na << ")\n"
              << "matrix(lab[(outer(rr - 1, cc - 1, \"+\") %% " << na << ") + 1], " << na << ")\n"; break;
        default:
            o << "set.seed(" << sd << "); for (k in 1:" << L.reps << ") { print(sample(" << na << ")); for (i in 1:" << na
              << ") print(sample(" << nb << ")) }\n"; break;
    }
    if (two) o << tr("ui.o_numero_da_combinacao_k_corresponde_a_a") << nb << " + 1 e B = (k - 1) %% " << nb << " + 1)\n";
    return o.str();
}

// Field book as an empty data table; anova_design is the matching design of the ANOVA section
std::string layout_table(const FieldLayout& L, int& anova_design_out) {
    std::ostringstream o;
    o << tr("ui.caderno_de_campo_do_croqui_sorteado") << L.seed << tr("ui.linhas_na_ordem_das_parcelas");
    o << tr("ui.digite_os_valores_colhidos_na_ultima");
    int anova_design = 0;
    std::map<int, int> rep_count;
    switch (L.design) {
        case Design::DIC: o << tr("ui.trat_valor"); anova_design = 0; break;
        case Design::DBC: o << tr("ui.trat_bloco_valor"); anova_design = 1; break;
        case Design::DQL: o << tr("ui.linha_coluna_trat_valor"); anova_design = 2; break;
        case Design::FactorialDIC: o << "# A = " << L.fa.name << ", B = " << L.fb.name << tr("ui.a_b_rep_valor"); anova_design = 3; break;
        case Design::FactorialDBC: o << "# A = " << L.fa.name << ", B = " << L.fb.name << tr("ui.a_b_bloco_valor"); anova_design = 4; break;
        default: o << tr("ui.parcela_2") << L.fa.name << tr("ui.subparcela_2") << L.fb.name << tr("ui.parcela_subparcela_bloco_valor"); anova_design = 5; break;
    }
    int nb = std::max(1, (int)L.fb.levels.size());
    for (const auto& p : L.plots) {
        const std::string& a = L.fa.levels[p.a];
        switch (L.design) {
            case Design::DIC: o << a; break;
            case Design::DBC: o << a << "\t" << p.block + 1; break;
            case Design::DQL: o << p.row + 1 << "\t" << p.col + 1 << "\t" << a; break;
            case Design::FactorialDIC: o << a << "\t" << L.fb.levels[p.b] << "\t" << ++rep_count[p.a * nb + p.b]; break;
            default: o << a << "\t" << L.fb.levels[p.b] << "\t" << p.block + 1; break;
        }
        o << "\t\n";
    }
    anova_design_out = anova_design;
    return o.str();
}
