# DataVance Mobile

Estatística experimental no celular: você digita ou abre a planilha do ensaio, escolhe o delineamento e recebe o quadro da ANOVA, o teste de médias, os gráficos e um relatório em Word. Funciona sem internet, em português, inglês e espanhol, e é gratuito.

Os cálculos são feitos no próprio aparelho, pelo mesmo motor em C++ da versão DataVance para Windows, conferido com o R.

**[⬇ Baixar o APK (versão 0.4.2, 11 MB)](https://github.com/LucasCoutoDuarte/DataVance-mobile/raw/main/apk/DataVance-Mobile-0.4.2.apk)** · Android 8.0 ou mais novo · em testes, ainda fora da Play Store

<p align="center">
  <img src="docs/prints/home.png" width="230" alt="Tela inicial com a lista de análises">
  <img src="docs/prints/anova_medias.png" width="230" alt="Gráfico de médias com erro padrão e letras do teste de Tukey">
  <img src="docs/prints/croqui.png" width="230" alt="Croqui de um ensaio em blocos com as parcelas sorteadas">
</p>

**Nesta página:** [Instalar](#instalar-no-celular) · [Primeiros passos](#primeiros-passos) · [Recursos](#como-funciona-cada-recurso) · [Para cientistas](#como-o-app-ajuda-cientistas) · [Limites](#o-que-o-app-não-faz) · [Privacidade](#privacidade) · [Para desenvolvedores](#para-desenvolvedores)

> Os prints usam os exemplos que vêm no app, com dados de demonstração.

## Instalar no celular

1. Abra esta página no celular e toque no link **Baixar o APK**, acima.
2. Abra o arquivo baixado. Se o Android pedir, permita que o navegador instale apps.
3. Toque em **Instalar**. O Play Protect pode avisar que não conhece o app, porque ele não vem da Play Store.

O login com o Google só funciona, por enquanto, para as contas cadastradas como usuários de teste. As análises, a abertura de arquivos e o compartilhamento funcionam sem login.

## Primeiros passos

1. Na aba **Análises**, escolha a análise.
2. Marque as opções: delineamento, teste de médias e significância.
3. Em **Dados**, cole a tabela, digite ou toque em **Abrir arquivo**. Para conhecer o app, toque em **Usar exemplo**.
4. Toque em **Calcular** e leia o resultado de cima para baixo.
5. Compartilhe o relatório em Word ou texto e os gráficos em PNG.

## Como funciona cada recurso

| Recurso | Para que serve |
|---|---|
| [Entrada de dados](#entrada-de-dados) | Colar, digitar, abrir planilha e transformar |
| [ANOVA](#anova-e-testes-de-médias) | Comparar tratamentos em 16 delineamentos |
| [Regressão](#regressão) | Descrever a resposta a doses ou ao tempo |
| [Não paramétricos](#testes-não-paramétricos) | Notas, escalas e dados sem normalidade |
| [Descritiva](#estatística-descritiva) | Resumir uma variável e testar a normalidade |
| [Correlação](#correlação) | Ver quais variáveis andam juntas |
| [Componentes principais](#componentes-principais-pca) | Resumir muitas variáveis em poucos eixos |
| [AHP](#ahp) | Dar pesos a critérios de uma decisão |
| [Croqui e sorteio](#croqui-e-sorteio) | Sortear as parcelas antes de instalar o ensaio |
| [Relatório e gráficos](#relatório-e-gráficos) | Levar o resultado para o trabalho |
| [Google Drive](#google-drive) | Guardar e reabrir análises |
| [Manual](#manual) | Consultar a estatística e o app, sem internet |
| [Assistente de IA](#assistente-de-ia-opcional) | Escrever um rascunho da interpretação |

### Entrada de dados

<img src="docs/prints/anova_dados.png" width="240" align="right" alt="Campo de dados com uma tabela de oito tratamentos e quatro blocos">

- **Colar ou digitar:** copie as células do Excel ou do Google Planilhas e cole no campo. Vírgula e ponto decimal são aceitos.
- **Abrir arquivo:** lê `.xlsx`, `.csv` e `.txt` de até 10 MB, 5000 linhas e 200 colunas. Você escolhe a aba e as colunas e vê uma prévia antes de importar.
- **Usar exemplo:** preenche o campo com uma tabela no formato certo para a análise escolhida.
- **Transformar:** raiz, logaritmo, arco seno, inversa e quadrado, com um botão para desfazer.

A tabela pode ter uma parcela por linha ou, na ANOVA mais simples, um tratamento por linha com as repetições ao lado. Parcela perdida é marcada com `-` ou `NA`; os delineamentos que a aceitam fazem a correção.

O formato de cada delineamento está em [Como organizar os dados](src/android/README.md#como-organizar-os-dados).

<br clear="right">

### ANOVA e testes de médias

<p>
  <img src="docs/prints/anova_quadro.png" width="230" alt="Quadro da ANOVA e tabela de comparação de médias">
  <img src="docs/prints/anova_press.png" width="230" alt="Testes de pressupostos e gráfico de resíduos">
  <img src="docs/prints/fatorial.png" width="230" alt="Gráfico de interação de um fatorial">
</p>

A ANOVA separa a variação dos dados entre tratamentos, blocos e erro, e testa se os tratamentos diferem. O teste de médias mostra quais diferem: médias com a mesma letra não se distinguem.

- **16 delineamentos:** DIC, DBC, quadrado latino, fatorial duplo e triplo, fatorial com tratamento adicional, parcelas subdivididas, parcelas no tempo, análise conjunta de locais e ANCOVA.
- **10 testes de médias:** Tukey, Scott-Knott, Duncan, Dunnett, SNK, t, Bonferroni, Scheffé, Games-Howell (só no DIC) e Waller-Duncan, a 5% ou 1%.
- **Pressupostos:** Shapiro-Wilk para normalidade, Bartlett e Levene para variâncias iguais, gráfico de resíduos e Q-Q.
- **Interação:** nos fatoriais, quando ela é significativa, o app compara um fator dentro de cada nível do outro.
- **Doses:** quando os tratamentos são números, sai também a regressão.
- **Mais opções:** contrastes entre grupos de tratamentos e quantas repetições o próximo ensaio precisa para detectar a diferença que interessa.

### Regressão

<img src="docs/prints/regressao.png" width="240" align="right" alt="Curva quadrática ajustada à produtividade em função da dose">

Ajusta uma curva que descreve a resposta (Y) em função de uma quantidade (X), como dose, lâmina de água ou idade.

- **Polinomiais:** do 1º ao 4º grau. No quadrático, sai o ponto de máximo ou de mínimo.
- **Não lineares:** Mitscherlich, logístico e Gompertz, comuns em resposta a adubo e em crescimento.
- **Com platô:** linear e quadrático. Estimam a partir de que dose a resposta para de aumentar.
- **Comparar modelos:** ajusta os não lineares e ordena pelo AIC.

O resultado traz a equação, o R², os erros padrão dos parâmetros e a curva sobre os pontos. No print, o exemplo dá produtividade máxima na dose de 156.

<br clear="right">

### Testes não paramétricos

<img src="docs/prints/naoparam.png" width="240" align="right" alt="Resultado do teste de Kruskal-Wallis com comparações duas a duas">

Trabalham com a ordem dos valores, e não com os valores em si. Servem para notas e escalas, como severidade de doença, e para dados que não ficam normais nem depois de transformados.

- **Mann-Whitney:** dois grupos.
- **Kruskal-Wallis:** três ou mais grupos, com comparações duas a duas e p ajustado.
- **Friedman:** tratamentos em blocos.
- **Cochran Q:** resposta sim ou não, em blocos.
- **Bartlett:** testa se as variâncias são iguais; não compara médias.

<br clear="right">

### Estatística descritiva

<img src="docs/prints/descritiva.png" width="240" align="right" alt="Teste de normalidade e histograma da massa de frutos">

Resume cada variável: média, mediana, quartis, variância, desvio padrão, erro padrão, CV, assimetria e curtose. Traz ainda o histograma e dois testes de normalidade, Shapiro-Wilk e Lilliefors.

Aceita uma variável ou várias, uma por coluna. É um bom primeiro passo para achar erro de digitação antes da análise principal.

<br clear="right">

### Correlação

<img src="docs/prints/correlacao.png" width="240" align="right" alt="Mapa de calor com as correlações entre cinco variáveis">

Mede quanto duas variáveis variam juntas, de -1 a 1, para todos os pares da tabela. O mapa de calor mostra as relações fortes de relance: azul para positivas, vermelho para negativas.

- **Pearson:** relação em linha reta.
- **Spearman:** relação que só sobe ou só desce, mesmo curva.
- **Ajuste do p:** Holm, Bonferroni ou FDR, para quando há muitos pares.

<br clear="right">

### Componentes principais (PCA)

<img src="docs/prints/pca.png" width="240" align="right" alt="Gráfico dos escores das observações nos dois primeiros componentes">

Junta variáveis correlacionadas em poucos eixos. No exemplo do print, dois eixos guardam 93,6% da variação de quatro variáveis.

O resultado mostra a variância explicada por eixo, a ligação de cada variável com ele (cargas) e a posição de cada observação (escores). Pontos próximos no gráfico são observações parecidas.

Use a matriz de correlação quando as variáveis tiverem unidades diferentes.

<br clear="right">

### AHP

<img src="docs/prints/ahp.png" width="240" align="right" alt="Pesos de quatro critérios calculados pelo AHP">

Transforma comparações entre critérios, feitas aos pares numa escala de 1 a 9, em pesos que somam 100%. Ajuda a justificar uma escolha, como a de uma área, um fornecedor ou um equipamento.

O app calcula também a razão de consistência. Até 0,10, os julgamentos são coerentes; acima disso, vale revê-los.

<br clear="right">

### Croqui e sorteio

<img src="docs/prints/croqui.png" width="240" align="right" alt="Croqui em blocos casualizados com quatro cultivares">

Sorteia os tratamentos nas parcelas antes da instalação e desenha a área.

1. Escolha o delineamento, escreva os tratamentos (`Cultivar: BRS 1; BRS 2; BRS 3`) e informe os blocos.
2. Toque em **Sortear**. Saem o croqui numerado e o caderno de campo.
3. Depois da colheita, toque em **Levar para a ANOVA** e preencha os valores: a planilha já vem montada.

O sorteio tem uma **semente**, um número que o repete. Anote-a no protocolo, e qualquer pessoa consegue refazer o mesmo croqui.

<br clear="right">

### Relatório e gráficos

<img src="docs/prints/relatorio.png" width="240" align="right" alt="Gráfico Q-Q e botões para gerar o relatório em Word ou texto">

No fim de cada resultado fica o relatório completo.

- **Word:** arquivo `.docx` com os quadros já em tabelas, vírgula decimal e margens da ABNT.
- **Texto:** para enviar por e-mail ou mensagem.
- **Gráficos:** o botão de compartilhar de cada um envia a imagem em PNG.

O relatório começa com a **leitura dos dados**: que colunas foram usadas e quantos níveis cada fator tem. Confira essa parte antes de usar o resultado. Na ANOVA, ele traz também o tamanho do efeito e a menor diferença que o ensaio conseguiria detectar.

<br clear="right">

### Google Drive

<img src="docs/prints/drive.png" width="240" align="right" alt="Aba Drive com o botão Entrar com o Google">

Opcional. Depois de calcular, **Salvar no Google Drive** guarda os dados, as opções e o relatório na pasta DataVance do seu próprio Drive.

Na aba **Drive** você reabre uma análise, com os dados e as opções de volta nos campos, ou a exclui. A análise excluída vai para a lixeira do Drive, de onde pode ser recuperada por até 30 dias.

<br clear="right">

### Manual

<img src="docs/prints/manual.png" width="240" align="right" alt="Lista de tópicos do manual com campo de busca">

Explica, sem internet, como escolher o delineamento, montar a tabela, ler o quadro da ANOVA e interpretar o p-valor. Tem busca, glossário e exemplos.

Cada tópico de análise diz quando usar o método, como ler o resultado e quais são os erros comuns.

<br clear="right">

### Assistente de IA (opcional)

<img src="docs/prints/assistente.png" width="240" align="right" alt="Aba do assistente com as opções interpretar, redigir, pressupostos e pergunta livre">

Lê o último relatório e escreve um texto sobre ele: interpreta, redige parágrafos para artigo, comenta os pressupostos ou responde a uma pergunta. A IA não calcula nada; os números são sempre do DataVance.

- **No seu computador:** LM Studio, Ollama ou llama.cpp, pela rede Wi-Fi.
- **Na internet:** OpenAI, Google Gemini, Groq, DeepSeek ou OpenRouter, com a sua chave. O provedor pode cobrar.

O app lista os números do texto que não existem no relatório. Essa conferência não pega todos os erros: leia com o relatório ao lado e veja se a revista pede que o uso de IA seja declarado.

<br clear="right">

## Como o app ajuda cientistas

O DataVance usa a linguagem da experimentação agrícola, mas os métodos servem a qualquer área que compare tratamentos: zootecnia, biologia, alimentos, engenharia florestal, laboratório.

| Etapa da pesquisa | O que o app oferece |
|---|---|
| **Planejar** | Calcula, com o erro de um ensaio parecido, quantas repetições são necessárias. Evita instalar um ensaio pequeno demais para mostrar o efeito. |
| **Instalar** | Sorteia as parcelas e gera o croqui e o caderno de campo, com semente para repetir o sorteio. |
| **Coletar** | Analisa os dados ainda no campo ou no laboratório, sem internet. Um valor digitado errado aparece enquanto dá para medir de novo. |
| **Analisar** | Faz a ANOVA, os pressupostos, o teste de médias e o desdobramento da interação sem programação. |
| **Interpretar** | Mostra tamanho do efeito e menor diferença detectável, além do p-valor. O manual explica cada número. |
| **Publicar** | Entrega tabelas em Word e gráficos em PNG, com o teste e a significância identificados. |
| **Repetir** | Guarda dados, opções e relatório juntos, para refazer a análise meses depois. O código é aberto e pode ser auditado. |

**Quem mais pode usar:**

- **Estudantes:** cada análise tem um exemplo pronto e um tópico do manual, bons para aprender o método antes do TCC ou da dissertação.
- **Professores:** dá para rodar um exemplo em aula, no celular Android dos alunos, sem laboratório de informática nem custo de licença.
- **Equipes de campo e extensão:** o resultado de um ensaio pode ser discutido na própria área.

### Os resultados são confiáveis?

Os cálculos foram conferidos com o R 4.6.2: ANOVAs, testes de médias, regressões, ANCOVA, medidas repetidas, correlações e testes não paramétricos. Testes automáticos comparam o motor com valores do R.

O app é fornecido sem garantias. A escolha do delineamento e a conclusão são de quem pesquisa: confira a leitura dos dados e veja se o resultado faz sentido.

### Como citar

> DUARTE, L. C. **DataVance**: software de estatística experimental. 2026. Disponível em: https://github.com/LucasCoutoDuarte/DataVance-mobile.

## O que o app não faz

- Modelos mistos (REML/BLUP), GLM (Poisson, binomial) e superfície de resposta.
- Parâmetros genéticos e estabilidade (AMMI, GGE).
- Látice e blocos aumentados.
- Agrupamento (dendrograma) e biplot da PCA.
- Parcela perdida em fatorial triplo, fatorial com adicional, parcelas subdivididas, parcelas no tempo e análise conjunta.

Nesses casos, use o R ou outro programa.

## Privacidade

- **Análises:** são processadas no celular. Nada é enviado sem você pedir.
- **Google Drive:** opcional. O app só enxerga os arquivos que ele mesmo criou.
- **Assistente de IA:** opcional. Com um provedor da internet, o relatório é enviado a ele, e o app pede permissão antes do primeiro envio. Com um modelo no computador da rede local, a conexão não é criptografada: o app avisa e pede confirmação a cada vez que é aberto.
- **Chave de API:** fica cifrada no aparelho.

## Encontrou um erro?

Abra uma [issue](https://github.com/LucasCoutoDuarte/DataVance-mobile/issues) com o que você fez e o que esperava ver. As issues são públicas: não envie dados que não possam ser divulgados.

## Para desenvolvedores

### Como compilar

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

### Estrutura

```
apk/                    instalador do app
docs/prints/            imagens desta página
src/android/
├── native/             motor estatístico em C++, da versão Windows
├── app/                app em Kotlin e Jetpack Compose e ponte JNI
└── native-host-test/   teste do motor no computador
```

### Testes

```powershell
.\gradlew.bat testDebugUnitTest      # leitura de dados e arquivos, Drive e IA
.\native-host-test\run.bat           # motor em C++, comparado com valores do R
```

O segundo comando precisa do `g++` (MinGW) no PATH.

## Licença

[MIT](LICENSE)
