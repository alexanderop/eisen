package io.github.alexanderop.eisen.feature.habits

import kotlinx.serialization.Serializable

/** The pages of the icon picker, in order. */
enum class HabitIconGroup { TRAINING, FOOD, HEALTH, MIND, WORK, HOME, PEOPLE, GOALS }

/**
 * What a habit can look like, in picker order. The name is saved with the habit: add new ones, never rename one.
 * Written by `scripts/habit-icons/generate.py`, with the pictures in `assets/habits` and the words in `habit_icons.xml`.
 */
@Serializable
enum class HabitIcon(val group: HabitIconGroup) {
    // TRAINING
    TRAINING(HabitIconGroup.TRAINING), PERSON_SIMPLE_RUN(HabitIconGroup.TRAINING), PERSON_SIMPLE_WALK(HabitIconGroup.TRAINING), WALK(HabitIconGroup.TRAINING),
    SNEAKER_MOVE(HabitIconGroup.TRAINING), PERSON_SIMPLE_BIKE(HabitIconGroup.TRAINING), BICYCLE(HabitIconGroup.TRAINING), PERSON_SIMPLE_SWIM(HabitIconGroup.TRAINING),
    SWIMMING_POOL(HabitIconGroup.TRAINING), PERSON_SIMPLE_TAI_CHI(HabitIconGroup.TRAINING), PERSON_ARMS_SPREAD(HabitIconGroup.TRAINING), PERSON_SIMPLE_HIKE(HabitIconGroup.TRAINING),
    MOUNTAINS(HabitIconGroup.TRAINING), STAIRS(HabitIconGroup.TRAINING), BOXING_GLOVE(HabitIconGroup.TRAINING), HAND_FIST(HabitIconGroup.TRAINING),
    SOCCER_BALL(HabitIconGroup.TRAINING), BASKETBALL(HabitIconGroup.TRAINING), VOLLEYBALL(HabitIconGroup.TRAINING), TENNIS_BALL(HabitIconGroup.TRAINING),
    RACQUET(HabitIconGroup.TRAINING), PING_PONG(HabitIconGroup.TRAINING), FOOTBALL(HabitIconGroup.TRAINING), BASEBALL(HabitIconGroup.TRAINING),
    GOLF(HabitIconGroup.TRAINING), HOCKEY(HabitIconGroup.TRAINING), PERSON_SIMPLE_THROW(HabitIconGroup.TRAINING), PERSON_SIMPLE_SKI(HabitIconGroup.TRAINING),
    PERSON_SIMPLE_SNOWBOARD(HabitIconGroup.TRAINING), SAILBOAT(HabitIconGroup.TRAINING), HEARTBEAT(HabitIconGroup.TRAINING), TIMER(HabitIconGroup.TRAINING),
    // FOOD
    DROP(HabitIconGroup.FOOD), PINT_GLASS(HabitIconGroup.FOOD), COFFEE(HabitIconGroup.FOOD), TEA_BAG(HabitIconGroup.FOOD),
    FOOD(HabitIconGroup.FOOD), BOWL_FOOD(HabitIconGroup.FOOD), BOWL_STEAM(HabitIconGroup.FOOD), COOKING_POT(HabitIconGroup.FOOD),
    CHEF_HAT(HabitIconGroup.FOOD), EGG(HabitIconGroup.FOOD), FISH_SIMPLE(HabitIconGroup.FOOD), SHRIMP(HabitIconGroup.FOOD),
    CHEESE(HabitIconGroup.FOOD), CARROT(HabitIconGroup.FOOD), PEPPER(HabitIconGroup.FOOD), AVOCADO(HabitIconGroup.FOOD),
    ORANGE(HabitIconGroup.FOOD), CHERRIES(HabitIconGroup.FOOD), GRAINS(HabitIconGroup.FOOD), BREAD(HabitIconGroup.FOOD),
    ACORN(HabitIconGroup.FOOD), PIZZA(HabitIconGroup.FOOD), HAMBURGER(HabitIconGroup.FOOD), COOKIE(HabitIconGroup.FOOD),
    CAKE(HabitIconGroup.FOOD), ICE_CREAM(HabitIconGroup.FOOD), POPCORN(HabitIconGroup.FOOD), WINE(HabitIconGroup.FOOD),
    BEER_STEIN(HabitIconGroup.FOOD), MARTINI(HabitIconGroup.FOOD), DROP_SLASH(HabitIconGroup.FOOD),
    // HEALTH
    BED(HabitIconGroup.HEALTH), MOON_STARS(HabitIconGroup.HEALTH), SUN_HORIZON(HabitIconGroup.HEALTH), ALARM(HabitIconGroup.HEALTH),
    SUN(HabitIconGroup.HEALTH), PILL(HabitIconGroup.HEALTH), FLASK(HabitIconGroup.HEALTH), PRESCRIPTION(HabitIconGroup.HEALTH),
    SYRINGE(HabitIconGroup.HEALTH), TOOTH(HabitIconGroup.HEALTH), SHOWER(HabitIconGroup.HEALTH), BATHTUB(HabitIconGroup.HEALTH),
    SNOWFLAKE(HabitIconGroup.HEALTH), THERMOMETER_HOT(HabitIconGroup.HEALTH), HAND_SOAP(HabitIconGroup.HEALTH), HAIR_DRYER(HabitIconGroup.HEALTH),
    SCISSORS(HabitIconGroup.HEALTH), EYE(HabitIconGroup.HEALTH), EYEGLASSES(HabitIconGroup.HEALTH), EAR(HabitIconGroup.HEALTH),
    SCALES(HabitIconGroup.HEALTH), HEART(HabitIconGroup.HEALTH), FIRST_AID_KIT(HabitIconGroup.HEALTH), BANDAIDS(HabitIconGroup.HEALTH),
    STETHOSCOPE(HabitIconGroup.HEALTH), WIND(HabitIconGroup.HEALTH), CIGARETTE_SLASH(HabitIconGroup.HEALTH), PROHIBIT(HabitIconGroup.HEALTH),
    // MIND
    FLOWER_LOTUS(HabitIconGroup.MIND), BRAIN(HabitIconGroup.MIND), BOOK(HabitIconGroup.MIND), BOOKS(HabitIconGroup.MIND),
    NOTEBOOK(HabitIconGroup.MIND), PENCIL_SIMPLE_LINE(HabitIconGroup.MIND), GRADUATION_CAP(HabitIconGroup.MIND), TRANSLATE(HabitIconGroup.MIND),
    MATH_OPERATIONS(HabitIconGroup.MIND), LIGHTBULB(HabitIconGroup.MIND), PUZZLE_PIECE(HabitIconGroup.MIND), STRATEGY(HabitIconGroup.MIND),
    HANDS_PRAYING(HabitIconGroup.MIND), SPARKLE(HabitIconGroup.MIND), SMILEY(HabitIconGroup.MIND), YIN_YANG(HabitIconGroup.MIND),
    MUSIC_NOTES(HabitIconGroup.MIND), GUITAR(HabitIconGroup.MIND), PIANO_KEYS(HabitIconGroup.MIND), HEADPHONES(HabitIconGroup.MIND),
    MICROPHONE_STAGE(HabitIconGroup.MIND), PALETTE(HabitIconGroup.MIND), PAINT_BRUSH(HabitIconGroup.MIND), CAMERA(HabitIconGroup.MIND),
    FILM_SLATE(HabitIconGroup.MIND), MASK_HAPPY(HabitIconGroup.MIND),
    // WORK
    CLOCK(HabitIconGroup.WORK), HOURGLASS(HabitIconGroup.WORK), LIST_CHECKS(HabitIconGroup.WORK), CALENDAR_CHECK(HabitIconGroup.WORK),
    BRIEFCASE(HabitIconGroup.WORK), LAPTOP(HabitIconGroup.WORK), CODE(HabitIconGroup.WORK), KANBAN(HabitIconGroup.WORK),
    PRESENTATION_CHART(HabitIconGroup.WORK), ENVELOPE_SIMPLE(HabitIconGroup.WORK), DEVICE_MOBILE(HabitIconGroup.WORK), DEVICE_MOBILE_SLASH(HabitIconGroup.WORK),
    BELL_SLASH(HabitIconGroup.WORK), TELEVISION(HabitIconGroup.WORK), GAME_CONTROLLER(HabitIconGroup.WORK), NEWSPAPER(HabitIconGroup.WORK),
    CHATS_CIRCLE(HabitIconGroup.WORK), CHALKBOARD_TEACHER(HabitIconGroup.WORK),
    // HOME
    HOME(HabitIconGroup.HOME), BROOM(HabitIconGroup.HOME), WASHING_MACHINE(HabitIconGroup.HOME), T_SHIRT(HabitIconGroup.HOME),
    TRASH(HabitIconGroup.HOME), RECYCLE(HabitIconGroup.HOME), OVEN(HabitIconGroup.HOME), COUCH(HabitIconGroup.HOME),
    WRENCH(HabitIconGroup.HOME), POTTED_PLANT(HabitIconGroup.HOME), SHOVEL(HabitIconGroup.HOME), FLOWER(HabitIconGroup.HOME),
    LEAF(HabitIconGroup.HOME), TREE(HabitIconGroup.HOME), CAMPFIRE(HabitIconGroup.HOME), WALLET(HabitIconGroup.HOME),
    PIGGY_BANK(HabitIconGroup.HOME), COINS(HabitIconGroup.HOME), SHOPPING_CART(HabitIconGroup.HOME), CAR(HabitIconGroup.HOME),
    TRAIN(HabitIconGroup.HOME), AIRPLANE_TILT(HabitIconGroup.HOME),
    // PEOPLE
    USERS_THREE(HabitIconGroup.PEOPLE), PHONE_CALL(HabitIconGroup.PEOPLE), HAND_HEART(HabitIconGroup.PEOPLE), HANDSHAKE(HabitIconGroup.PEOPLE),
    HAND_WAVING(HabitIconGroup.PEOPLE), GIFT(HabitIconGroup.PEOPLE), BABY(HabitIconGroup.PEOPLE), DOG(HabitIconGroup.PEOPLE),
    CAT(HabitIconGroup.PEOPLE), PAW_PRINT(HabitIconGroup.PEOPLE), HORSE(HabitIconGroup.PEOPLE), CHURCH(HabitIconGroup.PEOPLE),
    MOSQUE(HabitIconGroup.PEOPLE), SYNAGOGUE(HabitIconGroup.PEOPLE),
    // GOALS
    CHECK(HabitIconGroup.GOALS), TARGET(HabitIconGroup.GOALS), STAR(HabitIconGroup.GOALS), FLAG(HabitIconGroup.GOALS),
    FLAG_CHECKERED(HabitIconGroup.GOALS), TROPHY(HabitIconGroup.GOALS), MEDAL(HabitIconGroup.GOALS), CROWN(HabitIconGroup.GOALS),
    FIRE(HabitIconGroup.GOALS), LIGHTNING(HabitIconGroup.GOALS), ROCKET_LAUNCH(HabitIconGroup.GOALS), TREND_UP(HabitIconGroup.GOALS),
    SHIELD_CHECK(HabitIconGroup.GOALS), SWORD(HabitIconGroup.GOALS), DIAMOND(HabitIconGroup.GOALS), INFINITY(HabitIconGroup.GOALS),
    BELL(HabitIconGroup.GOALS), KEY(HabitIconGroup.GOALS),
}
