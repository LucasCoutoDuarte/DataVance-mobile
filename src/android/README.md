# DataVance Mobile (Android)

Versão Android do DataVance. A interface é escrita em **Kotlin + Jetpack Compose (Material 3)**. Os cálculos usam **o mesmo motor estatístico em C++** da versão Windows (`src/core`), compilado para Android pelo NDK. Os números do celular saem, portanto, do mesmo código validado pelo `test_runner`.

## Estrutura

```
src/android/
├── app/
│   ├── build.gradle.kts            Gradle do app (Compose + CMake/NDK)
│   └── src/main/
│       ├── cpp/
│       │   ├── CMakeLists.txt      compila src/core/*.cpp + a ponte
│       │   ├── dv_facade.h/.cpp    API C++ simples → JSON (sem JNI, testável no PC)
│       │   └── jni_bridge.cpp      funções JNI chamadas pelo Kotlin
│       └── java/com/datavance/mobile/
│           ├── core/               NativeCore (JNI), modelos, leitura de arquivos e dados, formatação pt-BR
│           └── ui/                 telas ANOVA, Descritiva, Regressão, gráficos (Canvas) e tema
├── native-host-test/               teste da ponte C++ no Windows (MinGW do projeto)
└── settings.gradle.kts, build.gradle.kts, gradle.properties
```

## O que já funciona (v0.3)

| Área | Conteúdo |
|---|---|
| ANOVA | DIC, DBC, quadrado latino (DQL) e fatorial A×B em DIC ou DBC, com parcelas perdidas em DBC, DQL e fatorial em DBC; quadro da ANOVA, CV, pressupostos (Shapiro-Wilk dos resíduos e Levene) e relatório completo do núcleo |
| Fatorial A×B | Efeitos de A, B e da interação; médias de cada fator e, com interação significativa, desdobramento de A dentro de B e de B dentro de A; gráfico de interação |
| Testes de médias | Tukey, Duncan, Scott-Knott, SNK, t (DMS), Bonferroni, Scheffé, Waller-Duncan e Games-Howell (este só no DIC), a 5% ou 1% |
| Descritiva | Medidas-resumo, histograma, Shapiro-Wilk e Kolmogorov-Smirnov |
| Regressão | Polinômios de 1º a 4º grau, R², R² ajustado, ANOVA da regressão, coeficientes com teste t, ponto de máximo/mínimo, r de Pearson e gráfico com a curva ajustada |
| Dados | Abrir arquivo `.xlsx`, `.csv` ou `.txt`, com escolha da planilha e das colunas; colar do Excel, Google Planilhas ou Calc; vírgula decimal; `-` para valor ausente; exemplos embutidos |
| Saída | Compartilhar o relatório em texto e os gráficos em PNG |
| Google Drive | Entrar com a conta Google, salvar as análises na pasta `DataVance` e reabri-las. Exige o registro descrito em [GOOGLE_DRIVE.md](GOOGLE_DRIVE.md) |

Ainda não estão no app: parcelas subdivididas, fatorial triplo, teste de Dunnett, testes não paramétricos e análise multivariada.

## Como organizar os dados

A primeira linha pode ser um cabeçalho. Também é aceito o formato com uma observação por linha, desde que haja cabeçalho.

| Delineamento | Uma linha por tratamento ou combinação | Uma observação por linha |
|---|---|---|
| DIC | `Trat  R1  R2  R3` | `Trat  Rep  Valor` |
| DBC | `Trat  B1  B2  B3` | `Trat  Bloco  Valor` |
| Fatorial | `Adubo  Dose  R1  R2  R3` | `Adubo  Dose  Bloco  Valor` |
| DQL | croqui com `tratamento:valor` em cada parcela (`A:12  B:15  C:18`) | `Linha  Coluna  Trat  Valor` |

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

O APK sai em `app/build/outputs/apk/debug/`. O caminho do SDK fica em `local.properties` (`sdk.dir=...`), que é próprio de cada máquina. O APK de release sai sem assinatura e precisa de uma chave antes de ser instalado ou publicado.

## Testes

- **Ponte C++ (no Windows, sem Android):** `src\android\native-host-test\run.bat`. Usa o MinGW de `build_tools` ou o `g++` do PATH e compara ANOVA, quadrado latino e fatoriais com valores obtidos no R.
- **Kotlin:** `.\gradlew.bat testDebugUnitTest` testa a leitura de dados e de arquivos, o formato das análises salvas e as chamadas ao Drive (contra um servidor local simulado).
