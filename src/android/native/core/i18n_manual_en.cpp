// Manual of DataVance in English. Same topics, ids and order as i18n_manual_pt.cpp (checked by the tests).
#include "../data/manual.h"

namespace datavance {
namespace manual {

const std::vector<Topic>& topics_en() {
    static const std::vector<Topic> T = {

{ "inicio", "Getting started", "First steps", "tutorial start beginning use program f5", Action::Design, -1, 0, "", R"M(DataVance analyzes experiments in three steps: **data**, **analysis** and **result**. The example for this topic is a CRD with 4 treatments and 5 replications; open it to follow along.

## Step by step
1. In **Analyses**, choose **ANOVA** and the design of the trial.
2. In **Data**, paste the table copied from Excel or tap **Open file**. The first row must hold the column names.
3. Choose the mean comparison test and tap **Calculate**.
4. Read the result from top to bottom: ANOVA table, comparison of means, charts and assumptions. The full report is at the end.
5. Share the report as text or Word, and the charts as PNG. If you wish, save the analysis in Google Drive.

## Always check how the data were read
The report starts with "HOW THE DATA WERE READ". It shows which columns were used as treatment, block and response, and how many levels each factor has. If anything differs from your trial, fix the table before using the result.

> The language (Portuguese, English or Spanish) is changed with the globe button at the top of the screen.
)M" },

{ "dados", "Getting started", "How to build the data table", "spreadsheet columns format long wide names header decimal comma point na empty excel paste", Action::Go, 6, -1, "", R"M(## Long format (recommended)
One row per plot, one column for each factor and one column with the response:

    Treat   Block   Yield
    T1      1       52.3
    T1      2       49.8
    T2      1       61.0
    T2      2       58.7

## Recognized column names
- **Treatment:** Treat, Treatment, Trt, Dose, Level.
- **Block and replication:** Block, Rep, Replication.
- **Latin square:** Row, Column.
- **Factorial:** A, B and C, or your own names when the column holds text (Cultivar, Fertilizer), read from left to right.
- **Split-plot:** Plot (or Main plot), Subplot.
- **Time:** Time, Day, Days, Week, Month, DAS, DAP, DAE, DAT.
- **Location in the joint analysis:** Location, Site, Year, Season, Environment, Trial, Farm.

The Portuguese and Spanish names (Trat, Bloco, Bloque, Dosis and others) work as well, in any interface language. Upper case and accents make no difference. The response can have any name (Yield, Height, Value).

## Wide format
- **ANOVA in CRD and RCBD:** one row per treatment, with the name in the first column and one column per replication or block.
- **Factorial:** the first two columns are the factors; the others, the replications or blocks.
- **Latin square:** the field map, with each plot written as treatment:value (A:432).
- **Nonparametric tests:** one column per treatment.

## Rules
- Decimal point or comma: 12.5 and 12,5 are both accepted.
- Plot without a value: write NA or leave it empty.
- Lines that start with # are comments.
- With several response columns, the ANOVA analyzes the first one after the factors and says so in the report. To analyze another one, place it right after the factors.

## Common mistake
**A factor with numbers and an unknown name.** A "Spacing" column with 20, 40 and 60 looks like a response, because it holds only numbers. Call it Dose, Treat, A or B. To treat numbers as categories, write them with text: S20, S40, S60.
)M" },

{ "importar", "Getting started", "Open, paste and save data", "import csv xlsx excel google sheets url file dbf json rio convert export", Action::Go, 6, -1, "", R"M(## Ways to enter data
- **Paste:** copy the cells in Excel, Google Sheets or Calc and paste them in the data field.
- **Open file:** reads .xlsx, .csv and .txt from the phone or from Google Drive. You choose the sheet and the columns.
- **Use example:** fills the field with a ready table, in the right layout for the analysis.

## Size
The limit is 10 MB, 5000 rows and 200 columns per file.

## Saving
After calculating, **Save to Google Drive** keeps the data, the options and the report in the DataVance folder of your Drive. Open it again in the **Drive** tab. The trash icon next to each analysis deletes it; it stays in the Drive trash for up to 30 days.

> Old .xls files, .ods or files from other programs must be saved as .xlsx or .csv first.
)M" },

{ "transformar", "Getting started", "Transform the data", "transformation root log logarithm arcsine box-cox inverse square percentage counts", Action::Go, 6, -1, "", R"M(Transform when the residuals are not normal or the variances are unequal, and the ANOVA does not meet its assumptions.

## Which transformation to use
- **Square root:** counts (insects, weeds). With zeros, use the root of x + 0.5.
- **Logarithm:** when the variation grows with the mean. With zeros, use the log of x + 1.
- **Arcsine square root of %:** percentages that come from proportions (germination), mainly near 0 or 100.
- **Inverse, square and inverse root:** when the Box-Cox section suggests them.

## Let Box-Cox choose
The ANOVA report has the section "BOX-COX TRANSFORMATION", with lambda and its confidence interval. If the interval contains 1, there is no need to transform. It requires every value to be greater than zero and is not shown for split-plots.

## How to apply it
1. In the **Data** card of the analysis, tap **Transform** and choose.
2. Calculate again. **Undo** brings the original values back.

**Warning:** the transformation replaces the values of the data field, in **every** response column. Keep a copy of the original table.

In the paper, present the means on the original scale and state that the test was done on the transformed data.
)M" },

{ "escolher", "Designs and ANOVA", "Which design to choose", "design choice crd rcbd latin square factorial which one", Action::Go, 0, -1, "", R"M(The design of the analysis must be the one you used to set up the trial. It is not chosen afterwards, by the result.

## By how the plots were randomized
- **Uniform area or environment, free randomization** (greenhouse, laboratory): CRD.
- **One gradient** (slope, fertility, bench), plots grouped in blocks: RCBD.
- **Two crossed gradients,** with as many treatments as rows and columns: Latin square.

## By the structure of the treatments
- **One factor** (cultivars, doses): CRD, RCBD or Latin square.
- **Two or three combined factors:** A x B or A x B x C factorial.
- **A factorial plus a control outside it:** factorial + control.
- **One factor on large plots and another one inside them** (irrigation and cultivar): split-plot.
- **The same plot measured several times:** split-plot in time.
- **The same trial at several locations or years:** joint analysis.
- **An initial measurement that affects the response** (stand, initial weight): ANCOVA.

## Common mistake
**True replication x sample.** Ten plants measured on the same plot are not ten replications. Use the plot mean; otherwise the error becomes too small and false differences appear.
)M" },

{ "dic", "Designs and ANOVA", "CRD - Completely randomized design", "completely randomized one factor unequal replication crd dic", Action::Design, 0, 0, "", R"M(## When to use it
Uniform conditions, with the treatments freely randomized over all the plots.

## Table
    Treat   Value
    T1      35
    T1      19
    T2      40
    T2      35

One column per treatment is also accepted. The number of replications can differ between treatments.

## How to run it
1. Choose **CRD - Completely Randomized Design**.
2. Choose the mean comparison test and the significance level.
3. Tap **Calculate**.

## How to read it
- **Treatments with p < 0.05:** at least one mean differs from the others. See which ones in the letters of the test.
- **ns:** the trial did not show a difference. That does not prove the treatments are equal; check the smallest detectable difference in the "EFFECT SIZE AND POWER" section.

If the treatments are doses (0, 50, 100), the regression is also reported. In that case prefer the curve to the comparison of means.
)M" },

{ "dbc", "Designs and ANOVA", "RCBD - Randomized complete block design", "randomized blocks rcbd dbc block", Action::Design, 0, 1, "", R"M(## When to use it
There is a gradient in the area, and each block, uniform inside, receives every treatment once.

## Table
    Treat   Block   Value
    T1      1       9.2
    T1      2       13.4
    T2      1       21.1
    T2      2       27.0

Or one column per treatment and one row per block.

## How to run it
1. Choose **RCBD - Randomized Complete Block**.
2. Choose the mean comparison test and tap **Calculate**.

## How to read it
- **Treatments:** this is the effect of interest.
- **Significant blocks:** the local control worked, because it removed variation from the error.
- **Non-significant blocks:** keep them in the analysis anyway. The model must follow the randomization you did.

## Missing plot
Write NA as the value. DataVance estimates the plot and corrects the degrees of freedom (see "Missing plots").
)M" },

{ "dql", "Designs and ANOVA", "Latin square design", "latin square row column dql", Action::Design, 0, 2, "", R"M(## When to use it
There are two gradients at the same time (for example, slope and wind direction). The number of rows, columns and treatments is the same, and each treatment appears once in every row and in every column.

## Table
    Row     Column  Treat   Value
    1       1       T1      432
    1       2       T2      518
    2       1       T2      724

## How to run it
1. Choose **Latin Square Design**.
2. Tap **Calculate**.

## Common mistake
**Leaving out the Treat column.** Without it, DataVance assumes the standard cyclic square (no randomization) and says so in the report. Always give the treatment that was at each position.

With 3 or 4 treatments few degrees of freedom are left for the residual. The usual size is 5 to 8.
)M" },

{ "fatorial", "Designs and ANOVA", "A x B factorial", "factorial two factors interaction breakdown simple effects double", Action::Design, 0, 3, "", R"M(## When to use it
Two factors studied together, with every combination present. Choose the **CRD** or the **Blocks** version according to the randomization.

## Table
    Cultivar  Fertilizer  Rep     Value
    C1        Without     1       44
    C1        With        1       56
    C2        Without     1       25
    C2        With        1       37

In the version with blocks, use the Block column instead of Rep.

## How to read it: start with the interaction
- **Significant A x B:** the effect of one factor depends on the level of the other. Ignore the overall means and use the **breakdown** given in the report: A within each level of B and B within each level of A.
- **Non-significant A x B:** the factors act independently. Use the overall means of A and of B.

A factor with numeric levels (doses) gets a regression, within each level of the other factor when there is an interaction.

## Incomplete data
The CRD factorial accepts unequal replication; the factorial in blocks accepts missing plots (NA).
)M" },

{ "triplo", "Designs and ANOVA", "A x B x C factorial", "three-way factorial three factors triple interaction", Action::Design, 0, 7, "", R"M(## When to use it
Three factors with every combination, in a CRD or in blocks.

## Table
    Fertilizer  Dose    Cultivar  Block   Value
    Without     0       C1        1       20.9
    Without     0       C2        1       23.0
    With        0       C1        1       24.3

The factors are read from left to right as A, B and C.

## How to read it
Go from the highest interaction to the lowest:
1. **Significant A x B x C:** compare each factor within each combination of the other two.
2. **Only double interactions significant:** use the breakdown of each pair.
3. **No interaction:** use the overall means of each factor.

The report already gives the right breakdowns for your result.

> The three-factor factorial requires complete data; it does not accept missing plots.
)M" },

{ "adicional", "Designs and ANOVA", "Factorial with an additional treatment", "control additional check factorial dunnett", Action::Design, 0, 9, "", R"M(## When to use it
An A x B factorial plus a control that is not part of it. Example: 2 sources x 3 doses of N, plus a control without fertilizer.

## Table
In the rows of the control, write **Control** (or Additional, or Check) in the column of the first factor:

    Source       Dose    Block   Value
    Urea         50      1       36.7
    Urea         100     1       42.8
    Control      0       1       25.6

The value of the other factor in those rows is ignored.

## How to read it
- **Factorial vs Additional:** compares the mean of the whole factorial with that of the control.
- **Dunnett:** compares each combination with the control.
- **A, B and A x B:** read as in any factorial, without the control.

> The control does not enter the regression as dose zero. Equal replication is required, with no missing plots.
)M" },

{ "subdividida", "Designs and ANOVA", "Split-plot", "split-plot subplot main plot whole plot error a error b", Action::Design, 0, 5, "", R"M(## When to use it
One factor is hard to apply to a small area (irrigation, tillage) and goes on the whole plot. The other one is randomized over the subplots, inside each plot.

## Table
    Plot       Subplot  Block   Value
    Irrigated  C1       1       86.8
    Irrigated  C2       1       44.0
    Rainfed    C1       1       83.8

## How to read it
There are two errors, because there were two randomizations:
- **Error A:** tests the main plot factor. It has fewer degrees of freedom, so this factor is assessed with less precision.
- **Error B:** tests the subplot factor and the interaction.
- **CV(a) and CV(b):** one for each error.

With a significant interaction, the comparison between main plots within each subplot uses a pooled error, which the program calculates.

## Common mistake
**Analyzing it as a factorial.** Using a single error makes the main plot factor look more precise than it is.

> Missing plots are not accepted.
)M" },

{ "tempo", "Designs and ANOVA", "Split-plot in time and repeated measures", "repeated measures time days mauchly sphericity greenhouse geisser huynh feldt pillai wilks dates evaluations", Action::Design, 0, 11, "", R"M(## When to use it
The same plot (plant, pot, animal) was measured several times: 0, 15, 30, 45 days.

## Table
    Fertilization  Days    Block   Height
    Mineral        0       1       8.7
    Mineral        15      1       15.7
    Organic        0       1       9.1

Every plot must have been measured at every time.

## How to read it
1. **Mauchly's test (sphericity).** If p >= 0.05, use the p-values of the table.
2. **If Mauchly's test rejects,** use the corrected p: Greenhouse-Geisser, or Huynh-Feldt when epsilon is above 0.75.
3. **Multivariate tests** (Pillai, Wilks) do not depend on sphericity and serve as confirmation.
4. **Significant Treatment x Time interaction:** the treatments evolve differently. See the breakdown.
5. **Contrasts over time:** linear indicates a trend; quadratic indicates a curve.

With numeric times the regression over time is also reported.

## Chart
In the result, **Time profiles** shows one line per treatment with the standard error.
)M" },

{ "conjunta", "Designs and ANOVA", "Joint analysis of locations or years", "locations years seasons environments joint combined groups of experiments genotype environment", Action::Design, 0, 13, "", R"M(## When to use it
The same trial, with the same treatments and the same number of blocks, was repeated at several locations, years or seasons.

## Table
    Location   Cultivar  Block   Yield
    Rio Verde  BRS 7280  1       54.5
    Jatai      BRS 7280  1       59.1

## How to read it
1. **Individual analyses:** the result of each location.
2. **Homogeneity of the residuals:** the ratio between the largest and the smallest residual MS should be at most 7. Above that, analyze the locations separately or in similar groups.
3. **Significant Locations x Treatments:** the best cultivar changes with the location. Recommend by location, using the breakdown.
4. **Non-significant:** the recommendation can be general.

The table takes the locations as fixed. Right below it comes the F with **random locations**, suitable when they are a sample of a larger region and the conclusion applies to that region.

> Missing plots are not accepted.
)M" },

{ "ancova", "Designs and ANOVA", "ANCOVA - Analysis of covariance", "covariate covariance stand initial weight adjusted means", Action::Design, 0, 15, "", R"M(## When to use it
A measurement that does not depend on the treatment helps to explain the response: initial stand, initial weight of the animal, fertility of the plot. The ANCOVA discounts that effect and compares the treatments under equal conditions.

## Table
    Hybrid   Block   Stand    Yield
    AG 8088  1       46       7778
    AG 8088  2       54       9117
    DKB 390  1       44       8564

The covariate is the first numeric column after the factors, or the one with a name such as Cov, Stand or Initial.

## How to read it
1. **Covariate:** if significant, it was worth using. The relative efficiency shows the gain over the ordinary analysis.
2. **Parallel lines:** this test must **not** be significant. If it is, the effect of the covariate changes with the treatment and the adjusted means are not valid.
3. **Covariate x treatments:** if the treatment affected the covariate, adjusting for it may hide the effect of the treatment itself.
4. **Adjusted means:** these are the ones you compare and publish. The letters come from Tukey's test.

## Common mistake
**A covariate measured after the treatment took effect.** The final stand may have changed because of the treatment; use the initial one.
)M" },

{ "perdidas", "Designs and ANOVA", "Missing plots", "na missing lost unbalanced empty dead plot", Action::None, 0, -1, "", R"M(## How to enter them
Keep the row in the table and write **NA** (or leave it empty) as the value.

    Treat   Block   Value
    T1      1       9.2
    T1      2       NA

Never write zero for a missing plot. Zero is a measurement: it says that the yield was null.

## What DataVance does
- **CRD:** ignores the plot; the treatment has fewer replications.
- **RCBD, Latin square and factorial in blocks:** estimates the value by least squares, removes 1 residual degree of freedom per plot and tests each effect with adjusted SS. The means are also adjusted.
- **CRD factorial:** accepts unequal replication.
- **ANCOVA:** uses only the complete plots.

## Where they are not accepted
Three-factor factorial, factorial + control, split-plots (also in time) and joint analysis. The program warns you. Friedman and Cochran also require complete blocks.

> With adjusted SS, the rows of the table do not add up to the total. This is expected.
)M" },

{ "doses", "Designs and ANOVA", "Regression on treatments (doses)", "dose doses levels quantitative linear quadratic deviations regression anova", Action::Data, 0, 1, R"M(# EXAMPLE N doses in blocks (fictitious data)
Dose	Block	Yield
0	1	3.1
0	2	3.6
0	3	2.7
0	4	3.3
50	1	4.4
50	2	5.1
50	3	4.6
50	4	4.5
100	1	5.9
100	2	5.6
100	3	5.3
100	4	6.1
150	1	5.7
150	2	6.5
150	3	5.9
150	4	6.2
200	1	6.0
200	2	5.9
200	3	5.3
200	4	5.8
)M", R"M(## When to use it
The treatments are quantities: fertilizer doses, irrigation depths, dates. What matters is the response curve, not which dose differs from which.

## How to do it
1. Write the levels as **numbers** in the Dose or Treat column (0, 50, 100), without the unit.
2. Leave "Regression" on **Automatic** and run the ANOVA.

## How to read it
The treatment SS is split into linear, quadratic and cubic effects and deviations from regression.
- The recommended model is the one with the **lowest significant degree and non-significant deviations**.
- **Significant deviations:** the curve does not yet describe the data well.
- **Quadratic:** the report gives the dose of the maximum (or of the minimum).

The curve appears in the result of the ANOVA.

## Common mistakes
- **Unit next to the number.** "50 kg" is read as text and there is no regression.
- **Extrapolating.** The equation only holds between the lowest and the highest dose tested.
)M" },

{ "medias", "Comparing means", "Mean comparison tests: which one to use", "tukey scott-knott duncan dunnett snk bonferroni scheffé games-howell waller t test lsd hsd letters comparison", Action::AfterAnova, 1, 0, "", R"M(The test comes together with the ANOVA. In the Mean Comparisons section you change the test without running the ANOVA again.

## Which one to choose
- **Tukey:** compares all the means with each other. It is the safest choice for most trials.
- **Scott-Knott:** many treatments (cultivars, progenies). It forms groups without overlapping letters.
- **Dunnett:** compares each treatment only with the control. Enter its number in "Control".
- **SNK and Duncan:** find more differences than Tukey, with a higher risk of a false difference.
- **t test (LSD):** the most liberal one. Keep it for a few planned comparisons, after a significant F.
- **Bonferroni:** a few planned comparisons, with strict control.
- **Scheffé:** protects any contrast; it is the most conservative one.
- **Games-Howell:** CRD with unequal variances.
- **Waller-Duncan:** a Bayesian alternative that takes the treatment F into account.

## How to read the letters
Means with **at least one letter in common do not differ** from each other.

    T2   45.2   a
    T3   41.8   ab
    T1   36.4   b

T2 and T1 differ. T3 does not differ from either of them.

## Common mistakes
- **Running several tests and keeping the "best" one.** Choose the test before seeing the data and name it in the paper.
- **Comparing doses with letters.** For quantitative treatments, use the regression.
)M" },

{ "contrastes", "Comparing means", "Contrasts between groups of means", "contrast orthogonal groups coefficients scheffé vs", Action::AfterAnova, 1, -1, "", R"M(## When to use it
When the question is about groups: control against fertilized, organic against mineral.

## How to do it
1. In the ANOVA, open **More options**.
2. Write one contrast per line.
3. Tap **Calculate**.

    Control vs fertilized: T1 vs T2 T3 T4
    T2 vs T3 T4
    Linear: -3 -1 1 3

- Before the colon goes a name, which is optional.
- The groups use the names or the numbers of the treatments. If the names have spaces, separate them with commas: BRS 1, BRS 2 vs Check.
- You can also give the coefficients, one per treatment, adding up to zero.

## How to read it
- **Estimate:** mean of the first group minus mean of the second.
- **p:** for contrasts planned before the trial.
- **Scheffé's p:** for contrasts you thought of after seeing the means.
- **Orthogonality:** with t - 1 orthogonal contrasts, the sum of the SS equals the Treatment SS.

> It does not apply to split-plots (there are two residuals) or to the ANCOVA.
)M" },

{ "planejar", "Comparing means", "How many replications to use", "power planning sample size replications needed difference detect", Action::AfterAnova, 1, -1, "", R"M(## When to use it
Before setting up a trial, to know how many replications detect the difference that matters in practice.

## How to do it
1. Use the data of a similar trial, in a CRD, RCBD or factorial. The expected error comes from it.
2. In the ANOVA, open **More options** and enter the difference to detect, in % of the mean.
3. Choose the power. The usual value is 80%.
4. Tap **Calculate**.

## How to read it
The table goes from 2 to 20 replications and marks the minimum needed. **Power of 80%** means that, if the difference exists, 8 out of 10 trials like that one detect it.

## Tip
If the number is too high, reduce the error (more uniform plots, well-made blocks) or accept detecting only larger differences. Doubling the precision takes about four times as many replications.
)M" },

{ "regressao", "Other analyses", "Polynomial regression", "regression linear quadratic cubic equation r2 maximum point curve", Action::Data, 2, 1, R"M(# EXAMPLE response to doses (fictitious data)
Dose	Yield
0	3.1
0	3.4
50	4.6
50	4.9
100	5.7
100	5.9
150	5.9
150	6.3
200	5.8
200	6.0
)M", R"M(## When to use it
To describe Y as a function of X: yield by dose, height by age.

## Table
    Dose    Yield
    0       3.1
    50      4.6
    100     5.7

The first numeric column is X and the second one is Y. Put the replications on separate rows.

## How to run it
1. In **Regression and Curves**, choose the degree (1st to 4th).
2. Tap **Calculate**.

## How to read it
- **p of the regression:** shows whether the curve explains part of the variation.
- **t of each coefficient:** if the one of the highest degree is not significant, try a lower degree.
- **R²:** fraction of the variation explained. It always rises with the degree, so it cannot be used alone to choose; compare the adjusted R².
- **Critical point (2nd degree):** the X of the maximum or of the minimum.

## Common mistake
**Too high a degree.** A 4th degree polynomial with 5 doses goes through every mean and describes nothing. Stay with the lowest degree that makes sense.

> If the trial has a design, prefer the regression inside the ANOVA, which uses the error of the experiment.
)M" },

{ "naolinear", "Other analyses", "Nonlinear regression and plateau", "mitscherlich logistic gompertz plateau growth aic nonlinear", Action::Data, 2, 9, R"M(# EXAMPLE plant growth (fictitious data)
Days	Height
0	4
0	5
10	9
10	11
20	22
20	25
30	46
30	50
40	70
40	73
50	84
50	88
60	91
60	94
70	94
70	96
)M", R"M(## Which model to use
- **Mitscherlich:** response to doses that grows less and less up to a ceiling.
- **Logistic:** symmetric S-shaped growth (height, mass, leaf area).
- **Gompertz:** S-shaped growth that speeds up early and slows down gradually.
- **Linear-plateau and quadratic-plateau:** the response rises and then stops. The start of the plateau is the dose that is enough.
- **Compare all models (AIC):** fits seven models and sorts them from best to worst.

## How to run it
1. Build the table with X and Y, as in the polynomial regression.
2. Choose the model and tap **Calculate**. The program finds the starting values.

## How to read it
- **Parameters:** with standard error and p. The interpretation is written in the report (ceiling, dose for 95% of the maximum, inflection point, start of the plateau).
- **AIC:** lower is better. A difference below 2 is a tie; keep the simplest model or the one that makes biological sense.

## If the model does not fit
The data may not have its shape. A plateau, for example, is only accepted if it starts within the tested doses.
)M" },

{ "correlacao", "Other analyses", "Correlation and heat map", "correlation pearson spearman matrix heat map heatmap holm fdr", Action::Data, 5, -2, R"M(# EXAMPLE maize: 5 variables in 12 plots (fictitious data)
Height	Diameter	Ears	Yield	Lodging
171	17.1	10	59.0	2
180	17.8	9	56.7	4
160	15.7	9	53.2	5
198	18.6	10	63.0	5
166	15.3	9	56.9	3
189	19.7	10	58.9	5
165	15.5	8	53.0	4
180	16.0	12	64.8	3
193	20.4	8	62.4	4
170	18.1	10	59.9	1
185	19.4	10	64.4	2
157	15.6	8	52.8	5
)M", R"M(## Two variables
In **Regression**, the Pearson correlation comes with the curve and uses the first two numeric columns.

## Several variables
1. Build the table with one variable per column and one observation per row.
2. In **Multivariate Analysis**, choose the type and the adjustment of p.
3. Tap **Calculate**. The heat map appears in the result.

- **Pearson:** straight-line relationship.
- **Spearman:** relationship that only rises or only falls, even if curved. It resists extreme values better and works for scores.
- **Holm adjustment:** use it with many variables. With 10 variables there are 45 pairs, and about 2 would be significant by chance.

## How to read it
- **r** goes from -1 to 1. The sign is the direction and the size is the strength.
- A small **p** says that the correlation is not zero; it does not say that it is strong. Look at r and at the confidence interval.

## Common mistakes
- **Concluding cause.** Two variables can rise together because of a third one.
- **Mixing very different treatments.** The correlation may reflect only the difference between them.
)M" },

{ "naoparam", "Other analyses", "Nonparametric tests", "kruskal-wallis mann-whitney friedman cochran bartlett dunn ranks scores", Action::Data, 3, 0, R"M(# EXAMPLE disease severity scores, 1 to 9 (fictitious data)
Treat	Score
Control	8
Control	9
Control	7
Control	8
Control	9
Fungicide A	3
Fungicide A	4
Fungicide A	2
Fungicide A	3
Fungicide A	5
Fungicide B	5
Fungicide B	6
Fungicide B	4
Fungicide B	6
Fungicide B	7
)M", R"M(## When to use it
The response is a score or a scale, or the residuals are not normal even after transforming.

## Which test
- **Mann-Whitney:** 2 independent groups.
- **Kruskal-Wallis:** 3 or more independent groups (equivalent to the CRD). It includes Dunn's comparisons.
- **Friedman:** treatments in blocks (equivalent to the RCBD). It requires complete blocks.
- **Cochran's Q:** yes or no response (1 or 0) in blocks.
- **Bartlett:** does not compare means; it tests whether the variances are equal.

## Table
    Treat         Score
    Control       8
    Fungicide A   3

For Friedman and Cochran include the Block column.

## How to read it
- **p < 0.05:** at least one group differs. In Dunn's comparisons, use the **adjusted p** to know which one.
- These tests compare **ranks**. In the text, present medians or mean ranks.

## Common mistake
**Switching tests until one is significant.** Decide beforehand, by the type of data.
)M" },

{ "descritiva", "Other analyses", "Descriptive statistics and normality", "mean median standard deviation cv skewness kurtosis shapiro-wilk lilliefors kolmogorov normality", Action::Data, 4, -1, R"M(# EXAMPLE fruit mass, in g (fictitious data)
Mass
152
148
160
155
149
171
158
162
150
157
165
154
)M", R"M(## What you get
- **Descriptive statistics:** mean, median, quartiles, variance, standard deviation, standard error, CV, skewness and kurtosis of each column.
- **Shapiro-Wilk:** the recommended normality test. It accepts 3 to 2000 values.
- **Lilliefors:** an alternative to Shapiro-Wilk. It has less power.

## Standard deviation or standard error?
- **Standard deviation:** how much the observations vary among themselves.
- **Standard error:** how precise the mean is. It is always smaller.

Always say which of the two is in the text and in the bars of the chart.

## How to read normality
**p >= 0.05:** there is no evidence against normality. **p < 0.05:** the data depart from the normal distribution.

## Common mistake
**Testing the raw data of an experiment.** The ANOVA asks for normality of the **residuals**. Data from treatments with different means may look non-normal without any problem at all. Use the test that already comes in the ANOVA report.
)M" },

{ "pca", "Other analyses", "Principal components (PCA)", "pca eigenvalues eigenvectors scree components multivariate loadings scores", Action::Data, 5, 0, R"M(# EXAMPLE maize: 4 variables in 12 plots (fictitious data)
Height	Diameter	Ears	Yield
171	17.1	10	59.0
180	17.8	9	56.7
160	15.7	9	53.2
198	18.6	10	63.0
166	15.3	9	56.9
189	19.7	10	58.9
165	15.5	8	53.0
180	16.0	12	64.8
193	20.4	8	62.4
170	18.1	10	59.9
185	19.4	10	64.4
157	15.6	8	52.8
)M", R"M(## When to use it
There are many correlated variables and you want to summarize them in a few axes.

## How to run it
1. Build the table with one variable per column and one observation per row. Rows with a missing value are left out.
2. Choose the matrix:
- **Correlation:** variables in different units (cm, g, %). This is the most common case.
- **Covariance:** all in the same unit and with similar variation.
3. Tap **Calculate**.

## How to read it
- **Variance explained:** how much each component summarizes. It is usual to keep those that add up to 70 to 80%, or those with an eigenvalue above 1 in the correlation matrix.
- **Loadings:** the link between each variable and the component. High loadings show what the axis represents.
- **Scores:** the position of each observation on the axes.
- **Scree plot:** look for the "elbow" of the curve.

> The PCA describes the data. It does not test whether treatments differ.
)M" },

{ "ahp", "Other analyses", "AHP (decision by criteria)", "ahp saaty decision criteria consistency weights", Action::Go, 5, -1, "", R"M(AHP, by Saaty, turns pairwise comparisons between criteria into weights. It is used for decisions, such as choosing an area or a supplier.

## How to build the matrix
Write a square matrix with 2 to 10 criteria. Each value says how much more important the criterion of the row is than the one of the column, on the scale from 1 (equal) to 9 (extremely more).

    -        Price   Time    Warranty
    Price    1       3       5
    Time     -       1       3
    Warranty -       -       1

- Filling above the diagonal is enough. The "-" becomes the inverse of the opposite comparison.
- Fractions are accepted: 1/3.

## How to read it
- **Priorities:** the weight of each criterion. They add up to 100%.
- **Consistency ratio (CR):** up to 0.10 the comparisons are coherent. Above that, review them.
)M" },

{ "leranova", "Interpreting the results", "How to read the ANOVA table", "anova table df ss ms f cv coefficient of variation residual significant asterisk", Action::Design, -1, 1, "", R"M(## The columns
- **DF:** degrees of freedom. For treatments, it is their number minus 1.
- **SS:** sum of squares, the variation attributed to each source.
- **MS:** SS divided by the DF.
- **F:** MS of the source divided by the residual MS. Near 1, there is no sign of an effect.
- **p-value:** see the topic "What the p-value says".

## The symbols
- ** : p < 0.01
- * : p between 0.01 and 0.05
- ns: not significant, p >= 0.05

## Residual and CV
The residual MS is the experimental error. The **CV%** is that error in relation to the mean, and it only makes sense when compared with trials of the same crop and the same variable. As an order of magnitude in the field: up to 10% is low, 10 to 20% is medium, 20 to 30% is high and above 30% is very high. Counts of insects and weeds usually go beyond that.

## After the table
1. Check the assumptions.
2. In a factorial, look at the interaction first.
3. Look at the size of the differences between the means, not only at the letters.
)M" },

{ "pvalor", "Interpreting the results", "What the p-value says (and what it does not)", "p-value significance alpha hypothesis type i error not significant", Action::None, -1, -1, "", R"M(The p-value is the chance of a difference equal to or larger than the observed one **if the treatments were equal**. The smaller it is, the less the data agree with the idea of equality.

## What it does not say
- **It is not** the chance that the treatments are equal.
- **It does not measure** the size of the effect. With many replications, an unimportant difference can have a small p.
- **A high p does not prove equality.** There may have been too few replications.
- **0.049 and 0.051 are practically the same evidence.** The 5% limit is a convention.

## Example
Two cultivars differ by 15 kg/ha, in 3850, with p = 0.03. The difference is significant, but it represents 0.4% of the yield and hardly pays for changing the seed.

## What to write in the paper
Report the mean, the measure of error, the test, the significance level and p. Example: "The means differed by Tukey's test at 5% (F = 5.57; p = 0.008)".

Avoid "trend towards significance" and write "no difference was detected" instead of "the treatments are equal".
)M" },

{ "pressupostos", "Interpreting the results", "Assumptions of the ANOVA", "normality homogeneity homoscedasticity bartlett levene residuals outlier q-q plot qq-plot independence", Action::Design, -1, 1, "", R"M(The report checks the assumptions right after the table.

## What is tested
- **Normality of the residuals (Shapiro-Wilk):** p >= 0.05 is what you want.
- **Equal variances (Bartlett and Levene):** p >= 0.05 is what you want. Bartlett is sensitive to non-normality; if the two disagree, trust Levene.
- **Outliers:** standardized residual outside -3 to +3.

## The charts are worth as much as the tests
- **Residuals vs fitted:** the points should form a band without a pattern. A funnel indicates a variance that grows with the mean.
- **Q-Q plot:** the points should follow the line.

## If it fails
1. Look for typing errors in the outliers. Only remove a value if there is a technical reason, and say so in the paper.
2. See the Box-Cox suggestion, transform and run it again.
3. If only the variances are unequal in the CRD, compare the means with Games-Howell.
4. If nothing works, use a nonparametric test.

**No test guarantees independence.** It comes from randomizing the plots.
)M" },

{ "efeito", "Interpreting the results", "Effect size and power", "eta omega cohen power effect size detectable difference", Action::Design, -1, 1, "", R"M(The "EFFECT SIZE AND POWER" section comes with every ANOVA and answers how much the treatment matters.

- **Eta²:** fraction of the total variation explained by the effect.
- **Partial eta²:** the same idea, against the error that tests the effect. This is what SPSS reports.
- **Partial omega²:** corrects the exaggeration of eta² in small trials. It is the best one to publish.
- **Cohen's f:** 0.10 is small, 0.25 is medium and 0.40 is large. These limits came from the behavioral sciences; in agricultural trials, high values are common.
- **Observed power:** it only repeats the p-value on another scale. Do not use it to justify a non-significant result.

## The most useful sentence
At the end of the section comes the **smallest detectable difference** with 80% power, as a value and in % of the mean. If it is 25% and you expected 10%, the trial had no way of showing the effect. For the next one, see "How many replications to use".
)M" },

{ "graficos", "Charts and export", "Charts", "chart bars standard error colors png svg pdf dpi title axis graph", Action::AfterAnova, 7, 0, "", R"M(The charts come with the result of each analysis. Tap the share button of a chart to send it as PNG.

## Types
- **Bars of means:** with the standard error and the letters of the test.
- **Interaction and time profiles:** one line per level of the factor.
- **Regression curve:** after the regression or an ANOVA with rates.
- **Residuals × fitted and Q-Q:** assumptions of the ANOVA.
- **Scree plot and scores:** after the PCA.
- **Heat map:** after the correlation matrix.
- **Field layout:** the map of the area.

> State in the caption that the error bars show the standard error of the mean.
)M" },

{ "exportar", "Charts and export", "Take the report to Word", "word docx html txt copy export report table", Action::AfterAnova, 0, -2, "", R"M(The buttons are in the **Full report** card, at the end of the result.

- **Word:** creates a .docx with the tables already as Word tables. The charts go separately, as PNG.
- **Text:** sends the report by e-mail or message. When pasting into Word, use the **Consolas** font; in another font the columns lose their alignment.

## How to cite DataVance
"The analyses were performed with DataVance (DUARTE, 2026), available at https://github.com/LucasCoutoDuarte/DataVance-mobile."

In the reference list:

DUARTE, L. C. **DataVance**: software for experimental statistics. 2026. Available at: https://github.com/LucasCoutoDuarte/DataVance-mobile.
)M" },

{ "croqui", "Planning the trial", "Field layout and randomization", "field map layout randomization random field book seed plots", Action::Go, 8, -1, "", R"M(## What it is for
It randomizes the treatments over the plots **before** the trial is set up, and builds the map of the area and the field book.

## How to do it
1. Choose the design.
2. Write the treatments separated by semicolons. The name of the factor goes before the colon:

    Cultivar: BRS 1; BRS 2; IAC 3; Check

If you write only a number (5), you get T1 to T5.
3. Enter the replications or the blocks and tap **Randomize**.

## What you get
- The map of the area, with the number and the treatment of each plot.
- The field book, with the column of values left blank.
- The R command that repeats the same randomization.

**Take to the ANOVA** opens the table in the ANOVA, with the design already selected. After the harvest, just type the values and calculate.

> Write down the **seed** in your protocol: the same seed always produces the same layout.
)M" },

{ "assistente", "AI Assistant", "AI Assistant (optional)", "ai artificial intelligence chatgpt gemini lm studio ollama llm model api key cloud local interpret write", Action::Go, 10, -1, "", R"M(The assistant is optional. It reads the report of the last analysis and writes a text about it. DataVance always does the calculations: the AI computes nothing and changes no result.

## How to use it
1. Run the analysis, for example the ANOVA.
2. Open the **Assistant** tab and choose the action.
3. If you wish, give the context, such as the crop and the unit of the variable.
4. Tap **Send**.

## Actions
- **Interpret:** explains the F, the p-value, the CV% and the letters.
- **Write for a paper:** writes paragraphs for Results and Discussion.
- **Assumptions:** comments on normality, variances and outliers.
- **Free question:** answers a question about the report.

## AI on your computer
The report does not leave your network. The connection is not encrypted, so use it only on a network you trust; the app asks for confirmation each time it is opened. On the computer, open LM Studio or Ollama with a downloaded model and allow access from the local network. In the app, under **Settings**, use the address of the computer on the Wi-Fi network, for example http://192.168.0.10:1234/v1.

## AI in the cloud
OpenAI, Google Gemini, Groq, DeepSeek and OpenRouter require an API key, created on the site of the provider, and may charge for use. The report, the context and the question are sent over the internet. The app asks for your permission the first time it uses each server. The key is stored encrypted on the phone.

## Check before using
DataVance compares the numbers of the text with those of the report and lists the ones it did not find. This does not guarantee that the right number is in the right place, or that the explanation is correct. Read everything with the report at hand.

> Many journals ask authors to declare the use of AI in writing. Check the rules of the journal.
)M" },

{ "problemas", "Support", "Common problems", "error does not work missing column message problem help", Action::None, -1, -1, "", R"M(## "Missing column ..."
The program did not find the factor. Check that the first row has the names and that they are in the list of "How to build the data table".

## "No numeric response column was found"
Some value of the response was read as text. Look for units ("12 kg"), letters, spaces or two separators in the same number. For a plot without a value, use NA.

## The number of treatments is wrong
The same treatment was written in different ways: "T1" and "t1", or "Mineral" and "Minerals". See the levels in HOW THE DATA WERE READ.

## The ANOVA analyzed the wrong column
It uses the first numeric column after the factors. Change the order of the columns.

## The regression did not come out in the ANOVA
The levels must be numbers only and the "Regression" option must be on Automatic.

## The file does not open
.xlsx, .csv and .txt are accepted. Save other formats as one of these. Password-protected sheets do not open.

## The results differ from those of another program
First compare the design, the transformation and the missing plots. With unbalanced data, the type of sum of squares also changes the result: DataVance uses type II.
)M" },

{ "limites", "Support", "What DataVance does not do", "limitations limits does not reml blup ammi gge biplot", Action::None, -1, -1, "", R"M(This version does not have:
- Mixed models (REML/BLUP) and variance components.
- Genetic parameters, divergence, path analysis and stability (AMMI, GGE).
- Lattices and augmented blocks.
- Split-plots with missing plots.
- ANCOVA in factorials or split-plots.
- PCA biplot and clustering (dendrogram).
- Response surface and multiple regression.
- Models for counts or proportions (GLM: Poisson, binomial).

For these cases, use R or another program.

DataVance Mobile runs on Android 8 or newer. It works without the internet. The connection is used only to save to Google Drive or for the AI assistant.
)M" },

{ "glossario", "Support", "Glossary", "terms definition meaning concepts", Action::None, -1, -1, "", R"M(- **Alpha:** accepted risk of pointing out a difference that does not exist. The usual value is 5%.
- **Block:** group of similar plots that receives every treatment.
- **Breakdown:** study of one factor within each level of another one (simple effects).
- **Contrast:** comparison between means or groups of means, with coefficients that add up to zero.
- **Control:** reference treatment.
- **Covariate:** auxiliary measurement used to correct the response.
- **CV%:** standard deviation of the residual in % of the mean.
- **DF:** degrees of freedom.
- **Factor:** what is varied on purpose (cultivar, dose). Its values are the levels.
- **HSD and LSD:** the smallest difference that the test points out; HSD in Tukey's test and LSD in Fisher's.
- **Interaction:** when the effect of one factor depends on the level of the other.
- **Plot:** unit that receives a treatment.
- **Power:** chance of detecting a difference that exists.
- **Randomization:** random allocation of the treatments to the plots.
- **Replication:** different plots with the same treatment.
- **Residual:** what the model does not explain; observed minus fitted.
- **Sphericity:** condition on the measurements repeated over time, tested by Mauchly's test.
- **Standard error:** measure of the precision of a mean.
- **Type I error:** pointing out a difference that does not exist.
- **Type II error:** not detecting a difference that exists.
- **95% CI:** confidence interval; the range of values compatible with the data.
)M" },

{ "sobre", "Support", "About DataVance", "version license author mit credits validation", Action::None, -1, -1, "", R"M(**DataVance** is an experimental statistics program for Windows and Android, with interface, reports and manual in Portuguese, English and Spanish.

- **Author:** Lucas Couto Duarte
- **License:** MIT. It is free to use, also commercially, as long as the authorship notice is kept.
- **Source code:** https://github.com/LucasCoutoDuarte/DataVance-mobile

## Validation
The calculations were checked against R 4.6.2: ANOVAs, mean comparisons, regressions, ANCOVA, repeated measures, correlations and nonparametric tests. A suite of automatic tests repeats the check for every new version.

## Warranty
The program is provided without warranties, as the license says. You are the one who signs the work: check how the data were read and judge whether the result makes sense.

## Found an error?
Open an *issue* on GitHub with the data, what you did and what you expected to see.
)M" },

    };
    return T;
}

} // namespace manual
} // namespace datavance
