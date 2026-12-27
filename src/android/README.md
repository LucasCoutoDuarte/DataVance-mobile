# DataVance Mobile (Android)

Versão Android do DataVance. A interface é escrita em **Kotlin + Jetpack Compose (Material 3)**. Os cálculos usam o motor estatístico em C++ da versão Windows, copiado para `native/core` e compilado pelo NDK.

## Estrutura

```
src/android/
├── native/
│   ├── core/                       motor estatístico, relatórios e manual em 3 idiomas (da versão Windows)
│   ├── data/                       gravação de .docx, exemplos e estrutura do manual
│   └── app/engine.h, engine.cpp    entrada única: texto + opções → resultado em JSON
├── app/src/main/
│   ├── cpp/                        CMakeLists.txt e a ponte JNI
│   └── java/com/datavance/mobile/
│       ├── core/                   Engine (chama o C++), seções, leitura de dados e arquivos
│       ├── ui/                     telas, gráficos (Canvas), manual e assistente
│       ├── drive/                  login e Google Drive
│       └── ai/                     cliente do assistente e chave cifrada
├── native-host-test/               teste do motor no Windows, sem Android
└── settings.gradle.kts, build.gradle.kts, gradle.properties
```

O motor devolve blocos genéricos (texto, tabela, barras, linhas, dispersão, mapa de calor, histograma e croqui). Uma análise nova no C++ aparece na tela sem código próprio em Kotlin.

## O que já funciona (v0.4)

| Área | Conteúdo |
|---|---|
| ANOVA | 16 delineamentos: DIC, DBC, DQL, fatorial duplo e triplo, fatorial com tratamento adicional, parcelas subdivididas, medidas repetidas no tempo, análise conjunta e covariância (ANCOVA) |
| Testes de médias | Tukey, Scott-Knott, Duncan, Dunnett, SNK, t, Bonferroni, Scheffé, Games-Howell e Waller-Duncan, a 5% ou 1% |
| Complementos da ANOVA | Contrastes, número de repetições para o próximo ensaio, regressão nas doses, pressupostos e gráficos de resíduos |
| Regressão | Polinomial, não linear e com platô |
| Não paramétricos | Kruskal-Wallis, Mann-Whitney, Friedman, Bartlett e Cochran |
| Outras análises | Descritiva, correlação (Pearson e Spearman), componentes principais (PCA) e AHP |
| Croqui | Sorteio das parcelas, com semente, e envio da planilha para a ANOVA |
| Dados | Abrir `.xlsx`, `.csv` ou `.txt`; colar da planilha; oito transformações; exemplos embutidos |
| Saída | Relatório em Word ou texto, gráficos em PNG |
| Google Drive | Salvar, reabrir e excluir análises (vão para a lixeira do Drive). Exige o registro descrito em [GOOGLE_DRIVE.md](GOOGLE_DRIVE.md) |
| Manual | 39 tópicos com busca; os que têm exemplo abrem a análise já preenchida |
| Assistente de IA | Interpreta o relatório com um servidor compatível com OpenAI, no computador (LM Studio, Ollama, llama.cpp) ou na internet, e aponta números que não estão no relatório |
| Idiomas | Português, inglês e espanhol |

Da versão Windows, ainda não estão no app: os formatos DBF, JSON, ARFF, ODS e XLS, a importação por endereço da internet, a exportação de gráficos em SVG e PDF, os ajustes de aparência dos gráficos e as figuras dentro do Word.

## Como organizar os dados

A primeira linha pode ser um cabeçalho. Também é aceito o formato com uma observação por linha, desde que haja cabeçalho.

| Delineamento | Uma linha por tratamento ou combinação | Uma observação por linha |
|---|---|---|
| DIC | `Trat  R1  R2  R3` | `Trat  Rep  Valor` |
| DBC | `Trat  B1  B2  B3` | `Trat  Bloco  Valor` |
| Fatorial | `Adubo  Dose  R1  R2  R3` | `Adubo  Dose  Bloco  Valor` |
| DQL | croqui com `tratamento:valor` em cada parcela (`A:12  B:15  C:18`) | `Linha  Coluna  Trat  Valor` |

Os demais delineamentos usam uma observação por linha. O botão **Usar exemplo** mostra as colunas de cada um.

## Como compilar

Versões usadas: Gradle 9.9.4, Android Gradle Plugin 9.5.3, Kotlin 2.5.0, compileSdk 36, NDK 28.2.13676358 e CMake 3.22.1. O Java é o 25 que vem no Android Studio 2026.2.

1. No Android Studio: **File → Open** → escolha a pasta `src/android`.
2. Na primeira sincronização, ele baixa o que faltar do SDK (as licenças precisam estar aceitas).
3. **Run ▶** num celular (com a depuração USB ativada) ou num emulador.

Pela linha de comando, no PowerShell, dentro de `src/android`:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
```

O APK sai em `app/build/outputs/apk/debug/`. O caminho do SDK fica em `local.properties` (`sdk.dir=...`), que é próprio de cada máquina. 

O APK de depuração serve só para testes: quem conecta o celular por USB consegue ler os dados do app. Para distribuir, gere e assine a versão de release:

```powershell
.\gradlew.bat assembleRelease
powershell -ExecutionPolicy Bypass -File .\assinar-release.ps1
```

Na primeira vez, o script cria a chave em `%USERPROFILE%\DataVance-chave`, fora do projeto, e pede uma senha. O APK assinado vai para `bin/` e o SHA-1 aparece no fim: cadastre-o no Google Cloud, como em [GOOGLE_DRIVE.md](GOOGLE_DRIVE.md). Guarde uma cópia da chave e da senha, porque sem elas não dá para atualizar o app.

## Testes

- **Motor em C++ (no Windows, sem Android):** `src\android\native-host-test\run.bat`. Usa o MinGW de `build_tools` ou o `g++` do PATH, roda todas as análises nos três idiomas e compara parte delas com valores do R.
- **Kotlin:** `.\gradlew.bat testDebugUnitTest` testa a leitura de dados e arquivos, a conversão das tabelas, as análises salvas (inclusive de versões antigas) e as chamadas ao Drive e à IA, contra servidores locais simulados.
