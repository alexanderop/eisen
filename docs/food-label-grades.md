# Eisen’s three-nutrient check

## Review decision

Use the letter only for sugars, saturated fat and salt. The proposed overall product rating failed a simple check. The caramel pudding with barcode 4002971243901 scores A at 4 g sugars, 1 g saturated fat and 0.2 g salt per 100 g, while the database lists 13 ingredients and 7 additives. This is possible because the letter answers only how those three concentrations compare with the bands below. It says nothing about whether the pudding is a better choice than plain skyr. Neither the length of a list nor the number of additives establishes a health risk. Do not assign arbitrary safety penalties to them.

The screen names the three nutrients alongside the letter, keeps ingredient and additive counts separate, and explains the limitations. A manufacturer check verifies inputs, never awards bonus points. Compare similar products. Portion changes update grams and calories independently of a product’s letter. The letter is an experimental Eisen convention, independent of Nutri-Score and Yuka.

## Reproducing the result

Concentration cutoffs come from [UK front-of-pack guidance, tables 2 and 3](https://assets.publishing.service.gov.uk/media/69b3f02a9d8b52961a62b3c7/fop-guidance_0.pdf#page=20). This is a subset of that guidance. The UK scheme also considers total fat and portion size. Eisen chooses the following points and letters.

| Grams per 100 | Food low ≤ | Food high > | Drink low ≤ | Drink high > |
| --- | ---: | ---: | ---: | ---: |
| Total sugars | 5 | 22.5 | 2.5 | 11.25 |
| Saturated fat | 1.5 | 5 | 0.75 | 2.5 |
| Salt | 0.3 | 1.5 | 0.3 | 0.75 |

Each low value adds 0 points, medium adds 1 and high adds 4. A = 0, B = 1, C = 2–3, D = 4–5 and E = 6 or more. A single high value therefore gives at most D. Calculations precede display rounding. No letter for a missing input, beer, wine or spirits. Reported zero is valid.

## Where the numbers come from

[labels.tsv](../apps/android/app/src/main/assets/foods/labels.tsv) is a December 2026 snapshot of inputs keyed by FoodData Central ID or exact barcode. Pictures and brand names cannot identify recipes. There are 279 built-in rows and 71 barcode rows. Of these, 313 have automatic grades, 3 use checked manufacturer labels, 29 lack data and 5 are excluded. Stored grades never enter the diary. A full scanned product can supply newer information.

- [USDA FoodData Central](https://fdc.nal.usda.gov/download-datasets/) SR Legacy April 2018 and Foundation April 2026. Match the IDs in plain.json. Nutrients 2000 or 1063 supply total sugars, 1258 saturated fat, and 1093 sodium in mg. [Salt equivalent](https://www.food.gov.uk/sites/default/files/media/document/qanda-nutritionalrequirementsof11692011.pdf#page=2) in grams is sodium in mg × 0.0025. For drinks, the built-in catalogue approximates 100 ml by 100 g. Cream, soy sauce, lemon juice and canned coconut milk use the food thresholds.
- Product values and counts from [Open Food Facts contributors](https://world.openfoodfacts.org/) under [ODbL](https://opendatacommons.org/licenses/odbl/1-0/). The labels.tsv database is available under ODbL. Match the barcode from the package icon table to the v2 product. Use sugars_100g, saturated-fat_100g, salt_100g, ingredients_n and additives_n. A dash means unknown. Keep a single set of nutrient values per product. Display the available ingredients and NOVA group separately. Counts may differ from the pack.
- The reviewed German labels are [Andechser](https://www.andechser-natur.de/de/bio-produkte/bio-skyr-natur-fettfrei-400g), [Alnatura](https://www.alnatura.de/produkte/eiweissbrot-200337) and [Toffifee](https://www.toffifee.de/de/ueber-toffifee). For example, Toffifee’s manufacturer lists 48.7 g sugars, 12.7 g saturated fat and 0.24 g salt, slightly different from the community record. Both sets give E.

A score request only copies the preview when explicitly requested. It includes a name, optional barcode, optional note, current grade and a built-in ID when applicable. It never includes diary entries. To update a reviewed product, check the exact market, barcode and formulation against its manufacturer, record the source and inputs, and run FoodLabelTest and the screen tests. Keep the same thresholds for automatic and checked labels.
