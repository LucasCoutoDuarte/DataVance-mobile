# DataVance Mobile

App Android para análise estatística de experimentos: ANOVA, testes de médias, regressão e estatística descritiva, direto no celular e em português. Os cálculos são feitos no próprio aparelho, pelo mesmo motor em C++ da versão DataVance para Windows.

> **Situação:** versão 0.3.0, em testes. Ainda não está na Play Store.

## Instalar no celular

**[⬇ Baixar o APK (versão 0.3.0, 22 MB)](https://github.com/LucasCoutoDuarte/DataVance-mobile/raw/main/apk/DataVance-Mobile-0.3.0.apk)**

1. Abra esta página no celular (Android 8.0 ou mais novo) e toque no link acima.
2. Abra o arquivo baixado. Se o Android pedir, permita que o navegador instale apps.
3. Toque em **Instalar**. O Play Protect pode avisar que não conhece o app, porque ele não vem da Play Store.

Esta é uma versão de teste. O login com o Google só funciona, por enquanto, para as contas cadastradas como usuários de teste. As análises, a abertura de arquivos e o compartilhamento funcionam sem login.

## O que o app faz

- **ANOVA:** inteiramente casualizado (DIC), blocos ao acaso (DBC), quadrado latino (DQL) e fatorial A×B em DIC ou DBC, com desdobramento da interação.
- **Testes de médias:** Tukey, Scott-Knott, Duncan, SNK, t (DMS), Bonferroni, Scheffé, Waller-Duncan e Games-Howell (só no DIC), a 5% ou 1%.
- **Pressupostos:** Shapiro-Wilk dos resíduos e Levene.
- **Regressão:** polinômios de 1º a 4º grau, com R², teste dos coeficientes, ponto de máximo ou mínimo e correlação de Pearson.
- **Descritiva:** medidas-resumo, histograma e testes de normalidade.
- **Dados:** abre `.xlsx`, `.csv` e `.txt`, aceita dados colados da planilha e usa vírgula decimal.
- **Resultados:** compartilha o relatório e os gráficos, e salva as análises no Google Drive do próprio usuário.

O modo de organizar os dados para cada delineamento está em [src/android/README.md](src/android/README.md#como-organizar-os-dados).

## Como compilar

Você precisa do Android Studio com o SDK 36, o NDK 28.2.13676358 e o CMake 3.22.1.

1. Clone o repositório:

   ```
   git clone https://github.com/LucasCoutoDuarte/DataVance-mobile.git
   ```

2. No Android Studio, use **File → Open** e escolha a pasta `src/android`.
3. Clique em **Run ▶** com um celular ou emulador conectado.

Pela linha de comando (PowerShell), dentro de `src/android`:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
```

O APK sai em `src/android/app/build/outputs/apk/debug/`. O app pede Android 8.0 ou mais novo.

O login com o Google só funciona em um APK cuja assinatura esteja registrada no Google Cloud. Quem compilar o próprio APK deve seguir [src/android/GOOGLE_DRIVE.md](src/android/GOOGLE_DRIVE.md). O restante do app funciona sem isso.

## Estrutura

```
apk/            instalador do app
src/
├── core/       motor estatístico em C++, compartilhado com a versão Windows
├── data/       conjuntos de dados de exemplo
└── android/    app em Kotlin e Jetpack Compose, ponte JNI e testes
```

## Testes

```powershell
.\gradlew.bat testDebugUnitTest      # leitura de dados e arquivos, Drive
.\native-host-test\run.bat           # motor em C++, comparado com valores do R
```

O segundo comando precisa do `g++` (MinGW) no PATH.

## Privacidade

Os dados são processados no celular. O Google Drive é opcional, e o app só enxerga nele os arquivos que ele mesmo criou.

## Licença

[MIT](LICENSE)
