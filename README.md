# DataVance Mobile

App Android para análise estatística de experimentos, direto no celular, em português, inglês e espanhol. Os cálculos são feitos no próprio aparelho, pelo mesmo motor em C++ da versão DataVance para Windows.

> **Situação:** versão 0.4.2, em testes. Ainda não está na Play Store.

## Instalar no celular

**[⬇ Baixar o APK (versão 0.4.2, 11 MB)](https://github.com/LucasCoutoDuarte/DataVance-mobile/raw/main/apk/DataVance-Mobile-0.4.2.apk)**

1. Abra esta página no celular (Android 8.0 ou mais novo) e toque no link acima.
2. Abra o arquivo baixado. Se o Android pedir, permita que o navegador instale apps.
3. Toque em **Instalar**. O Play Protect pode avisar que não conhece o app, porque ele não vem da Play Store.

**Já tem o app?** A assinatura mudou na versão 0.4.2. Desinstale a versão 0.4.1 ou anterior antes de instalar esta. As análises salvas no Google Drive continuam lá; a configuração do assistente de IA precisa ser refeita.

Esta é uma versão de teste. O login com o Google só funciona, por enquanto, para as contas cadastradas como usuários de teste. As análises, a abertura de arquivos e o compartilhamento funcionam sem login.

## O que o app faz

- **ANOVA:** 16 delineamentos, entre eles DIC, DBC, quadrado latino, fatorial duplo e triplo, parcelas subdivididas, medidas no tempo, análise conjunta e covariância.
- **Testes de médias:** Tukey, Scott-Knott, Duncan, Dunnett, SNK, t, Bonferroni, Scheffé, Games-Howell e Waller-Duncan, a 5% ou 1%.
- **Complementos:** contrastes, número de repetições, regressão nas doses e verificação dos pressupostos.
- **Regressão:** polinomial, não linear e com platô.
- **Não paramétricos:** Kruskal-Wallis, Mann-Whitney, Friedman, Bartlett e Cochran.
- **Outras análises:** descritiva, correlação, componentes principais (PCA) e AHP.
- **Croqui:** sorteia as parcelas e leva a planilha para a ANOVA.
- **Dados:** abre `.xlsx`, `.csv` e `.txt`, aceita dados colados da planilha e faz transformações.
- **Resultados:** relatório em Word ou texto, gráficos em PNG e análises salvas no Google Drive do próprio usuário, que podem ser reabertas ou excluídas.
- **Manual** com busca e exemplos prontos.
- **Assistente de IA** opcional, que escreve a interpretação do relatório. Usa um modelo no seu computador ou um provedor da internet, com a sua chave.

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

Para distribuir, gere a versão de release e assine-a com a sua chave: veja [src/android/README.md](src/android/README.md#como-compilar).

O login com o Google só funciona em um APK cuja assinatura esteja registrada no Google Cloud. Quem compilar o próprio APK deve seguir [src/android/GOOGLE_DRIVE.md](src/android/GOOGLE_DRIVE.md). O restante do app funciona sem isso.

## Estrutura

```
apk/                    instalador do app
src/android/
├── native/             motor estatístico em C++, da versão Windows
├── app/                app em Kotlin e Jetpack Compose e ponte JNI
└── native-host-test/   teste do motor no computador
```

## Testes

```powershell
.\gradlew.bat testDebugUnitTest      # leitura de dados e arquivos, Drive e IA
.\native-host-test\run.bat           # motor em C++, comparado com valores do R
```

O segundo comando precisa do `g++` (MinGW) no PATH.

## Privacidade

Os dados são processados no celular. O Google Drive é opcional, e o app só enxerga nele os arquivos que ele mesmo criou. O assistente de IA também é opcional: ao usá-lo com um provedor da internet, o relatório é enviado a ele, e o app pede permissão antes do primeiro envio. Com um modelo no computador da rede local, a conexão não é criptografada: o app avisa e pede confirmação a cada vez que é aberto. A chave fica cifrada no aparelho.

## Licença

[MIT](LICENSE)
