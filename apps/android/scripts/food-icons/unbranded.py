"""Draws and cuts the packaged foods without brands ("bold colour packs"). They replace the pictures of real packages,
which `src/classic` keeps for builds outside Google Play.

    python3 unbranded.py prompt <sheet number>          # what the image model is asked for
    python3 unbranded.py cut <folder with 0.png … 12.png> <res/drawable-nodpi>

A sheet has six foods in three columns and two rows on one key colour. Needs Pillow.
A pack has one flat colour for the flavour, no text and no logo, and never the colour its brand is known for
(no lilac chocolate, no blue cookie roll). The food itself is always visible.
"""
import sys

GREEN, MAGENTA = (0, 255, 0), (255, 0, 255)
SHEETS = [
    (GREEN, {
        "ruehl_snickerdoodles": "royal blue stand-up protein powder pouch with a large round clear window showing cream powder, one large cinnamon crackle cookie leaning in front, no scoop",
        "body_attack_strawberry": "coral pink screw-cap drink bottle and one strawberry",
        "yfood_coconut": "pale sand-coloured drink bottle with a brown cap and half a coconut",
        "maxmilk": "tall slate grey milk carton with screw cap and a full glass of milk in front",
        "weihenstephan_milch": "short pale aqua gable-top milk carton with a splash-free full glass of milk in front",
        "zillertal_honigmilch": "sunny yellow gable-top milk carton and a wooden honey dipper with honey",
    }),
    (GREEN, {
        "ehrmann_chocolate": "open terracotta red pudding cup of chocolate pudding with a spoon, a piece of chocolate in front",
        "ehrmann_vanilla": "open butter yellow pudding cup of vanilla pudding with a spoon, a cream vanilla flower in front",
        "ehrmann_caramel": "open amber orange pudding cup of caramel pudding with a spoon, two caramel cubes in front",
        "ehrmann_hazelnut": "open dusty teal pudding cup of light brown hazelnut pudding with a spoon, two hazelnuts in front",
        "ehrmann_white_choc": "open pale lavender grey pudding cup of cream white pudding with a spoon, white chocolate pieces in front",
        "protein_pudding": "open wide low plum coloured tub of dark chocolate pudding with a big swirl and a spoon",
    }),
    (GREEN, {
        "milchreis_zimt": "open warm brown cup of rice pudding with visible rice grains and cinnamon on top, one cinnamon stick in front",
        "oetker_milchreis": "open cream cup with a copper band of rice pudding with a spoon, two cinnamon sticks in front",
        "oetker_milchcreme": "open tan cup with chocolate and cream swirled dessert, a hazelnut and chocolate piece in front",
        "andechser_skyr": "open sky blue tub of thick white skyr with a spoon",
        "andechser_vanilla": "open pale yellow tub of thick cream skyr with a spoon, a vanilla flower with two vanilla pods in front",
        "andechser_jar": "round clear glass jar of thick white skyr with a plain sky blue lid",
    }),
    (MAGENTA, {
        "ehrmann_pistachio": "open pistachio green pudding cup of pale green pudding with a spoon, two pistachios in front",
        "berchtesgadener_milch": "mint green milk carton with a white screw cap and a full glass of milk in front",
        "koelln_basis": "sage green cardboard porridge box and a small white bowl of plain oat porridge in front",
        "alnatura_eiweissbrot": "sliced dark seeded bread loaf half out of a forest green paper sleeve",
        "salakis_light": "teal tray of white feta cubes with one cherry tomato in front",
        "alnatura_lebkuchen": "open pine green box of round gingerbread cookies, some with chocolate and some with white glaze",
    }),
    (GREEN, {
        "esn_almond": "protein bar half out of a mustard wrapper, dark chocolate coating with salted almonds, one almond in front",
        "esn_brownie": "protein bar half out of a brick red wrapper, dense dark fudge brownie cut face",
        "esn_cookie": "protein bar half out of a pale grey wrapper, white cream cut face with dark cookie crumbs",
        "koro_peanut": "protein bar half out of a warm tan wrapper, peanut butter coloured cut face, one peanut in front",
        "koro_raspberry": "protein bar half out of a raspberry red wrapper, chocolate coating with pink filling, one raspberry in front",
        "snickers_protein": "protein bar half out of a burnt orange wrapper, chocolate coating with caramel and whole peanuts at the cut face",
    }),
    (GREEN, {
        "koro_cups": "two chocolate peanut butter cups in brown paper cases, one cut open, on a small sand coloured open pack, salt flakes on top",
        "sportness_cups": "two chocolate peanut butter cups out of an open red-orange pouch, one with a bite showing peanut butter",
        "enerbio_cashew": "oat bar with visible oats and cashews half out of a turmeric yellow wrapper, one cashew in front",
        "powerx_cookie": "large round chocolate chip protein cookie half out of a charcoal grey wrapper",
        "oreo_double": "stack of three plain round dark cocoa sandwich cookies with a very thick white cream layer, smooth undecorated cookie faces, one leaning in front",
        "milka_zartherb": "dark chocolate tablet half out of a deep burgundy paper sleeve with gold foil",
    }),
    (GREEN, {
        "milka_milkinis": "small milk chocolate stick bars with white milk cream filling, one cut open, on a pale peach open sleeve",
        "milka_oreo": "milk chocolate tablet half out of a warm teal paper sleeve, broken edge showing white cream with dark cookie crumbs",
        "milka_knusper": "hollow milk chocolate winter fir tree figure half wrapped in plain red foil",
        "toffifee": "three round caramel cups each with one whole hazelnut and a dot of chocolate on top, one cut in half",
        "edeka_stollen": "sliced German Christmas stollen with powdered sugar, marzipan core and raisins, on a plum red paper sleeve",
        "golden_toast_lebkuchen": "chocolate coated soft gingerbread slices, one cut open, in front of a rust red bread bag with a twist tie",
    }),
    (GREEN, {
        "rapunzel_erdnuss": "glass jar of peanut butter with a plain red-brown lid, two peanuts in front",
        "rapunzel_mandel": "glass jar of dark toasted almond butter with a plain charcoal lid, two roasted almonds in front",
        "stauds_himbeere": "low glass jar of red raspberry jam with a plain white lid, two raspberries in front",
        "ironmaxx_creme": "glass jar of chocolate hazelnut cream with a plain orange lid, a knife with a swirl of the cream resting on it",
        "zwergenwiese_bete": "low glass jar of deep purple-red beetroot spread with a plain cream lid, half a beetroot in front",
        "rewe_mandarinen": "open plain silver can with an orange band full of peeled mandarin segments, three segments in front",
    }),
    (GREEN, {
        "koelln_schoko": "cocoa brown cardboard porridge box and a small white bowl of chocolate porridge in front",
        "koelln_keks": "caramel coloured cardboard cereal box and a small white bowl of crunchy oat clusters with chocolate and cookie pieces in front",
        "alnatura_kakao": "reddish cocoa stand-up pouch and a small white bowl of cocoa porridge with a chocolate piece in front",
        "ruehl_crispies": "orange stand-up pouch and a small white bowl of milk with many tiny irregular crunchy puffed cream coloured crisps in front, like puffed rice, no round balls",
        "bergader_protein": "round flat turquoise cheese box, open, with a round white-rind soft cheese with one wedge cut out",
        "bergader_mild": "soft yellow cheese tray with four mild pale cheese slices fanned out in front",
    }),
    (GREEN, {
        "skyr_cheese": "ice blue tray with four thin square off-white sandwich cheese slices fanned out in front, sharp square corners",
        "handl_speck": "thin slices of smoked bacon ham fanned out on a dark red tray",
        "krone_lachs": "slices of smoked salmon folded on a navy tray",
        "edeka_beeren": "open violet-red bag of frozen mixed berries, raspberries, blueberries and blackberries in front",
        "gustavo_diavola": "whole pizza with spicy salami and red chili on a plain open kraft cardboard box",
        "gustavo_cipolla": "whole pizza with tuna and red onion rings on a plain open kraft cardboard box",
    }),
    (GREEN, {
        "ofenfrische_diavolo": "thick crust salami pizza with one slice pulled away, in front of a plain red cardboard box",
        "augustiner_hell": "short brown glass beer bottle with a plain cream label next to a full glass of light beer with foam",
        "ben_jerrys_peanut": "peanut coloured ice cream tub, open, with one scoop of vanilla ice cream with peanut butter ribbon, a small chocolate peanut butter cup in front",
        "spare_powder_open": "royal blue powder pouch with a clear round window, a cinnamon cookie at its lower right, seen straight on",
        "spare_beer": "brown glass beer bottle with a plain cream label, alone",
        "spare_scoop": "blue measuring scoop heaped with cream powder",
    }),
    (MAGENTA, {
        "bohlsener_vanillekipferl": "sea green bag with two powdered vanilla crescent cookies",
        "followfood_kurbis": "open teal carton filled with orange pumpkin cubes",
        "dmbio_mandel_tonka": "open terracotta jar of almond cream with an almond and tonka bean",
        "alnatura_ahornsirup": "amber maple syrup bottle with red cap and red maple leaf",
        "kathi_butterplatzchen": "sky blue box with star and heart shaped butter cookies",
        "oetker_haselnuss": "mocha brown shake bottle with hazelnuts",
    }),
    (MAGENTA, {
        "yfood_pistachio": "olive green drink bottle with two split pistachios",
        "bens_original_langkorn": "royal blue pouch with a bowl of cooked long-grain rice",
        "raw_potatoes": "golden potatoes with one cut open",
        "raw_egg": "cracked brown egg with raw yolk and white",
        "spare_cookie": "one heart shaped biscuit",
        "spare_nut": "one hazelnut",
    }),
    (MAGENTA, {
        "allos_mandeldrink": "plain beige drink carton, glass of almond drink and almonds",
        "alnatura_olivenoel": "unbranded glass bottle with plain cream label, green olives",
        "ironmaxx_cookie_bar": "blank pale blue wrapper, cream-colored bar cross-section with cookie crumbs",
        "aldi_protein_bites": "plain amber pouch and three chocolate-coated hazelnut bites",
        "sauerkraut": "white bowl of pale thin shredded fermented cabbage",
        "sportness_fruit_gums": "plain ivory pouch and assorted small translucent gummy bears and fruit shapes",
    }),
    (MAGENTA, {
        "olive_oil": "clear glass oil cruet with golden-green oil and olives",
        "ferrero_kuesschen": "three hazelnut chocolate pralines on an off-white tray, one cut open",
        "iglo_spaetzle": "plain package behind skillet with egg noodles, chicken and pepper cream sauce",
        "mandarin": "whole and peeled orange mandarin with a green leaf",
        "nutriluv_sour_gummies": "plain dark teal pouch and sugar-dusted gummy rings and worms",
        "spare_almond": "one almond",
    }),
    (MAGENTA, {
        "kupfer_nuernberger": "neutral grey tray holding four thin short grilled Nuremberg sausages with sear marks and marjoram flecks",
        "barebells_lemon_cheesecake": "rectangular lemon cheesecake protein bar half out of a blank cream-yellow wrapper, pale coating and creamy crumb-filled cross-section, small lemon wedge",
        "spare_hazelnut": "one hazelnut",
        "spare_almond": "one almond",
        "spare_lemon": "one lemon wedge",
        "spare_biscuit": "one round biscuit",
    }),
]
SIZE, INSIDE = 160, 148  # as in cut.py


def prompt(number: int) -> str:
    key, foods = SHEETS[number]
    colour = "#%02X%02X%02X" % key
    listed = "\n".join(f"({i + 1}) {text}." for i, text in enumerate(foods.values()))
    return f"""Only generate images. Do not read or edit code. Use your built-in image generation tool.
One landscape image, 1536x1024: six separate food icons for an app, in a strict grid of 3 equal columns and 2 equal rows, one centred in each cell. The whole background is one perfectly flat {colour}, no gradient, no floor, no shadow, no glow, no reflection of {colour} on the objects. At least 60 px of background between neighbours and at every edge.
Copy the rendering style of the attached reference: soft 3D illustrated food, smooth rounded shapes, saturated plain packs, light from the top left, large simple silhouette that is readable at 48 px, at most two or three objects each. Similar size for all six.
Nothing printed anywhere: no text, letters, numbers, logos, emblems, patterns, mascots, people, seals or labels with marks. Invented plain packs, not a real brand's design.
Row 1 left to right is 1, 2, 3. Row 2 left to right is 4, 5, 6.
{listed}
Save it as ./out.png in the current directory."""


def cut(sheets: str, out: str) -> None:
    from PIL import Image, ImageChops, ImageFilter
    import cut as sheet_cutter

    for number, (key, foods) in enumerate(SHEETS):
        sheet = Image.open(f"{sheets}/{number}.png").convert("RGB")
        w, h = sheet.size
        r, g, b = sheet.split()
        # How much more of the key colour than of the rest: 0 on the food, 255 on the background.
        spill = ImageChops.subtract(g, ImageChops.lighter(r, b)) if key == GREEN else ImageChops.subtract(ImageChops.darker(r, b), g)
        alpha = spill.point(lambda v: 255 if v < 40 else 0 if v > 150 else round(255 * (150 - v) / 110))
        alpha = alpha.filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(0.8))
        # Take the key's light off the edges.
        if key == GREEN:
            g = ImageChops.darker(g, ImageChops.lighter(r, b))
        else:
            r, b = ImageChops.subtract(r, spill), ImageChops.subtract(b, spill)
        clean = Image.merge("RGBA", (r, g, b, alpha))
        boxes: dict[int, list[tuple[int, int, int, int]]] = {}
        for box in sheet_cutter.pieces(alpha.point(lambda v: 255 if v > 128 else 0)):
            column = min(2, (box[0] + box[2]) // 2 * 3 // w)
            row = min(1, (box[1] + box[3]) // 2 * 2 // h)
            boxes.setdefault(row * 3 + column, []).append(box)
        for index, name in enumerate(foods):
            if name.startswith("spare_"):
                continue
            mine = boxes[index]
            box = (min(b[0] for b in mine) - 2, min(b[1] for b in mine) - 2, max(b[2] for b in mine) + 2, max(b[3] for b in mine) + 2)
            icon = clean.crop(box)
            scale = INSIDE / max(icon.size)
            icon = icon.resize((max(1, round(icon.width * scale)), max(1, round(icon.height * scale))), Image.LANCZOS)
            tile = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
            tile.paste(icon, ((SIZE - icon.width) // 2, (SIZE - icon.height) // 2), icon)
            tile.save(f"{out}/food_{name}.webp", "WEBP", quality=90, method=6)


if __name__ == "__main__":
    if sys.argv[1] == "prompt":
        print(prompt(int(sys.argv[2])))
    else:
        cut(sys.argv[2], sys.argv[3])
