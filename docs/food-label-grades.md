# Eisen’s food label check (v2)

## Review decision

The letter is an experimental, transparent Eisen convention, not a medical assessment,
Nutri-Score or Yuka. The original three-nutrient check could give A to sugar-free confectionery,
even when much of its weight was added polyols. It also could not distinguish a minimally
processed label from a similarly low-sugar/saturated-fat/salt product with sweeteners or a known
NOVA 4 classification. Keep the existing concentration score as a base, but distinguish
the following available context:

| Evidence | Rule (minimum points, not additive) |
| --- | --- |
| Declared polyols > 10 g per 100 g/ml | At best C (2 points) |
| Explicit sweetener ingredient or recognised OFF additive tag | At best B (1 point) |
| Reported NOVA group 4 | At best B (1 point) |
| Collagen or gelatin ingredient | Display a protein-source caveat only |

Final points = maximum of the original nutrient sum and each applicable floor. A penalty is not
a toxicity finding or a judgment on a whole diet. The 10 g threshold takes inspiration from
[EU Regulation 1169/2011 Annex III](https://eur-lex.europa.eu/eli/reg/2011/1169/oj/eng)
(the actual mandatory warning concerns more than 10% **added** polyols by mass); the grade floor
is Eisen's choice, not a statutory health grade. Here it uses declared concentration, including
100 ml for drink labels. The sweetener cap is a cautious preference rather than a safety judgment;
[WHO's conditional weight-control guidance](https://www.who.int/news/item/15-05-2023-who-advises-not-to-use-non-sugar-sweeteners-for-weight-control-in-newly-released-guideline)
addresses non-sugar sweeteners, not polyols. NOVA is a processing classification, not a food-specific
risk estimate. Ingredient/additive counts alone do not change the grade. Do not treat unknown
optional values as zero or as proof of absence. A letter with incomplete context is explicitly
limited; missing any of the original three nutrients still means no grade.
No protein bonus or deduction is based on guessed amino acid composition or ingredient proportions:
collagen/gelatin is a source caveat, informed by [a whey versus collagen training study](https://pubmed.ncbi.nlm.nih.gov/35042187/).
Fibre, energy density, protein quality and individual dietary needs are not comprehensively scored.
Compare similar products.

A manufacturer check verifies inputs, never awards bonus points. Portion changes update grams and
calories independently of the letter. The reviewed German Sportness Protein Fruit Gums label
(barcode 4066447893229, [dm](https://www.dm.de/p/d/3066256/sportness-protein-fruit-gums),
checked 27 December 2026) reports sugars <0.5, saturated fat <0.1, salt 0.24 and polyols 53 g per
100 g; the TSV stores conservative upper bounds for the first two. Maltitol/sucralose and
collagen/gelatin are declared. Its original nutrient points are 0 and its new grade is C,
with the same rule applying to every labelled product. No additional nutritional quantities are
invented, and the manufacturer record does not override the food's calorie or macro data.

## Reproducing the result

Concentration cutoffs come from [UK front-of-pack guidance, tables 2 and 3](https://assets.publishing.service.gov.uk/media/69b3f02a9d8b52961a62b3c7/fop-guidance_0.pdf#page=20). This is a subset of that guidance. The UK scheme also considers total fat and portion size. Eisen chooses the following points and letters.

| Grams per 100 | Food low ≤ | Food high > | Drink low ≤ | Drink high > |
| --- | ---: | ---: | ---: | ---: |
| Total sugars | 5 | 22.5 | 2.5 | 11.25 |
| Saturated fat | 1.5 | 5 | 0.75 | 2.5 |
| Salt | 0.3 | 1.5 | 0.3 | 0.75 |

Each low value adds 0 points, medium adds 1 and high adds 4. A = 0, B = 1, C = 2–3, D = 4–5 and E = 6 or more. A single high value therefore gives at most D. Calculations precede display rounding. No letter for a missing input, beer, wine or spirits. Reported zero is valid.

## Where the numbers come from

[labels.tsv](../apps/android/app/src/main/assets/foods/labels.tsv) is a December 2026 snapshot of inputs keyed by FoodData Central ID or exact barcode. Pictures and brand names cannot identify recipes. There are 279 built-in rows and 72 barcode rows. Of these, 313 have automatic grades, 4 use checked manufacturer labels, 29 lack data and 5 are excluded. The optional four trailing TSV fields are polyols, sweeteners (1/0), collagen/gelatin (1/0) and NOVA group; absent or '-' means unknown. Old eight-column rows remain readable. Stored grades never enter the diary. A full scanned product can supply newer information.

- [USDA FoodData Central](https://fdc.nal.usda.gov/download-datasets/) SR Legacy April 2018 and Foundation April 2026. Match the IDs in plain.json. Nutrients 2000 or 1063 supply total sugars, 1258 saturated fat, and 1093 sodium in mg. [Salt equivalent](https://www.food.gov.uk/sites/default/files/media/document/qanda-nutritionalrequirementsof11692011.pdf#page=2) in grams is sodium in mg × 0.0025. For drinks, the built-in catalogue approximates 100 ml by 100 g. Cream, soy sauce, lemon juice and canned coconut milk use the food thresholds.
- Product values and counts from [Open Food Facts contributors](https://world.openfoodfacts.org/) under [ODbL](https://opendatacommons.org/licenses/odbl/1-0/). The labels.tsv database is available under ODbL. Match the barcode from the package icon table to the v2 product. Use sugars_100g, saturated-fat_100g, salt_100g, ingredients_n and additives_n. A dash means unknown. Keep a single set of scoring inputs per product. Read declared polyols_100g, explicit sweetener tags/names, collagen/gelatin ingredients and NOVA group when available. Do not fabricate missing quantities or classifications. Display available context alongside the score. Counts may differ from the pack.
- The reviewed German labels are [Andechser](https://www.andechser-natur.de/de/bio-produkte/bio-skyr-natur-fettfrei-400g), [Alnatura](https://www.alnatura.de/produkte/eiweissbrot-200337) and [Toffifee](https://www.toffifee.de/de/ueber-toffifee). For example, Toffifee’s manufacturer lists 48.7 g sugars, 12.7 g saturated fat and 0.24 g salt, slightly different from the community record. Both sets give E.

A score request only copies the preview when explicitly requested. It includes a name, optional barcode, optional note, current grade and available scoring inputs/context, and a built-in ID when applicable. It never includes diary entries. To update a reviewed product, check the exact market, barcode and formulation against its manufacturer, record the source and inputs, and run FoodLabelTest and the screen tests. Keep the same thresholds for automatic and checked labels.
