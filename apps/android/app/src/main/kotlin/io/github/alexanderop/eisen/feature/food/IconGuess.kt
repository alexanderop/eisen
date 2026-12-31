package io.github.alexanderop.eisen.feature.food

import java.text.Normalizer
import java.util.Locale

/*
 * The picture a food's name suggests, in English and German: what the lifter types for an own food, and the name of a
 * product Open Food Facts files under no category the app knows. Pure. One table, [NAME_WORDS]; [guessIcon] reads it.
 *
 * How a word matches. Names and words are compared without case and accents ("Käse", "KASE" and "Kaese" are one word),
 * and only as words: a word of the table matches a word of the name that is it, or starts with it ("Nudel" in "Nudeln"),
 * never one that merely holds it, so "Reis" does not match "Preis" and "Eis" does not match "Eiweiß". German glues words
 * together, and the last part names the thing ("Hafermilch" is a milk, "Erdnussflips" are chips): a word marked `-` also
 * matches the end of a longer word, when at least three letters are left in front ("Milch" in "Hafermilch", "Reis" in
 * "Basmatireis", never "Reis" in "Preis"). A word marked `=` matches only as itself ("bar" is not "Barilla").
 *
 * When several words match, the strongest [Kind] wins, then the one that ends last (the head of a compound or of an
 * English name: "milk chocolate" is chocolate, "chocolate milk" is milk), then the longest. So:
 * - "Pizza Salami" is a pizza: a dish beats what it holds (a [Kind.PRODUCT]).
 * - "Joghurt Erdbeere" is a yogurt: a product beats a flavour or an ingredient.
 * - "Hähnchen Schnitzel" gets the schnitzel picture, while a generic fillet uses the animal.
 * - "Proteinriegel" is a bar, "Protein Pudding" a yogurt: protein alone is a shake, as an ingredient.
 * - "Protein Bar Peanut Butter Pretzel" is a bar, "Whey Peanut Butter" a shake: the form ([Kind.FORM]) beats its flavour.
 * - "Hafermilch" and "oat drink" are milk; "Erdnussbutter" and "peanut butter" a spread; "Milchreis" is rice, not ice
 *   cream; "Wassermelone" a fruit, not water; "Eistee" a soda: compounds that would read wrong are [Kind.EXCEPTION]s.
 * Only the head of a name is read first: what comes before a comma, a "mit", "im", "nach", "with", ... ("Thunfisch im
 * eigenen Saft" is fish, "Greek yogurt, plain, whole milk" a yogurt). When the head gives nothing, the whole name is read.
 */

/** How strongly a word says what a food is, weakest first. */
private enum class Kind {
    /** A cut of meat: the animal says more ("Hähnchen Schnitzel"). */
    CUT,

    /** What a food is made of, or tastes of: fruit, nuts, an animal, "Schoko", "Protein". */
    INGREDIENT,

    /** A product on a shelf: milk, bread, chocolate, sauce. */
    PRODUCT,

    /** A dish that holds products: pizza, soup, salad, a burger. */
    DISH,

    /** A compound or phrase whose parts would say something else. */
    EXCEPTION,

    /**
     * The form a food is sold in, whatever it tastes of: a bar or a shake. Its flavour is often itself an exception
     * and often comes last ("Protein Bar Peanut Butter", "Erdnussbutter Riegel"), so the form beats every other word.
     */
    FORM,
}

private class Word(val parts: List<String>, val icon: FoodIcon, val kind: Kind, val start: Boolean, val tail: Boolean)

private fun words(icon: FoodIcon, kind: Kind, vararg specs: String): List<Word> = specs.map { spec ->
    val whole = spec.startsWith("=")
    val bare = spec.removePrefix("=")
    val tail = bare.startsWith("-")
    Word(normalName(bare.removePrefix("-")).split(' ').filter { it.isNotEmpty() }, icon, kind, start = !whole, tail = tail)
}

private val NAME_WORDS: List<Word> = listOf(
    words(FoodIcon.SAUERKRAUT, Kind.PRODUCT, "=sauerkraut"),
    words(FoodIcon.OLIVE_OIL, Kind.PRODUCT, "=olivenol", "=olive oil"),
    words(FoodIcon.MANDARIN, Kind.INGREDIENT, "=mandarin", "=mandarins", "=mandarine", "=mandarinen", "=clementine", "=clementines", "=clementinen"),
    words(FoodIcon.SKYR_CHEESE, Kind.EXCEPTION, "=skyr kase", "=skyrkase", "=skyr cheese"),
    // Exact names precede equally ranked generic words. A flavour alone cannot beat a product.
    words(FoodIcon.BOILED_EGG, Kind.EXCEPTION, "=gekochtes ei", "=gekochte eier", "=hartgekochtes ei", "=fruhstucksei", "=boiled egg", "=boiled eggs", "=egg hard boiled"),
    words(FoodIcon.FRIED_EGG, Kind.EXCEPTION, "=spiegelei", "=spiegeleier", "=fried egg", "=fried eggs", "=egg fried"),
    words(FoodIcon.SCRAMBLED_EGGS, Kind.EXCEPTION, "=ruhrei", "=ruhreier", "=scrambled eggs", "=scrambled egg", "=eggs scrambled"),
    words(FoodIcon.OMELETTE, Kind.EXCEPTION, "=omelett", "=omelette", "=omelet"),
    words(FoodIcon.EGG_WHITE, Kind.EXCEPTION, "=eiklar", "=flussigeiweiss", "=egg white", "=egg whites"),
    words(FoodIcon.CHICKEN_BREAST, Kind.INGREDIENT, "=hahnchenbrust", "=hahnchenbrustfilet", "=hahnchenbrustfilets", "=huhnerbrust", "=pouletbrust", "=hahnchen brust", "=hahnchen brustfilet", "=hahnchen brustfilets", "=hahnchen innenfilets", "=hahncheninnenfilets", "=chicken breast", "=chicken breasts"),
    words(FoodIcon.STEAK, Kind.INGREDIENT, "=steak", "=steaks", "=rindersteak", "=rumpsteak", "=huftsteak", "=rinderhuftsteak", "=entrecote", "=ribeye"),
    words(FoodIcon.GROUND_BEEF, Kind.INGREDIENT, "=hackfleisch", "=rinderhack", "=rinderhackfleisch", "=rindfleischhack", "=gemischtes hack", "=ground beef", "=minced beef", "=minced meat", "=beef mince"),
    words(FoodIcon.TURKEY, Kind.INGREDIENT, "=pute", "=putenbrust", "=putenbrustfilet", "=putenbrustfilets", "=truthahn", "=turkey"),
    words(FoodIcon.SCHNITZEL, Kind.DISH, "=schnitzel", "=schweineschnitzel", "=hahnchenschnitzel", "=putenschnitzel"),
    words(FoodIcon.BACON, Kind.INGREDIENT, "=bacon", "=fruhstucksspeck", "=speck"),
    words(FoodIcon.SALMON, Kind.INGREDIENT, "=lachs", "=lachsfilet", "=lachsfilets", "=wildlachs", "=wildlachsfilets", "=raucherlachs", "=graved lachs", "=salmon"),
    words(FoodIcon.TUNA, Kind.INGREDIENT, "=thunfisch", "=thunfischfilets", "=tunfisch", "=weisser thun", "=tuna"),
    words(FoodIcon.WHITE_FISH, Kind.INGREDIENT, "=kabeljau", "=kabeljaufilet", "=seelachs", "=alaska seelachsfilets", "=seelachsfilet", "=seelachsfilets", "=pollock", "=cod", "=haddock", "=tilapia", "=white fish"),
    words(FoodIcon.SHRIMP, Kind.INGREDIENT, "=garnelen", "=garnele", "=riesengarnelen", "=scampi", "=shrimps", "=shrimp", "=prawns"),
    words(FoodIcon.FISH_FINGERS, Kind.INGREDIENT, "=fischstabchen", "=fish fingers", "=fish sticks"),
    words(FoodIcon.APPLE, Kind.INGREDIENT, "=apfel", "=apfelstucke", "=apple", "=apples"),
    words(FoodIcon.ORANGE, Kind.INGREDIENT, "=orange", "=orangen", "=oranges"),
    words(FoodIcon.GRAPES, Kind.EXCEPTION, "=trauben", "=weintrauben", "=tafeltrauben", "=grapes"),
    words(FoodIcon.MANGO, Kind.INGREDIENT, "=mango", "=mangos"),
    words(FoodIcon.KIWI, Kind.INGREDIENT, "=kiwi", "=kiwis"),
    words(FoodIcon.WATERMELON, Kind.EXCEPTION, "=wassermelone", "=watermelon"),
    words(FoodIcon.PINEAPPLE, Kind.EXCEPTION, "=ananas", "=pineapple"),
    words(FoodIcon.AVOCADO, Kind.INGREDIENT, "=avocado", "=avocados"),
    words(FoodIcon.BROCCOLI, Kind.INGREDIENT, "=brokkoli", "=broccoli", "=brokkoliroschen"),
    words(FoodIcon.CUCUMBER, Kind.EXCEPTION, "=gurke", "=gurken", "=salatgurke", "=salatgurken", "=cucumber"),
    words(FoodIcon.TOMATO, Kind.INGREDIENT, "=tomate", "=tomaten", "=rispentomaten", "=cherrytomaten", "=cocktailtomaten", "=tomato", "=tomatoes"),
    words(FoodIcon.CARROT, Kind.INGREDIENT, "=karotte", "=karotten", "=mohre", "=mohren", "=carrot", "=carrots"),
    words(FoodIcon.PEPPER, Kind.INGREDIENT, "=paprika", "=spitzpaprika", "=paprikaschoten", "=bell pepper", "=bell peppers"),
    words(FoodIcon.MUSHROOM, Kind.INGREDIENT, "=champignons", "=pilze", "=mushroom", "=mushrooms"),
    words(FoodIcon.SPINACH, Kind.INGREDIENT, "=spinat", "=blattspinat", "=rahmspinat", "=spinach"),
    words(FoodIcon.PEAR, Kind.INGREDIENT, "=birne", "=birnen", "=pear", "=pears"),
    words(FoodIcon.OATMEAL, Kind.PRODUCT, "=porridge", "=haferporridge", "=haferbrei", "=oatmeal"),
    words(FoodIcon.OVERNIGHT_OATS, Kind.EXCEPTION, "=overnight oats", "=overnightoats"),
    words(FoodIcon.GRANOLA, Kind.PRODUCT, "=granola", "=knuspermusli", "=crunchy musli"),
    words(FoodIcon.MUESLI, Kind.PRODUCT, "=musli", "=fruchtemusli", "=schokomusli", "=birchermusli"),
    words(FoodIcon.CORNFLAKES, Kind.PRODUCT, "=cornflakes", "=corn flakes"),
    words(FoodIcon.OATS, Kind.PRODUCT, "=haferflocken", "=hafer flocken", "=kernige flocken", "=oats", "=rolled oats"),
    words(FoodIcon.SKYR, Kind.PRODUCT, "=skyr", "=bioskyr"),
    words(FoodIcon.QUARK, Kind.PRODUCT, "=quark", "=magerquark", "=speisequark", "=speisequarkzubereitung"),
    words(FoodIcon.COTTAGE_CHEESE, Kind.EXCEPTION, "=huttenkase", "korniger frischkase", "kornige frischkase", "=kornigen frischkase", "=cottage cheese"),
    words(FoodIcon.GREEK_YOGURT, Kind.EXCEPTION, "=griechischer joghurt", "=griechisches joghurt", "=joghurt griechischer art", "=joghurt nach griechischer art", "=greek yogurt", "=greek yoghurt"),
    words(FoodIcon.ROLL, Kind.PRODUCT, "=brotchen", "=weizenbrotchen", "=semmel", "=semmeln", "=kaiserbrotchen", "=kaisersemmel", "=bread roll"),
    words(FoodIcon.PRETZEL, Kind.PRODUCT, "=breze", "=brezn", "=brezel", "=laugenbrezel", "=laugenbrezeln", "=pretzel", "=pretzels"),
    words(FoodIcon.TOAST, Kind.PRODUCT, "=toast", "=toastbrot", "=buttertoast", "=vollkorntoast", "=sandwichtoast"),
    words(FoodIcon.WHOLE_GRAIN, Kind.PRODUCT, "=vollkornbrot", "=roggenvollkornbrot", "=mehrkornbrot", "=kornerbrot", "=whole grain bread", "=whole wheat bread", "=wholegrain bread", "=multigrain bread"),
    words(FoodIcon.BAGEL, Kind.PRODUCT, "=bagel", "=bagels"),
    words(FoodIcon.WRAP, Kind.PRODUCT, "=wrap", "=wraps", "=tortilla", "=tortillas", "=weizentortillas"),
    words(FoodIcon.CROISSANT, Kind.PRODUCT, "=croissant", "=croissants", "=buttercroissant", "=buttercroissants"),
    words(FoodIcon.BOLOGNESE, Kind.DISH, "=bolognese", "=spaghetti bolognese"),
    words(FoodIcon.CARBONARA, Kind.DISH, "=carbonara"),
    words(FoodIcon.PESTO_PASTA, Kind.DISH, "=pasta pesto", "=pesto pasta", "=pesto penne", "=spaghetti pesto"),
    words(FoodIcon.LASAGNA, Kind.DISH, "=lasagne", "=lasagna", "=lachslasagne", "=gemuselasagne"),
    words(FoodIcon.TORTELLINI, Kind.PRODUCT, "=tortellini", "=tortelloni"),
    words(FoodIcon.MAC_CHEESE, Kind.DISH, "=mac cheese", "=mac and cheese", "=mac n cheese", "=macaroni and cheese"),
    words(FoodIcon.ESPRESSO, Kind.PRODUCT, "=espresso"),
    words(FoodIcon.CAPPUCCINO, Kind.PRODUCT, "=cappuccino"),
    words(FoodIcon.LATTE, Kind.PRODUCT, "=latte", "=milchkaffee", "=caffe latte", "=latte macchiato"),
    words(FoodIcon.MATCHA, Kind.EXCEPTION, "=matcha", "=matcha latte"),
    words(FoodIcon.TEA, Kind.PRODUCT, "=tee", "=schwarztee", "=gruntee", "=krautertee", "=pfefferminztee", "=fruchtetee", "=tea"),
    words(FoodIcon.ALMONDS, Kind.INGREDIENT, "=mandel", "=mandeln", "=mandelkerne", "=almond", "=almonds"),
    words(FoodIcon.CASHEWS, Kind.INGREDIENT, "=cashew", "=cashews", "=cashewkerne"),
    words(FoodIcon.WALNUTS, Kind.INGREDIENT, "=walnuss", "=walnusse", "=walnusskerne", "=walnut", "=walnuts"),
    words(FoodIcon.PEANUT_BUTTER, Kind.EXCEPTION, "=erdnussbutter", "=erdnussmus", "=erdnusscreme", "=peanut butter"),
    words(FoodIcon.ALMOND_BUTTER, Kind.EXCEPTION, "=mandelmus", "=mandelbutter", "=almond butter"),
    words(FoodIcon.DOENER, Kind.DISH, "=doner", "=donerkebab", "=donertasche", "=kebab", "=doner kebab"),
    words(FoodIcon.LEBERKAESE, Kind.DISH, "=leberkassemmel", "=leberkasesemmel", "=leberkasbrotchen", "=leberkasebrotchen", "=leberkase semmel", "=fleischkasebrotchen"),
    words(FoodIcon.CURRYWURST, Kind.DISH, "=currywurst", "=curry wurst"),
    words(FoodIcon.WEISSWURST, Kind.PRODUCT, "=weisswurst", "=weisswurste", "=munchner weisswurste"),
    words(FoodIcon.POTATO_SALAD, Kind.DISH, "=kartoffelsalat", "=kartoffel salat", "=potato salad"),
    words(FoodIcon.FRIES, Kind.PRODUCT, "=pommes", "=pommes frites", "=french fries", "=fries"),
    words(FoodIcon.STRAWBERRY, Kind.INGREDIENT, "=erdbeere", "=erdbeeren", "=strawberry", "=strawberries"),
    words(FoodIcon.BLUEBERRY, Kind.INGREDIENT, "=heidelbeeren", "=blaubeeren", "=kulturheidelbeeren", "=blueberry", "=blueberries"),
    words(FoodIcon.RASPBERRY, Kind.INGREDIENT, "=himbeeren", "=himbeere", "=raspberry", "=raspberries"),
    words(FoodIcon.PEANUTS, Kind.INGREDIENT, "=erdnuss", "=erdnusse", "=peanuts", "=peanut"),
    words(FoodIcon.MOZZARELLA, Kind.PRODUCT, "=mozzarella", "=buffelmozzarella"),
    words(FoodIcon.FETA, Kind.PRODUCT, "=feta", "=schafskase"),
    words(FoodIcon.PARMESAN, Kind.PRODUCT, "=parmesan", "=parmigiano", "=grana padano"),
    words(FoodIcon.GOUDA, Kind.PRODUCT, "=gouda"),
    words(FoodIcon.CHICKPEAS, Kind.INGREDIENT, "=kichererbsen", "=chickpeas"),
    words(FoodIcon.LENTILS, Kind.INGREDIENT, "=linsen", "=berg linsen", "=berglinsen", "=lentils"),
    words(FoodIcon.SWEET_POTATO, Kind.PRODUCT, "=susskartoffel", "=susskartoffeln", "=sweet potatoes", "=sweet potato"),
    words(FoodIcon.HUMMUS, Kind.INGREDIENT, "=hummus", "=humus"),
    words(FoodIcon.SHAKE, Kind.FORM, "protein drink", "proteindrink", "eiweissdrink", "milchshake"),
    words(FoodIcon.BAR, Kind.FORM, "eiweissriegel"),
    // Exceptions: whole compounds and phrases.
    words(FoodIcon.SPREAD, Kind.EXCEPTION, "-erdnussbutter", "peanut butter", "-nussbutter", "almond butter", "-mandelmus", "-nussmus", "nuss nougat", "nougat creme", "-nougatcreme", "-schokocreme", "chocolate spread"),
    words(FoodIcon.MILK, Kind.EXCEPTION, "oat drink", "oat milk", "-haferdrink", "-sojadrink", "soy drink", "almond drink", "-mandeldrink", "-reisdrink", "rice drink", "oatly", "coconut milk", "-kaffeesahne"),
    words(FoodIcon.FRUIT, Kind.EXCEPTION, "-wassermelone", "watermelon", "-weintraube", "pineapple"),
    words(FoodIcon.VEGETABLE, Kind.EXCEPTION, "eggplant", "-salatgurke", "sweet corn", "-zuckermais"),
    words(FoodIcon.SAUSAGE, Kind.EXCEPTION, "-leberkase", "-fleischkase", "hot dog"),
    words(FoodIcon.BREAD, Kind.EXCEPTION, "-pizzamehl", "-reiswaffel", "rice cake"),
    words(FoodIcon.SODA, Kind.EXCEPTION, "-eistee", "iced tea", "energy drink", "red bull"),
    words(FoodIcon.COFFEE, Kind.EXCEPTION, "-eiskaffee", "iced coffee"),
    words(FoodIcon.EGG, Kind.EXCEPTION, "-huhnerei", "egg white", "-eiklar", "-ruhrei", "-spiegelei", "scrambled egg", "omelett"),
    words(FoodIcon.PIZZA, Kind.EXCEPTION, "-flammkuchen"),
    words(FoodIcon.ICE_CREAM, Kind.EXCEPTION, "ice cream", "-wassereis", "frozen yogurt"),
    words(FoodIcon.PROTEIN_PUDDING, Kind.EXCEPTION,
        "protein pudding schoko", "proteinpudding schoko", "protein schokopudding", "protein schoko pudding", "schoko protein pudding",
        "schoko proteinpudding", "protein pudding choco", "chocolate protein pudding", "protein chocolate pudding"),
    // Forms: a bar or a shake beats its flavour.
    words(FoodIcon.SHAKE, Kind.FORM, "-eiweisspulver", "-proteinpulver", "protein powder", "protein shake", "-proteinshake", "whey", "shake", "milkshake", "casein"),
    words(FoodIcon.BAR, Kind.FORM, "protein bar", "barebells", "-proteinbar", "-riegel", "=bar", "=bars"),
    words(FoodIcon.CEREAL, Kind.FORM, "protein crispies", "protein crispys", "-proteincrispies", "protein krispies"),
    words(FoodIcon.CHOCOLATE, Kind.EXCEPTION, "peanut butter cup", "erdnussbutter cup"),
    words(FoodIcon.COOKIE, Kind.EXCEPTION, "-lebkuchen"),
    words(FoodIcon.MEAL, Kind.EXCEPTION, "chili con carne", "lunch box"),
    // Dishes.
    words(FoodIcon.PIZZA, Kind.DISH, "-pizza"),
    words(FoodIcon.BURGER, Kind.DISH, "-burger", "doner", "kebab", "gyros"),
    words(FoodIcon.MEAL, Kind.DISH, "fertiggericht", "-gericht", "=bowl", "lunchbox", "=meal", "=menu", "-auflauf", "burrito", "sushi", "bento", "gyoza", "dumpling", "-fruhlingsrolle", "spring roll"),
    words(FoodIcon.SOUP, Kind.DISH, "-suppe", "-suppen", "soup", "-eintopf", "-bruhe", "broth", "stew"),
    words(FoodIcon.SALAD, Kind.DISH, "-salat", "salad", "coleslaw"),
    // Products.
    words(FoodIcon.MILK, Kind.PRODUCT, "-milch", "-milk"),
    words(FoodIcon.YOGURT, Kind.PRODUCT, "-joghurt", "-jogurt", "-yogurt", "-yoghurt", "-skyr", "-quark", "-pudding", "kefir", "ayran"),
    words(FoodIcon.CHEESE, Kind.PRODUCT, "-kase", "-cheese", "gouda", "emmentaler", "-mozzarella", "parmesan", "parmigiano", "grana", "feta", "cheddar", "camembert", "=brie", "edamer", "=edam", "ricotta", "mascarpone", "halloumi", "harzer", "raclette", "provolone"),
    words(FoodIcon.BUTTER, Kind.PRODUCT, "-butter", "margarine", "ghee"),
    words(FoodIcon.OIL, Kind.PRODUCT, "=ol", "-olivenol", "-rapsol", "-sonnenblumenol", "-kokosol", "-leinol", "-speiseol", "oil"),
    words(FoodIcon.TOFU, Kind.PRODUCT, "-tofu", "tempeh", "seitan"),
    words(FoodIcon.SAUSAGE, Kind.PRODUCT, "-wurst", "-wurstchen", "-salami", "-schinken", "=ham", "sausage", "wiener", "frankfurter", "chorizo", "mortadella", "aufschnitt", "lyoner", "cervelat", "pepperoni"),
    words(FoodIcon.BREAD, Kind.PRODUCT, "-brot", "-brotchen", "toast", "-semmel", "-semmeln", "schrippe", "-bread", "bagel", "-baguette", "ciabatta", "=wrap", "=wraps", "tortilla", "pita", "-brezel", "-brezeln", "breze", "pretzel", "zwieback", "=bun", "=buns", "-mehl", "flour", "sandwich", "matzo"),
    words(FoodIcon.PASTA, Kind.PRODUCT, "-nudel", "-nudeln", "pasta", "spaghetti", "penne", "fusilli", "farfalle", "-tortellini", "tortelloni", "ravioli", "lasagne", "lasagna", "gnocchi", "-spatzle", "maultasche", "-noodle", "-noodles", "macaroni", "makkaroni", "ramen", "tagliatelle", "rigatoni", "linguine"),
    words(FoodIcon.RICE, Kind.PRODUCT, "-reis", "-rice", "risotto", "paella", "couscous", "bulgur", "quinoa", "hirse", "millet", "buchweizen", "buckwheat", "barley", "graupen", "polenta"),
    words(FoodIcon.CEREAL, Kind.PRODUCT, "-haferflocken", "-flocken", "-musli", "-muesli", "granola", "-porridge", "oatmeal", "-flakes", "cereal", "-cerealien", "cheerios", "-griess", "semolina", "farina", "=oats"),
    words(FoodIcon.POTATO, Kind.PRODUCT, "-kartoffel", "-kartoffeln", "-potato", "-potatoes", "pommes", "fries", "rosti", "kroketten"),
    words(FoodIcon.PASTRY, Kind.PRODUCT, "croissant", "-kuchen", "-torte", "muffin", "donut", "doughnut", "berliner", "-plunder", "-geback", "-cake", "brownie", "-strudel", "pancake", "-pfannkuchen", "crepe", "stollen", "-blatterteig", "-pastry"),
    words(FoodIcon.CHOCOLATE, Kind.PRODUCT, "-schokolade", "-chocolate", "praline"),
    words(FoodIcon.ICE_CREAM, Kind.PRODUCT, "=-eis", "eiscreme", "gelato", "sorbet"),
    words(FoodIcon.CHIPS, Kind.PRODUCT, "-chips", "crisps", "nachos", "-flips", "popcorn", "salzstangen"),
    words(FoodIcon.SPREAD, Kind.PRODUCT, "-marmelade", "-konfiture", "=jam", "-gelee", "nutella", "-honig", "honey", "-aufstrich", "sirup", "syrup", "zucker", "sugar"),
    words(FoodIcon.SAUCE, Kind.PRODUCT, "-ketchup", "mayo", "-mayonnaise", "-senf", "mustard", "-sauce", "-sosse", "pesto", "-dressing", "salsa", "=dip", "hollandaise", "remoulade", "aioli"),
    words(FoodIcon.COOKIE, Kind.PRODUCT, "-keks", "-kekse", "-cookie", "-cookies", "-biscuit", "-biscuits", "-cracker", "-crackers", "-waffel", "-waffeln", "waffle", "spekulatius"),
    words(FoodIcon.WATER, Kind.PRODUCT, "-wasser", "-water", "sprudel"),
    words(FoodIcon.JUICE, Kind.PRODUCT, "=-saft", "-juice", "smoothie", "-nektar", "nectar", "-schorle"),
    words(FoodIcon.SODA, Kind.PRODUCT, "-cola", "limo", "-limonade", "fanta", "sprite", "soda", "=pepsi", "-brause", "tonic"),
    words(FoodIcon.COFFEE, Kind.PRODUCT, "-kaffee", "coffee", "espresso", "cappuccino", "=latte", "=-tee", "=tea", "chai", "matcha"),
    words(FoodIcon.BEER, Kind.PRODUCT, "-bier", "=beer", "=beers", "-pils", "pilsner", "radler", "=lager", "=ale", "=-wein", "-wine", "sekt", "prosecco", "vodka", "=gin", "whiskey", "whisky", "=rum", "schnaps", "-likor", "spirits"),
    // Ingredients and flavours.
    words(FoodIcon.MEAT, Kind.INGREDIENT, "fleisch", "rind", "beef", "schwein", "pork", "hack", "lamm", "lamb", "kalb", "veal", "speck", "bacon"),
    words(FoodIcon.POULTRY, Kind.INGREDIENT, "-hahnchen", "huhn", "huhner", "hendl", "-pute", "truthahn", "chicken", "turkey", "-geflugel", "poultry", "nuggets"),
    words(FoodIcon.FISH, Kind.INGREDIENT, "-fisch", "-fische", "thunfisch", "seelachs", "-fish", "-lachs", "salmon", "tuna", "forelle", "trout", "kabeljau", "=cod", "hering", "herring", "makrele", "mackerel", "sardine", "garnele", "shrimp", "scampi", "krabbe", "matjes", "dorsch", "tilapia", "pollock", "haddock", "squid", "-muschel", "mussel", "surimi", "zander"),
    words(FoodIcon.BEANS, Kind.INGREDIENT, "-bohne", "-bohnen", "-bean", "-beans", "-linse", "-linsen", "lentil", "kichererbse", "chickpea", "erbse", "=pea", "=peas", "split pea", "hummus", "edamame", "soja", "=soy", "falafel", "kidney"),
    words(FoodIcon.NUTS, Kind.INGREDIENT, "-nuss", "-nusse", "=nut", "=nuts", "-mandel", "-mandeln", "almond", "peanut", "walnut", "hazelnut", "cashew", "pistazie", "pistachio", "macadamia", "pekan", "pecan", "-kerne", "-seeds", "-samen", "chia"),
    words(FoodIcon.FRUIT, Kind.INGREDIENT, "-apfel", "-apple", "-obst", "-frucht", "-fruit", "birne", "=pear", "=pears", "-orange", "kiwi", "mango", "ananas", "-traube", "grape", "pfirsich", "peach", "nektarine", "pflaume", "plum", "-kirsche", "-kirschen", "cherry", "cherries", "-melone", "melon", "zitrone", "lemon", "limette", "aprikose", "apricot", "dattel", "=date", "=dates", "rosine", "raisin", "feige", "avocado", "papaya"),
    words(FoodIcon.BANANA, Kind.INGREDIENT, "-banane", "banana"),
    words(FoodIcon.BERRIES, Kind.INGREDIENT, "-beere", "-beeren", "erdbeer", "himbeer", "heidelbeer", "blaubeer", "-berry", "-berries"),
    words(FoodIcon.VEGETABLE, Kind.INGREDIENT, "-gemuse", "vegetable", "veggie", "brokkoli", "broccoli", "-karotte", "-karotten", "-mohre", "carrot", "-tomate", "-tomaten", "tomato", "-gurke", "-gurken", "cucumber", "paprika", "-zwiebel", "-zwiebeln", "onion", "knoblauch", "garlic", "-spinat", "spinach", "zucchini", "-pilz", "-pilze", "champignon", "mushroom", "blumenkohl", "cauliflower", "-kohl", "cabbage", "=kale", "=mais", "=corn", "spargel", "asparagus", "sellerie", "celery", "rote bete", "beet", "aubergine", "kurbis", "pumpkin", "olive", "radieschen", "radish", "lauch", "leek", "pickle", "rucola"),
    words(FoodIcon.MILK, Kind.INGREDIENT, "-sahne", "cream"),
    words(FoodIcon.SHAKE, Kind.INGREDIENT, "-protein", "eiweiss"),
    words(FoodIcon.CHOCOLATE, Kind.INGREDIENT, "schoko", "choco", "kakao", "cocoa", "nougat"),
    words(FoodIcon.CEREAL, Kind.INGREDIENT, "hafer", "=oat"),
    words(FoodIcon.EGG, Kind.INGREDIENT, "=ei", "-eier", "egg"),
    // Cuts of meat.
    words(FoodIcon.MEAT, Kind.CUT, "-schnitzel", "-steak", "-steaks", "-filet", "-filets", "fillet", "-braten", "-gulasch", "goulash", "frikadelle", "bulette", "=mince", "cordon bleu"),
).flatten()

/** The words that start what is said about a food rather than what it is: "Thunfisch im eigenen Saft". */
private val AFTER_THE_HEAD = setOf("mit", "im", "in", "nach", "ohne", "auf", "with", "without")

/** [text] for matching: lower case, "ß" as "ss", umlauts and accents gone, "ae", "oe" and "ue" as the vowel alone. */
internal fun normalName(text: String): String {
    val lower = text.lowercase(Locale.ROOT).replace("ß", "ss")
    val plain = Normalizer.normalize(lower, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    return plain.replace("ae", "a").replace("oe", "o").replace("ue", "u")
}

private class Token(val text: String, val start: Int, val end: Int)

private class Match(val word: Word, val start: Int, val end: Int)

private fun tokens(text: String): List<Token> = Regex("[\\p{L}\\p{N}]+").findAll(text).map { Token(it.value, it.range.first, it.range.last + 1) }.toList()

private fun matches(word: Word, tokens: List<Token>): List<Match> {
    val parts = word.parts
    if (parts.isEmpty()) return emptyList()
    val last = parts.last()
    return tokens.indices.mapNotNull { index ->
        val end = index + parts.size - 1
        if (end >= tokens.size) return@mapNotNull null
        if ((0 until parts.size - 1).any { tokens[index + it].text != parts[it] }) return@mapNotNull null
        val token = tokens[end]
        val first = tokens[index].start
        when {
            token.text == last -> Match(word, first, token.end)
            word.start && token.text.startsWith(last) -> Match(word, first, token.start + last.length)
            word.tail && parts.size == 1 && token.text.endsWith(last) && token.text.length - last.length >= MIN_TAIL_PREFIX -> Match(word, token.end - last.length, token.end)
            else -> null
        }
    }
}

/** The fewest letters before a word at the end of a longer one: "Hafer" before "milch", never "P" before "reis". */
private const val MIN_TAIL_PREFIX = 3

private fun guessIn(text: String): FoodIcon? {
    val found = tokens(text)
    if (found.isEmpty()) return null
    return NAME_WORDS.flatMap { matches(it, found) }
        .maxWithOrNull(compareBy<Match> { it.word.kind }.thenBy { it.end }.thenBy { it.end - it.start })
        ?.word?.icon
}

// A scan sometimes says only "High Protein Pudding". The EAN of the individual 200 g cup identifies the flavour.
private val ehrmannCups = mapOf(
    "4002971243703" to FoodIcon.EHRMANN_CHOCOLATE,
    "4002971243802" to FoodIcon.EHRMANN_VANILLA,
    "4002971243901" to FoodIcon.EHRMANN_CARAMEL,
    "4002971244403" to FoodIcon.EHRMANN_HAZELNUT,
    "4002971280906" to FoodIcon.EHRMANN_PISTACHIO,
    "4002971275902" to FoodIcon.EHRMANN_WHITE_CHOC,
)

internal val FoodIcon.isProteinPudding: Boolean
    get() = this == FoodIcon.PROTEIN_PUDDING || this in ehrmannCups.values

private val packageIcons = ehrmannCups + mapOf(
    "4016249143558" to FoodIcon.ALLOS_MANDELDRINK,
    "20306212" to FoodIcon.RAW_POTATOES,
    "4104420248823" to FoodIcon.ALNATURA_OLIVENOEL,
    "4260648130255" to FoodIcon.IRONMAXX_COOKIE_BAR,
    "4069366071471" to FoodIcon.ALDI_PROTEIN_BITES,
    "4066447893229" to FoodIcon.SPORTNESS_FRUIT_GUMS,
    "4008400159027" to FoodIcon.FERRERO_KUESSCHEN,
    "4250241209991" to FoodIcon.IGLO_SPAETZLE,
    "0688237108753" to FoodIcon.MANDARIN,
    "688237108753" to FoodIcon.MANDARIN,
    "4262456580901" to FoodIcon.NUTRILUV_SOUR_GUMMIES,
    "4018703070479" to FoodIcon.KUPFER_NUERNBERGER,
    "7340001805932" to FoodIcon.BAREBELLS_LEMON_CHEESECAKE,
    "4335619318663" to FoodIcon.BOHLSENER_VANILLEKIPFERL,
    "4250073455115" to FoodIcon.FOLLOWFOOD_KURBIS,
    "4070765046229" to FoodIcon.DMBIO_MANDEL_TONKA,
    "4104420021037" to FoodIcon.ALNATURA_AHORNSIRUP,
    "4013109015109" to FoodIcon.KATHI_BUTTERPLATZCHEN,
    "4023600019254" to FoodIcon.OETKER_HASELNUSS,
    "4260556638522" to FoodIcon.YFOOD_PISTACHIO,
    "3487400006318" to FoodIcon.BENS_ORIGINAL_LANGKORN,
    "4311596015719" to FoodIcon.SHAKE_VANILLA, // Eat me! Vanilla Vibe, filed as a dairy drink.
    "4023600017236" to FoodIcon.MILCHREIS_ZIMT,
    "4104060030772" to FoodIcon.ANDECHSER_SKYR,
    "4104060030789" to FoodIcon.ANDECHSER_VANILLA,
    "4104060031196" to FoodIcon.ANDECHSER_JAR,
    "4104060032196" to FoodIcon.ANDECHSER_JAR,
    "4260414150449" to FoodIcon.PIZZA_MARGHERITA,
    "4260414150470" to FoodIcon.PIZZA_SALAMI,
    "4260414150456" to FoodIcon.PIZZA_PROSCIUTTO,
    "4260414150500" to FoodIcon.PIZZA_SPINACI,
    "4260414151422" to FoodIcon.PIZZA_DIAVOLA,
    "4260414150531" to FoodIcon.PIZZA_FORMAGGI,
    "4260414153099" to FoodIcon.PIZZA_SPECIALE,
    "4260414153068" to FoodIcon.PIZZA_PEPPERONI,
    "4101530009290" to FoodIcon.BERCHTESGADENER_MILCH,
    "4255773601725" to FoodIcon.RUEHL_SNICKERDOODLES,
    "4006402104410" to FoodIcon.BERGADER_PROTEIN,
    "4000540000719" to FoodIcon.KOELLN_BASIS,
    "4008452027978" to FoodIcon.WEIHENSTEPHAN_MILCH,
    "4311501661628" to FoodIcon.EDEKA_BEEREN,
    "4006040000211" to FoodIcon.RAPUNZEL_ERDNUSS,
    "4337256755955" to FoodIcon.REWE_MANDARINEN,
    "4000540083248" to FoodIcon.KOELLN_KEKS,
    "4023600019230" to FoodIcon.OETKER_MILCHCREME,
    "0003644017236" to FoodIcon.OETKER_MILCHREIS,
    "4311501722756" to FoodIcon.EDEKA_STOLLEN,
    "4025500312794" to FoodIcon.MAXMILK,
    "4009249054214" to FoodIcon.GOLDEN_TOAST_LEBKUCHEN,
    "4260414155246" to FoodIcon.GUSTAVO_DIAVOLA,
    "9008400305283" to FoodIcon.STAUDS_HIMBEERE,
    "4104420005280" to FoodIcon.ALNATURA_LEBKUCHEN,
    "4104420266728" to FoodIcon.ALNATURA_KAKAO,
    "4006402104489" to FoodIcon.BERGADER_MILD,
    "9004831022096" to FoodIcon.ZILLERTAL_HONIGMILCH,
    "3482015035470" to FoodIcon.SALAKIS_LIGHT,
    "4250519680279" to FoodIcon.ESN_ALMOND,
    "4006451000596" to FoodIcon.KRONE_LACHS,
    "4260414150487" to FoodIcon.GUSTAVO_CIPOLLA,
    "4250519672885" to FoodIcon.ESN_COOKIE,
    "4250519647890" to FoodIcon.ESN_BROWNIE,
    "4255582808377" to FoodIcon.KORO_CUPS,
    "4260556635613" to FoodIcon.YFOOD_COCONUT,
    "7622202257506" to FoodIcon.MILKA_ZARTHERB,
    "4000540010732" to FoodIcon.KOELLN_SCHOKO,
    "4014400400007" to FoodIcon.TOFFIFEE,
    "4260044286037" to FoodIcon.POWERX_COOKIE,
    "4255582813593" to FoodIcon.KORO_RASPBERRY,
    "4070765052824" to FoodIcon.SPORTNESS_CUPS,
    "7622200003938" to FoodIcon.MILKA_MILKINIS,
    "7622210588463" to FoodIcon.MILKA_KNUSPER,
    "7622300617820" to FoodIcon.MILKA_OREO,
    "9001745029104" to FoodIcon.HANDL_SPECK,
    "4260718295884" to FoodIcon.KORO_PEANUT,
    "5000159516211" to FoodIcon.SNICKERS_PROTEIN,
    "4104420230866" to FoodIcon.ALNATURA_EIWEISSBROT,
    "4019736008934" to FoodIcon.ZWERGENWIESE_BETE,
    "4250350548899" to FoodIcon.BODY_ATTACK_STRAWBERRY,
    "8711327374515" to FoodIcon.BEN_JERRYS_PEANUT,
    "4105250029002" to FoodIcon.AUGUSTINER_HELL,
    "4260426833866" to FoodIcon.IRONMAXX_CREME,
    "4001724010906" to FoodIcon.OFENFRISCHE_DIAVOLO,
    "7622210137258" to FoodIcon.OREO_DOUBLE,
    "4068134223890" to FoodIcon.ENERBIO_CASHEW,
    "4006040006909" to FoodIcon.RAPUNZEL_MANDEL,
    "4255773603163" to FoodIcon.RUEHL_CRISPIES,
)

/** Read toppings on either side of pizza, including compounds and the part after "mit" or a comma. */
internal fun pizzaIcon(name: String, pizzaCategory: Boolean = false): FoodIcon? {
    if (!pizzaCategory && !name.contains("pizza", ignoreCase = true)) return null
    val words = tokens(normalName(name)).map { it.text }.takeWhile { it != "ohne" && it != "without" }
    if (!pizzaCategory && words.none { it.endsWith("pizza") || it.startsWith("pizza") }) return null
    if (words.any { it in setOf("pizzamehl", "pizzateig", "pizzasauce", "pizzabrot", "pizzabrotchen") }) return null
    val toppings = words.map { it.removePrefix("pizza").removeSuffix("pizza") }.toSet()
    fun has(vararg names: String) = names.any { it in toppings }
    val salami = has("salami", "salame", "salamis", "rindersalami")
    val ham = has("prosciutto", "schinken", "kochschinken", "hinterschinken", "ham")
    val mushrooms = has("funghi", "fungi", "pilz", "pilze", "champignon", "champignons", "mushroom", "mushrooms")
    return when {
        has("hawaii", "hawai", "hawaiian", "ananas", "pineapple") -> FoodIcon.PIZZA_HAWAII
        has("diavolo", "diavola", "diablo", "piccante", "picante", "pikant", "scharf", "scharfe", "spicy", "chili", "chilli") -> FoodIcon.PIZZA_DIAVOLA
        has("tonno", "thunfisch", "tunfisch", "toonfish", "tunafish", "tuna") -> FoodIcon.PIZZA_TONNO
        has("speciale", "speziale", "spezial", "special") || salami && (ham || mushrooms) -> FoodIcon.PIZZA_SPECIALE
        has("spinaci", "spinat", "spinach", "blattspinat") -> FoodIcon.PIZZA_SPINACI
        has("formaggi", "vierkase", "4kase", "4formaggi", "fourcheese", "4cheese") ||
            has("vier", "four", "4", "quattro") && has("kase", "cheese", "cheeses") -> FoodIcon.PIZZA_FORMAGGI
        has("pepperoni", "peperoni", "newyork") || words.zipWithNext().any { (a, b) -> a == "new" && b == "york" } -> FoodIcon.PIZZA_PEPPERONI
        salami -> FoodIcon.PIZZA_SALAMI
        ham -> FoodIcon.PIZZA_PROSCIUTTO
        has("tricolore", "vegetarisch", "vegetarische", "vegetarian", "vegetariana", "verdure", "veggie", "gemuse", "vegetable") -> FoodIcon.PIZZA_VEGGIE
        mushrooms -> FoodIcon.PIZZA_FUNGHI
        has("margherita", "margarita", "margharita", "margerita", "mozzarella") -> FoodIcon.PIZZA_MARGHERITA
        else -> null
    }
}

private fun ehrmannFlavour(text: String): FoodIcon? {
    fun has(vararg parts: String) = parts.any { it in text }
    return when {
        has("white choc", "whitechoc", "weisse schoko", "weisseschoko") -> FoodIcon.EHRMANN_WHITE_CHOC
        has("pistach", "pistaz") -> FoodIcon.EHRMANN_PISTACHIO
        has("hazelnut", "haselnuss") -> FoodIcon.EHRMANN_HAZELNUT
        has("caramel", "karamell") -> FoodIcon.EHRMANN_CARAMEL
        has("vanill") -> FoodIcon.EHRMANN_VANILLA
        has("choc", "schoko") -> FoodIcon.EHRMANN_CHOCOLATE
        else -> null
    }
}

/** A known package takes precedence over a broad category on import. The brand may be part of a typed name. */
internal fun packageIcon(name: String, brand: String, barcode: String?): FoodIcon? {
    barcode?.let { packageIcons[it] ?: packageIcons[it.removePrefix("0")] }?.let { return it }
    val label = "$brand $name".lowercase(Locale.ROOT)
    if ("andechs" !in label && "pudding" !in label && "milchreis" !in label) return null
    val words = tokens(normalName(label)).map { it.text }
    val product = words.joinToString(" ")
    if (("milchreis" in product || "rice pudding" in product) &&
        ("zimt" in product || "cinnamon" in product) &&
        ("protein" in product || "oetker" in label)) return FoodIcon.MILCHREIS_ZIMT
    if (("andechs" in words || "andechser" in words) && ("skyr" in words || "bioskyr" in words)) {
        return when {
            "vanill" in product -> FoodIcon.ANDECHSER_VANILLA
            "glas" in product || "jar" in words || "500g" in words || "500 g" in product -> FoodIcon.ANDECHSER_JAR
            else -> FoodIcon.ANDECHSER_SKYR
        }
    }
    if ("ehrmann" in words) {
        val head = words.takeWhile { it !in AFTER_THE_HEAD }.joinToString(" ")
        if ("pudding" in head) return ehrmannFlavour(head)
    }
    return null
}

fun guessIcon(name: String, brand: String = "", barcode: String? = null): FoodIcon? =
    packageIcon(name, brand, barcode) ?: pizzaIcon(name) ?: guessCategory(name)

/** Match the head of the name first, then the whole name. */
internal fun guessCategory(name: String): FoodIcon? {
    val text = normalName(name)
    val all = tokens(text)
    val cut = all.drop(1).firstOrNull { it.text in AFTER_THE_HEAD }?.start
    val comma = text.indexOf(',').takeIf { it > 0 }
    val head = listOfNotNull(cut, comma).minOrNull()?.let { text.substring(0, it) }
    val base = head?.let(::guessIn) ?: guessIn(text)
    val terms = all.map { it.text }
    if (base == FoodIcon.BAR || base == FoodIcon.SHAKE) return flavouredIcon(base, terms)
    if ("reis" in terms || "rice" in terms || "reisbowl" in terms || "gemusereis" in terms) {
        terms.firstNotNullOfOrNull { riceProteins[it] }?.let { return it }
        if (terms.any { it in riceVegetables }) return FoodIcon.VEGGIE_RICE
    }
    if ("pesto" in terms && terms.any { it in pastaNames }) return FoodIcon.PESTO_PASTA
    return base
}

private val pastaNames = setOf("pasta", "spaghetti", "penne", "nudeln", "fusilli")
private val riceVegetables = setOf("gemuse", "gemusereis", "veggie", "vegetables", "vegetable", "brokkoli", "broccoli")
private val riceProteins = mapOf(
    "chicken" to FoodIcon.CHICKEN_RICE, "hahnchen" to FoodIcon.CHICKEN_RICE, "huhn" to FoodIcon.CHICKEN_RICE,
    "hahnchenbrust" to FoodIcon.CHICKEN_RICE, "hahnchenbrustfilet" to FoodIcon.CHICKEN_RICE,
    "beef" to FoodIcon.BEEF_RICE, "rind" to FoodIcon.BEEF_RICE, "rindfleisch" to FoodIcon.BEEF_RICE,
    "lachs" to FoodIcon.SALMON_RICE, "salmon" to FoodIcon.SALMON_RICE, "lachsfilet" to FoodIcon.SALMON_RICE,
)

// Only flavour a known bar or shake. A chocolate muesli bar stays a cereal bar.
private fun flavouredIcon(base: FoodIcon, terms: List<String>): FoodIcon {
    fun has(vararg starts: String) = terms.any { term -> starts.any { term.startsWith(it) } }
    val chocolate = has("schoko", "choc", "kakao", "cocoa")
    return when (base) {
        FoodIcon.BAR -> when {
            has("musliriegel", "granola", "musli") -> base
            has("cookie", "keks") -> FoodIcon.BAR_COOKIE
            has("peanut", "erdnuss") -> FoodIcon.BAR_PEANUT
            has("karamell", "caramel") -> FoodIcon.BAR_CARAMEL
            chocolate -> FoodIcon.BAR_CHOCOLATE
            else -> base
        }
        FoodIcon.SHAKE -> when {
            has("pistaz", "pistach") -> FoodIcon.SHAKE_PISTACHIO
            has("erdbeer", "strawber") -> FoodIcon.SHAKE_STRAWBERRY
            has("banan") -> FoodIcon.SHAKE_BANANA
            has("vanill") -> FoodIcon.SHAKE_VANILLA
            chocolate && !has("schokopudding", "schokocreme") -> FoodIcon.SHAKE_CHOCOLATE
            else -> base
        }
        else -> base
    }
}

/** Use the same German and English vocabulary for the picker as for a typed food. */
internal fun matchingPictures(query: String): List<FoodIcon> {
    if (query.isBlank()) return FoodIcon.entries
    val term = normalName(query.trim())
    val matches = NAME_WORDS.filter { it.parts.joinToString(" ").contains(term) }.mapTo(mutableSetOf()) { it.icon }
    val best = guessIcon(term)
    return listOfNotNull(best) + FoodIcon.entries.filter {
        it != best && (it in matches || it.family in matches || normalName(it.label).contains(term) ||
            normalName(it.key.replace('_', ' ')).contains(term) || // Finds a product by its brand, which the label leaves out.
           
            normalName(it.family?.label.orEmpty()).contains(term))
    }
}
