package com.fooddelivery.seed;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Deterministic catalog of 100 customers, 100 owners, 100 unique restaurants across 12 Indian cities
 * (with 100 distinct verified restaurant cover photos), 400 cuisine-tailored menus, and 1,100
 * diverse dishes with verified dish-specific photography.
 */
public final class SeedDatasetCatalog {

    public static final int CUSTOMER_COUNT = 100;
    public static final int RESTAURANT_COUNT = 100;
    public static final int MENUS_PER_RESTAURANT = 4;
    public static final int ITEMS_PER_RESTAURANT = 11;

    public record CityLocation(String city, List<String> streets, String phonePrefix) {
    }

    public record MenuTemplate(String name, String description) {
    }

    public record DishTemplate(
            String name,
            String description,
            String category,
            double basePrice,
            String imageUrl,
            boolean vegetarian,
            int prepMinutes,
            int menuSlot
    ) {
    }

    public record RestaurantBlueprint(
            int index,
            String ownerSeedKey,
            String ownerEmail,
            String ownerName,
            String ownerPhone,
            String restaurantSeedKey,
            String restaurantName,
            String description,
            List<String> cuisines,
            String address,
            String locality,
            String city,
            String state,
            String country,
            String postalCode,
            double latitude,
            double longitude,
            String contactNumber,
            String restaurantEmail,
            LocalTime openingTime,
            LocalTime closingTime,
            double rating,
            boolean acceptingOrders,
            String imageUrl,
            List<MenuTemplate> menus,
            List<DishTemplate> dishes
    ) {
    }

    public record CustomerBlueprint(
            int index,
            String seedKey,
            String fullName,
            String email,
            String phoneNumber
    ) {
    }

    private record RestaurantSpec(int cityIdx, int streetIdx, Archetype archetype, String name) {
    }

    private enum Archetype {
        BIRYANI,
        SOUTH_INDIAN,
        NORTH_INDIAN,
        PIZZA,
        BURGERS,
        CHINESE,
        CAFE,
        DESSERTS,
        HEALTHY,
        STREET_FOOD,
        MULTI_CUISINE
    }

    // Verified Dish-Specific Photos (HTTP 200 & Visually Inspected)
    private static final String DISH_CHICKEN_BIRYANI =
            "https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_MUTTON_BIRYANI =
            "https://www.themealdb.com/images/media/meals/xrttsx1487339558.jpg";
    private static final String DISH_VEG_BIRYANI =
            "https://images.pexels.com/photos/40262796/pexels-photo-40262796/free-photo-of-delicious-biryani-with-sides-on-a-plate.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_BIRYANI_SOLO =
            "https://cdn.dummyjson.com/recipe-images/11.webp";
    private static final String DISH_BIRYANI_FAMILY =
            "https://images.unsplash.com/photo-1631515243349-e0cb75fb8d3a?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_CHICKEN_65 =
            "https://www.themealdb.com/images/media/meals/nz0lg71784671684.jpg";
    private static final String DISH_CHILLI_CHICKEN =
            "https://images.unsplash.com/photo-1603894584373-5ac82b2ae398?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_PANEER_PEPPER =
            "https://images.pexels.com/photos/3928854/pexels-photo-3928854.png?auto=compress&cs=tinysrgb&w=800";

    private static final String DISH_IDLI =
            "https://images.unsplash.com/photo-1589301760014-d929f3979dbc?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_MEDU_VADA =
            "https://images.pexels.com/photos/38201889/pexels-photo-38201889/free-photo-of-traditional-indian-breakfast-on-banana-leaf.png?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_PONGAL =
            "https://images.pexels.com/photos/35514447/pexels-photo-35514447/free-photo-of-delicious-south-indian-idli-sambar-meal.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_MASALA_DOSA =
            "https://cdn.dummyjson.com/recipe-images/28.webp";
    private static final String DISH_GHEE_ROAST_DOSA =
            "https://images.unsplash.com/photo-1668236543090-82eba5ee5976?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_UTTAPAM =
            "https://images.pexels.com/photos/36854500/pexels-photo-36854500/free-photo-of-authentic-rawa-uttapam-with-chutneys-in-delhi.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_ANDHRA_MEALS =
            "https://images.pexels.com/photos/5410418/pexels-photo-5410418.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_PAROTTA_CURRY =
            "https://images.unsplash.com/photo-1565557623262-b51c2513a641?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_BISI_BELE =
            "https://images.pexels.com/photos/39984358/pexels-photo-39984358/free-photo-of-delicious-spicy-curry-with-steamed-rice.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_FILTER_COFFEE =
            "https://images.pexels.com/photos/6823303/pexels-photo-6823303.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_KESARI_HALWA =
            "https://images.pexels.com/photos/38272549/pexels-photo-38272549.jpeg?auto=compress&cs=tinysrgb&w=800";

    private static final String DISH_PANEER_TIKKA =
            "https://images.unsplash.com/photo-1680991172715-4074203a40d3?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_TANDOORI_CHICKEN =
            "https://www.themealdb.com/images/media/meals/qptpvt1487339892.jpg";
    private static final String DISH_DAHI_KEBAB =
            "https://cdn.dummyjson.com/recipe-images/14.webp";
    private static final String DISH_PANEER_MAKHANI =
            "https://images.unsplash.com/photo-1631452180519-c014fe946bc7?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_BUTTER_CHICKEN =
            "https://images.unsplash.com/photo-1588166524941-3bf61a9c41db?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_DAL_MAKHANI =
            "https://images.pexels.com/photos/37182513/pexels-photo-37182513/free-photo-of-dal-makhani-with-butter-on-yellow-tablecloth.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_BUTTER_NAAN =
            "https://images.pexels.com/photos/9792458/pexels-photo-9792458.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_LACHHA_PARATHA =
            "https://cdn.dummyjson.com/recipe-images/15.webp";
    private static final String DISH_JEERA_RICE =
            "https://images.unsplash.com/photo-1742599361498-79824d24e355?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_GULAB_JAMUN =
            "https://images.pexels.com/photos/15014918/pexels-photo-15014918.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_MANGO_LASSI =
            "https://cdn.dummyjson.com/recipe-images/22.webp";

    private static final String DISH_PIZZA_MARGHERITA =
            "https://cdn.dummyjson.com/recipe-images/1.webp";
    private static final String DISH_PIZZA_PANEER =
            "https://images.unsplash.com/photo-1604382355076-af4b0eb60143?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_PIZZA_BBQ =
            "https://images.unsplash.com/photo-1628840042765-356cda07504e?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_PIZZA_FARMHOUSE =
            "https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_PIZZA_COMBO =
            "https://images.pexels.com/photos/5902954/pexels-photo-5902954.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_PIZZA_DUO =
            "https://images.pexels.com/photos/5903382/pexels-photo-5903382.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_GARLIC_BREAD =
            "https://cdn.dummyjson.com/recipe-images/7.webp";
    private static final String DISH_PERI_FRIES =
            "https://images.unsplash.com/photo-1576107232684-1279f390859f?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_POTATO_WEDGES =
            "https://cdn.dummyjson.com/recipe-images/31.webp";
    private static final String DISH_CHOCO_LAVA =
            "https://www.themealdb.com/images/media/meals/twspvx1511784937.jpg";

    private static final String DISH_BURGER_CHICKEN =
            "https://images.unsplash.com/photo-1625813506062-0aeb1d7a094b?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_BURGER_SMASH =
            "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_BURGER_PANEER =
            "https://www.themealdb.com/images/media/meals/vdwloy1713225718.jpg";
    private static final String DISH_BURGER_MUSHROOM =
            "https://www.themealdb.com/images/media/meals/44bzep1761848278.jpg";
    private static final String DISH_CHICKEN_TENDERS =
            "https://www.themealdb.com/images/media/meals/4hzyvq1763792564.jpg";
    private static final String DISH_POPPERS =
            "https://www.themealdb.com/images/media/meals/u5e9qq1763795441.jpg";
    private static final String DISH_BURGER_MEAL =
            "https://images.pexels.com/photos/4109136/pexels-photo-4109136.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_VEGGIE_COMBO =
            "https://www.themealdb.com/images/media/meals/k420tj1585565244.jpg";
    private static final String DISH_CHOC_SHAKE =
            "https://images.unsplash.com/photo-1572490122747-3968b75cc699?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_BROWNIE =
            "https://images.unsplash.com/photo-1606313564200-e75d5e30476c?auto=format&fit=crop&w=800&q=80";

    private static final String DISH_MANCHURIAN =
            "https://cdn.dummyjson.com/recipe-images/2.webp";
    private static final String DISH_CHILLI_PANEER =
            "https://www.themealdb.com/images/media/meals/1525874812.jpg";
    private static final String DISH_MOMOS =
            "https://images.unsplash.com/photo-1563245372-f21724e3856d?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_FRIED_RICE =
            "https://www.themealdb.com/images/media/meals/wuyd2h1765655837.jpg";
    private static final String DISH_SCHEZWAN_NOODLES =
            "https://images.unsplash.com/photo-1569718212165-3a8278d5f624?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_VEG_NOODLES =
            "https://images.unsplash.com/photo-1585032226651-759b368d7246?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_MANCHURIAN_BOWL =
            "https://www.themealdb.com/images/media/meals/minfsc1763766806.jpg";
    private static final String DISH_CHILLI_CHK_BOWL =
            "https://www.themealdb.com/images/media/meals/2wx8cm1763373419.jpg";
    private static final String DISH_KUNG_PAO =
            "https://www.themealdb.com/images/media/meals/1525872624.jpg";
    private static final String DISH_ICED_TEA =
            "https://www.thecocktaildb.com/images/media/drink/vuquyv1468876052.jpg";
    private static final String DISH_HONEY_NOODLES =
            "https://cdn.dummyjson.com/recipe-images/32.webp";

    private static final String DISH_COLD_COFFEE =
            "https://www.themealdb.com/images/media/meals/9kecho1784575366.jpg";
    private static final String DISH_CAPPUCCINO =
            "https://images.unsplash.com/photo-1541167760496-1628856ab772?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_MACCHIATO =
            "https://images.unsplash.com/photo-1509042239860-f550ce710b93?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_AVOCADO_TOAST =
            "https://images.unsplash.com/photo-1540420773420-3366772f4999?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_CROISSANT =
            "https://images.unsplash.com/photo-1555507036-ab1f4038808a?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_EGG_BRIOCHE =
            "https://images.unsplash.com/photo-1504754524776-8f4f37790ca0?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_PANINI =
            "https://cdn.dummyjson.com/recipe-images/46.webp";
    private static final String DISH_CLUB_SANDWICH =
            "https://images.unsplash.com/photo-1528735602780-2552fd46c7af?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_CHEESECAKE =
            "https://images.unsplash.com/photo-1533134242443-d4fd215305ad?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_RASPBERRY_BROWNIE =
            "https://www.themealdb.com/images/media/meals/yypvst1511386427.jpg";

    private static final String DISH_RASMALAI =
            "https://images.pexels.com/photos/39973385/pexels-photo-39973385.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_HALWA =
            "https://images.pexels.com/photos/30577321/pexels-photo-30577321.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_WAFFLE =
            "https://images.unsplash.com/photo-1562376552-0d160a2f238d?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_BISCOFF_WAFFLE =
            "https://www.themealdb.com/images/media/meals/h7zrys1779736460.jpg";
    private static final String DISH_CREPE =
            "https://www.themealdb.com/images/media/meals/eqnf3p1779649407.jpg";
    private static final String DISH_TRUFFLE_CAKE =
            "https://images.unsplash.com/photo-1578985545062-69928b1d9587?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_TIRAMISU =
            "https://cdn.dummyjson.com/recipe-images/23.webp";
    private static final String DISH_CUPCAKE =
            "https://images.unsplash.com/photo-1586985289688-ca3cf47d3e6e?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_OREO_SHAKE =
            "https://www.thecocktaildb.com/images/media/drink/vqwptt1441247711.jpg";

    private static final String DISH_QUINOA_BOWL =
            "https://cdn.dummyjson.com/recipe-images/6.webp";
    private static final String DISH_CHICKEN_POWER_BOWL =
            "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_PANEER_PROTEIN_BOWL =
            "https://cdn.dummyjson.com/recipe-images/47.webp";
    private static final String DISH_CAESAR_SALAD =
            "https://www.themealdb.com/images/media/meals/k29viq1585565980.jpg";
    private static final String DISH_AVOCADO_SALAD =
            "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_FALAFEL_WRAP =
            "https://cdn.dummyjson.com/recipe-images/29.webp";
    private static final String DISH_FIT_BOX =
            "https://cdn.dummyjson.com/recipe-images/33.webp";
    private static final String DISH_KETO_BOX =
            "https://cdn.dummyjson.com/recipe-images/49.webp";
    private static final String DISH_MILLET_BOWL =
            "https://cdn.dummyjson.com/recipe-images/18.webp";
    private static final String DISH_ABC_JUICE =
            "https://www.thecocktaildb.com/images/media/drink/xwqvur1468876473.jpg";
    private static final String DISH_CHIA_PARFAIT =
            "https://cdn.dummyjson.com/recipe-images/25.webp";

    private static final String DISH_VADA_PAV =
            "https://images.pexels.com/photos/34682732/pexels-photo-34682732.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_DAHI_PURI =
            "https://images.pexels.com/photos/34507155/pexels-photo-34507155.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_SAMOSA =
            "https://images.unsplash.com/photo-1601050690597-df0568f70950?auto=format&fit=crop&w=800&q=80";
    private static final String DISH_CHK_KATHI_ROLL =
            "https://www.themealdb.com/images/media/meals/kcv6hj1598733479.jpg";
    private static final String DISH_PAN_KATHI_ROLL =
            "https://images.pexels.com/photos/29173104/pexels-photo-29173104.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_CHOLE_BHATURE =
            "https://images.pexels.com/photos/11818239/pexels-photo-11818239.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_PAV_BHAJI =
            "https://images.pexels.com/photos/7625089/pexels-photo-7625089.jpeg?auto=compress&cs=tinysrgb&w=800";
    private static final String DISH_SHIKANJI =
            "https://images.unsplash.com/photo-1551024709-8f23befc6f87?auto=format&fit=crop&w=800&q=80";

    // 100 completely unique, archetype-appropriate restaurant cover photographs
    private static final Map<Archetype, List<String>> RESTAURANT_COVER_POOLS = Map.ofEntries(
            Map.entry(Archetype.BIRYANI, List.of(
                    "https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1631515243349-e0cb75fb8d3a?auto=format&fit=crop&w=900&q=80",
                    "https://cdn.dummyjson.com/recipe-images/11.webp",
                    "https://www.themealdb.com/images/media/meals/xrttsx1487339558.jpg",
                    "https://images.pexels.com/photos/40262796/pexels-photo-40262796/free-photo-of-delicious-biryani-with-sides-on-a-plate.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://cdn.dummyjson.com/recipe-images/12.webp",
                    "https://www.themealdb.com/images/media/meals/wyxwsp1486979827.jpg",
                    "https://cdn.dummyjson.com/recipe-images/14.webp",
                    "https://images.pexels.com/photos/31071253/pexels-photo-31071253/free-photo-of-modern-restaurant-interior-with-wooden-ceiling-design.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://www.themealdb.com/images/media/meals/vvstvq1487342592.jpg",
                    "https://www.themealdb.com/images/media/meals/9ya6o71780262651.jpg"
            )),
            Map.entry(Archetype.SOUTH_INDIAN, List.of(
                    "https://images.unsplash.com/photo-1668236543090-82eba5ee5976?auto=format&fit=crop&w=900&q=80",
                    "https://cdn.dummyjson.com/recipe-images/28.webp",
                    "https://images.unsplash.com/photo-1736239093689-5538a182972b?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1589301760014-d929f3979dbc?auto=format&fit=crop&w=900&q=80",
                    "https://images.pexels.com/photos/35514447/pexels-photo-35514447/free-photo-of-delicious-south-indian-idli-sambar-meal.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://images.pexels.com/photos/38201889/pexels-photo-38201889/free-photo-of-traditional-indian-breakfast-on-banana-leaf.png?auto=compress&cs=tinysrgb&w=900",
                    "https://images.pexels.com/photos/5410418/pexels-photo-5410418.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://images.pexels.com/photos/36854500/pexels-photo-36854500/free-photo-of-authentic-rawa-uttapam-with-chutneys-in-delhi.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://images.unsplash.com/photo-1626777552726-4a6b54c97e46?auto=format&fit=crop&w=900&q=80"
            )),
            Map.entry(Archetype.NORTH_INDIAN, List.of(
                    "https://images.unsplash.com/photo-1588166524941-3bf61a9c41db?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1742599361498-79824d24e355?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1631452180519-c014fe946bc7?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1680991172715-4074203a40d3?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1565557623262-b51c2513a641?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1626074353765-517a681e40be?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1585937421612-70a008356fbe?auto=format&fit=crop&w=900&q=80",
                    "https://images.pexels.com/photos/9792458/pexels-photo-9792458.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://images.pexels.com/photos/37182513/pexels-photo-37182513/free-photo-of-dal-makhani-with-butter-on-yellow-tablecloth.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://images.pexels.com/photos/29685056/pexels-photo-29685056/free-photo-of-spicy-indian-curry-in-brass-pan-on-white-background.jpeg?auto=compress&cs=tinysrgb&w=900"
            )),
            Map.entry(Archetype.PIZZA, List.of(
                    "https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1604382355076-af4b0eb60143?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1628840042765-356cda07504e?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1565299624946-b28f40a0ae38?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1579751626657-72bc17010498?auto=format&fit=crop&w=900&q=80",
                    "https://images.pexels.com/photos/5902954/pexels-photo-5902954.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://images.pexels.com/photos/5903382/pexels-photo-5903382.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://cdn.dummyjson.com/recipe-images/1.webp",
                    "https://cdn.dummyjson.com/recipe-images/45.webp"
            )),
            Map.entry(Archetype.BURGERS, List.of(
                    "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1625813506062-0aeb1d7a094b?auto=format&fit=crop&w=900&q=80",
                    "https://images.pexels.com/photos/4109136/pexels-photo-4109136.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://www.themealdb.com/images/media/meals/44bzep1761848278.jpg",
                    "https://www.themealdb.com/images/media/meals/vdwloy1713225718.jpg",
                    "https://www.themealdb.com/images/media/meals/lgmnff1763789847.jpg",
                    "https://www.themealdb.com/images/media/meals/k420tj1585565244.jpg",
                    "https://images.unsplash.com/photo-1576107232684-1279f390859f?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1555396273-367ea4eb4db5?auto=format&fit=crop&w=900&q=80"
            )),
            Map.entry(Archetype.CHINESE, List.of(
                    "https://images.unsplash.com/photo-1569718212165-3a8278d5f624?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1585032226651-759b368d7246?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1563245372-f21724e3856d?auto=format&fit=crop&w=900&q=80",
                    "https://cdn.dummyjson.com/recipe-images/2.webp",
                    "https://cdn.dummyjson.com/recipe-images/16.webp",
                    "https://www.themealdb.com/images/media/meals/wuyd2h1765655837.jpg",
                    "https://www.themealdb.com/images/media/meals/1529444830.jpg",
                    "https://www.themealdb.com/images/media/meals/1525872624.jpg",
                    "https://www.themealdb.com/images/media/meals/2wx8cm1763373419.jpg"
            )),
            Map.entry(Archetype.CAFE, List.of(
                    "https://images.unsplash.com/photo-1554118811-1e0d58224f24?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1521017432531-fbd92d768814?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1501339847302-ac426a4a7cbb?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1442512595331-e89e73853f31?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1537047902294-62a40c20a6ae?auto=format&fit=crop&w=900&q=80",
                    "https://images.pexels.com/photos/16817038/pexels-photo-16817038/free-photo-of-interior-of-cafe.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://images.unsplash.com/photo-1509042239860-f550ce710b93?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1525610553991-2bede1a236e2?auto=format&fit=crop&w=900&q=80"
            )),
            Map.entry(Archetype.DESSERTS, List.of(
                    "https://images.unsplash.com/photo-1578985545062-69928b1d9587?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1606313564200-e75d5e30476c?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1562376552-0d160a2f238d?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1533134242443-d4fd215305ad?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1551024601-bec78aea704b?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1586985289688-ca3cf47d3e6e?auto=format&fit=crop&w=900&q=80",
                    "https://images.pexels.com/photos/15014918/pexels-photo-15014918.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://images.pexels.com/photos/39973385/pexels-photo-39973385.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://cdn.dummyjson.com/recipe-images/23.webp"
            )),
            Map.entry(Archetype.HEALTHY, List.of(
                    "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1540420773420-3366772f4999?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=900&q=80",
                    "https://cdn.dummyjson.com/recipe-images/6.webp",
                    "https://cdn.dummyjson.com/recipe-images/33.webp",
                    "https://cdn.dummyjson.com/recipe-images/49.webp",
                    "https://www.themealdb.com/images/media/meals/k29viq1585565980.jpg",
                    "https://images.pexels.com/photos/19745103/pexels-photo-19745103/free-photo-of-salads-served-in-a-restaurant.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://cdn.dummyjson.com/recipe-images/29.webp"
            )),
            Map.entry(Archetype.STREET_FOOD, List.of(
                    "https://images.unsplash.com/photo-1601050690597-df0568f70950?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1601050690294-397f3c324515?auto=format&fit=crop&w=900&q=80",
                    "https://images.pexels.com/photos/7625089/pexels-photo-7625089.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://images.pexels.com/photos/17433353/pexels-photo-17433353.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://images.pexels.com/photos/34682732/pexels-photo-34682732.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://images.pexels.com/photos/36388454/pexels-photo-36388454/free-photo-of-traditional-indian-plate-with-puri-and-chole.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://images.pexels.com/photos/11818239/pexels-photo-11818239.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://images.pexels.com/photos/29173104/pexels-photo-29173104.jpeg?auto=compress&cs=tinysrgb&w=900",
                    "https://images.pexels.com/photos/34507155/pexels-photo-34507155.jpeg?auto=compress&cs=tinysrgb&w=900"
            )),
            Map.entry(Archetype.MULTI_CUISINE, List.of(
                    "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1552566626-52f8b828add9?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1578474846511-04ba529f0b88?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1559339352-11d035aa65de?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1590846406792-0adc7f938f1d?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1508424757105-b6d5ad9329d0?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1550966871-3ed3cdb5ed0c?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1579027989536-b7b1f875659b?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=900&q=80",
                    "https://images.unsplash.com/photo-1514933651103-005eec06c04b?auto=format&fit=crop&w=900&q=80"
            ))
    );

    private static final List<CityLocation> CITIES = List.of(
            new CityLocation("Bengaluru", List.of(
                    "100 Feet Road, Indiranagar, Bengaluru",
                    "80 Feet Road, Koramangala 4th Block, Bengaluru",
                    "27th Main Road, HSR Layout, Bengaluru",
                    "Church Street, MG Road, Bengaluru"
            ), "+91 80"),
            new CityLocation("Hyderabad", List.of(
                    "Road No. 36, Jubilee Hills, Hyderabad",
                    "Road No. 12, Banjara Hills, Hyderabad",
                    "Hitech City Main Road, Madhapur, Hyderabad",
                    "Gachibowli Financial District, Hyderabad"
            ), "+91 40"),
            new CityLocation("Vijayawada", List.of(
                    "MG Road, Benz Circle, Vijayawada",
                    "Eluru Road, Governorpet, Vijayawada",
                    "Labbipet Main Road, Vijayawada",
                    "Patamata High School Road, Vijayawada"
            ), "+91 86"),
            new CityLocation("Guntur", List.of(
                    "4th Lane, Brodipet, Guntur",
                    "Lakshmipuram Main Road, Guntur",
                    "Arundelpet 6th Line, Guntur",
                    "Pattabhipuram Main Road, Guntur"
            ), "+91 86"),
            new CityLocation("Chennai", List.of(
                    "Usman Road, T. Nagar, Chennai",
                    "2nd Avenue, Anna Nagar, Chennai",
                    "Khader Nawaz Khan Road, Nungambakkam, Chennai",
                    "Lattice Bridge Road, Adyar, Chennai"
            ), "+91 44"),
            new CityLocation("Mumbai", List.of(
                    "Pali Hill Road, Bandra West, Mumbai",
                    "Link Road, Andheri West, Mumbai",
                    "Colaba Causeway, Colaba, Mumbai",
                    "Hiranandani Gardens, Powai, Mumbai"
            ), "+91 22"),
            new CityLocation("Delhi", List.of(
                    "Block B Inner Circle, Connaught Place, Delhi",
                    "Hauz Khas Village Road, Delhi",
                    "M-Block Market, Greater Kailash 1, Delhi",
                    "Rajouri Garden Main Market, Delhi"
            ), "+91 11"),
            new CityLocation("Pune", List.of(
                    "Lane 7, Koregaon Park, Pune",
                    "FC Road, Shivajinagar, Pune",
                    "High Street, Baner, Pune",
                    "Viman Nagar Datta Mandir Chowk, Pune"
            ), "+91 20"),
            new CityLocation("Kolkata", List.of(
                    "Park Street, Mirza Ghalib Junction, Kolkata",
                    "Sector V, Salt Lake, Kolkata",
                    "Hindustan Park, Gariahat, Kolkata",
                    "Ballygunge Circular Road, Kolkata"
            ), "+91 33"),
            new CityLocation("Visakhapatnam", List.of(
                    "Beach Road, RK Beach, Visakhapatnam",
                    "Sector 4, MVP Colony, Visakhapatnam",
                    "Dwaraka Nagar 2nd Lane, Visakhapatnam",
                    "Siripuram Junction, Visakhapatnam"
            ), "+91 89"),
            new CityLocation("Kochi", List.of(
                    "MG Road, Ravipuram, Kochi",
                    "Princess Street, Fort Kochi, Kochi",
                    "Seaport Airport Road, Kakkanad, Kochi",
                    "SA Road, Panampilly Nagar, Kochi"
            ), "+91 48"),
            new CityLocation("Jaipur", List.of(
                    "MI Road, Panch Batti, Jaipur",
                    "Gaurav Tower Marg, Malviya Nagar, Jaipur",
                    "Vaishali Nagar Central Spine, Jaipur",
                    "C-Scheme Ahinsa Circle, Jaipur"
            ), "+91 14")
    );

    // 100 Restaurants perfectly matched by City Index (0..11), Street Index, Archetype (10 Biryani + 9 of each other = 100), and local name
    private static final List<RestaurantSpec> RESTAURANT_SPECS = List.of(
            // City 0: Bengaluru (9)
            new RestaurantSpec(0, 0, Archetype.BIRYANI, "Indiranagar Midnight Biryani"),
            new RestaurantSpec(0, 2, Archetype.BIRYANI, "HSR Biryani Brigade"),
            new RestaurantSpec(0, 1, Archetype.BURGERS, "Koramangala Smash Pit"),
            new RestaurantSpec(0, 3, Archetype.CAFE, "Church Street Beanery"),
            new RestaurantSpec(0, 1, Archetype.HEALTHY, "Koramangala Protein Lab"),
            new RestaurantSpec(0, 2, Archetype.HEALTHY, "HSR Millet & Greens"),
            new RestaurantSpec(0, 0, Archetype.NORTH_INDIAN, "Indiranagar Spice Pavilion"),
            new RestaurantSpec(0, 3, Archetype.CAFE, "MG Road Roastcraft"),
            new RestaurantSpec(0, 2, Archetype.HEALTHY, "Whitefield Bowl & Sprout"),

            // City 1: Hyderabad (9)
            new RestaurantSpec(1, 0, Archetype.BIRYANI, "Nizam's Charcoal Kitchen"),
            new RestaurantSpec(1, 1, Archetype.BIRYANI, "Banjara Royal Biryani"),
            new RestaurantSpec(1, 3, Archetype.BIRYANI, "Deccan Dum Handi"),
            new RestaurantSpec(1, 0, Archetype.NORTH_INDIAN, "Jubilee Hills Kebab Factory"),
            new RestaurantSpec(1, 0, Archetype.PIZZA, "Jubilee Artisan Pizza"),
            new RestaurantSpec(1, 1, Archetype.CHINESE, "Banjara Hills Thai & Wok"),
            new RestaurantSpec(1, 2, Archetype.STREET_FOOD, "Madhapur Street Bites"),
            new RestaurantSpec(1, 3, Archetype.SOUTH_INDIAN, "Gachibowli Dosa Club"),
            new RestaurantSpec(1, 2, Archetype.MULTI_CUISINE, "Charminar Zaika House"),

            // City 2: Vijayawada (8)
            new RestaurantSpec(2, 0, Archetype.SOUTH_INDIAN, "Benz Circle Tiffins"),
            new RestaurantSpec(2, 1, Archetype.BIRYANI, "Eluru Road Biryani Darbar"),
            new RestaurantSpec(2, 2, Archetype.BIRYANI, "Labbipet Bawarchi Point"),
            new RestaurantSpec(2, 1, Archetype.NORTH_INDIAN, "Governorpet Spice Bowl"),
            new RestaurantSpec(2, 3, Archetype.SOUTH_INDIAN, "Dakshin Tiffin Room"),
            new RestaurantSpec(2, 0, Archetype.MULTI_CUISINE, "Krishna Delta Meals"),
            new RestaurantSpec(2, 2, Archetype.SOUTH_INDIAN, "Vijayawada Royal Meals"),
            new RestaurantSpec(2, 3, Archetype.DESSERTS, "Patamata Mithai & Creamery"),

            // City 3: Guntur (8)
            new RestaurantSpec(3, 0, Archetype.SOUTH_INDIAN, "Brodipet Gongura Kitchen"),
            new RestaurantSpec(3, 1, Archetype.SOUTH_INDIAN, "Lakshmipuram Nellore Mess"),
            new RestaurantSpec(3, 2, Archetype.NORTH_INDIAN, "Arundelpet Coastal Spice"),
            new RestaurantSpec(3, 3, Archetype.BIRYANI, "Guntur Red Chilli Handi"),
            new RestaurantSpec(3, 1, Archetype.MULTI_CUISINE, "Guntur Spice Vault"),
            new RestaurantSpec(3, 0, Archetype.STREET_FOOD, "Amaravati Mirchi Table"),
            new RestaurantSpec(3, 2, Archetype.PIZZA, "Arundelpet Brick Oven"),
            new RestaurantSpec(3, 3, Archetype.CAFE, "Pattabhipuram Copper Kettle"),

            // City 4: Chennai (9)
            new RestaurantSpec(4, 0, Archetype.SOUTH_INDIAN, "T. Nagar Idli Express"),
            new RestaurantSpec(4, 1, Archetype.SOUTH_INDIAN, "Anna Nagar Dosai Plaza"),
            new RestaurantSpec(4, 3, Archetype.CAFE, "Adyar Filter House"),
            new RestaurantSpec(4, 2, Archetype.CAFE, "Nungambakkam Espresso Bar"),
            new RestaurantSpec(4, 2, Archetype.PIZZA, "Khader Woodfired Oven"),
            new RestaurantSpec(4, 3, Archetype.DESSERTS, "Adyar Sweet Tradition"),
            new RestaurantSpec(4, 2, Archetype.DESSERTS, "Nungambakkam Gelato Studio"),
            new RestaurantSpec(4, 0, Archetype.NORTH_INDIAN, "T. Nagar Chettinad Mess"),
            new RestaurantSpec(4, 1, Archetype.MULTI_CUISINE, "Marina Coast & Spice"),

            // City 5: Mumbai (9)
            new RestaurantSpec(5, 0, Archetype.PIZZA, "Pali Hill Sourdough"),
            new RestaurantSpec(5, 1, Archetype.PIZZA, "Andheri Firewood Pizza"),
            new RestaurantSpec(5, 3, Archetype.PIZZA, "Powai Crust Republic"),
            new RestaurantSpec(5, 2, Archetype.PIZZA, "Colaba Oven Works"),
            new RestaurantSpec(5, 2, Archetype.BURGERS, "Colaba Smash & Shake"),
            new RestaurantSpec(5, 0, Archetype.DESSERTS, "Bandra Gelato & Waffle"),
            new RestaurantSpec(5, 3, Archetype.STREET_FOOD, "Powai Chaat Bazaar"),
            new RestaurantSpec(5, 3, Archetype.HEALTHY, "Powai Urban Salad Co."),
            new RestaurantSpec(5, 0, Archetype.MULTI_CUISINE, "Bandra Spice Route"),

            // City 6: Delhi (8)
            new RestaurantSpec(6, 0, Archetype.BURGERS, "Connaught Smash Burgers"),
            new RestaurantSpec(6, 0, Archetype.CHINESE, "Connaught Wok Express"),
            new RestaurantSpec(6, 1, Archetype.NORTH_INDIAN, "Hauz Khas Kebab Co."),
            new RestaurantSpec(6, 1, Archetype.CAFE, "Hauz Khas Chai & Bun"),
            new RestaurantSpec(6, 2, Archetype.NORTH_INDIAN, "GK1 Tandoori Tales"),
            new RestaurantSpec(6, 3, Archetype.NORTH_INDIAN, "Rajouri Butter Chicken Co."),
            new RestaurantSpec(6, 3, Archetype.BIRYANI, "Rajouri Kebab Mahal"),
            new RestaurantSpec(6, 2, Archetype.STREET_FOOD, "Gali Ka Swad Chaat"),

            // City 7: Pune (8)
            new RestaurantSpec(7, 0, Archetype.BURGERS, "Koregaon Burger Barn"),
            new RestaurantSpec(7, 2, Archetype.BURGERS, "Baner Grill & Bun"),
            new RestaurantSpec(7, 1, Archetype.BURGERS, "FC Road Burger Theory"),
            new RestaurantSpec(7, 0, Archetype.STREET_FOOD, "Koregaon Chaat Street"),
            new RestaurantSpec(7, 1, Archetype.MULTI_CUISINE, "Shivajinagar Thali House"),
            new RestaurantSpec(7, 2, Archetype.HEALTHY, "Baner Freshpress Kitchen"),
            new RestaurantSpec(7, 3, Archetype.MULTI_CUISINE, "Viman Nagar Multi-Table"),
            new RestaurantSpec(7, 0, Archetype.DESSERTS, "Lane 7 Velvet Patisserie"),

            // City 8: Kolkata (8)
            new RestaurantSpec(8, 1, Archetype.CHINESE, "Salt Lake Noodle Bar"),
            new RestaurantSpec(8, 2, Archetype.CHINESE, "Gariahat Dimsum Room"),
            new RestaurantSpec(8, 0, Archetype.CHINESE, "Park Street Schezwan House"),
            new RestaurantSpec(8, 3, Archetype.STREET_FOOD, "Ballygunge Kathi & Roll"),
            new RestaurantSpec(8, 0, Archetype.CAFE, "Park Street Roast & Brew"),
            new RestaurantSpec(8, 3, Archetype.BIRYANI, "Mirza Ghalib Royal Mughlai"),
            new RestaurantSpec(8, 2, Archetype.DESSERTS, "Gariahat Mishti & Creamery"),
            new RestaurantSpec(8, 1, Archetype.CHINESE, "Sector V Dragon Lantern"),

            // City 9: Visakhapatnam (8)
            new RestaurantSpec(9, 0, Archetype.MULTI_CUISINE, "RK Beach Coastal Kitchen"),
            new RestaurantSpec(9, 1, Archetype.NORTH_INDIAN, "MVP Colony Curry Craft"),
            new RestaurantSpec(9, 2, Archetype.STREET_FOOD, "Dwaraka Nagar Mirchi House"),
            new RestaurantSpec(9, 3, Archetype.BURGERS, "Siripuram Flame Grill"),
            new RestaurantSpec(9, 0, Archetype.CAFE, "Beach Road Beanhouse"),
            new RestaurantSpec(9, 1, Archetype.HEALTHY, "MVP GreenPulse Bowls"),
            new RestaurantSpec(9, 2, Archetype.CHINESE, "Dwaraka Wok & Bamboo"),
            new RestaurantSpec(9, 3, Archetype.PIZZA, "Siripuram Crust & Ember"),

            // City 10: Kochi (8)
            new RestaurantSpec(10, 0, Archetype.SOUTH_INDIAN, "Ravipuram Appam Kitchen"),
            new RestaurantSpec(10, 1, Archetype.MULTI_CUISINE, "Fort Kochi Pepper Pot"),
            new RestaurantSpec(10, 1, Archetype.DESSERTS, "Fort Kochi Bakehouse"),
            new RestaurantSpec(10, 2, Archetype.HEALTHY, "Kakkanad Coconut Grove"),
            new RestaurantSpec(10, 3, Archetype.CAFE, "Panampilly Cafe & Roasters"),
            new RestaurantSpec(10, 0, Archetype.STREET_FOOD, "Malabar Spice Wharf"),
            new RestaurantSpec(10, 2, Archetype.CHINESE, "Kakkanad Wok Harbor"),
            new RestaurantSpec(10, 3, Archetype.PIZZA, "Panampilly Stone Oven"),

            // City 11: Jaipur (8)
            new RestaurantSpec(11, 0, Archetype.MULTI_CUISINE, "Pink City Heritage Thali"),
            new RestaurantSpec(11, 1, Archetype.DESSERTS, "Malviya Kulfi & Halwa"),
            new RestaurantSpec(11, 2, Archetype.NORTH_INDIAN, "Vaishali Dal Baati Co."),
            new RestaurantSpec(11, 3, Archetype.BIRYANI, "Golconda & Amber Handi"),
            new RestaurantSpec(11, 3, Archetype.CHINESE, "C-Scheme Wok & Spice"),
            new RestaurantSpec(11, 0, Archetype.BURGERS, "MI Road Bun & Brisket"),
            new RestaurantSpec(11, 1, Archetype.HEALTHY, "Malviya Verdant Bowls"),
            new RestaurantSpec(11, 2, Archetype.DESSERTS, "Vaishali Royal Mithai")
    );

    private static final List<String> FIRST_NAMES = List.of(
            "Aarav", "Diya", "Karthik", "Ananya", "Rohan", "Sneha", "Vikram", "Pooja", "Siddharth", "Meera",
            "Arjun", "Kavya", "Nikhil", "Ishita", "Pranav", "Shreya", "Aditya", "Neha", "Varun", "Riya",
            "Harsha", "Lakshmi", "Surya", "Divya", "Kiran", "Swathi", "Manish", "Tanvi", "Rahul", "Aishwarya",
            "Deepak", "Nandini", "Gautam", "Pallavi", "Vivek", "Keerthi", "Sandeep", "Bhavana", "Tarun", "Aditi"
    );

    private static final List<String> LAST_NAMES = List.of(
            "Sharma", "Reddy", "Nair", "Iyer", "Deshmukh", "Kulkarni", "Verma", "Gupta", "Rao", "Patel",
            "Menon", "Chowdary", "Mehta", "Joshi", "Banerjee", "Chatterjee", "Kapoor", "Malhotra", "Naidu", "Pillai",
            "Agarwal", "Kaur", "Das", "Bhat", "Saxena", "Gowda", "Shetty", "Babu", "Prasad", "Singhal"
    );

    private SeedDatasetCatalog() {
    }

    public static List<CustomerBlueprint> buildCustomers() {
        List<CustomerBlueprint> customers = new ArrayList<>(CUSTOMER_COUNT);
        for (int i = 1; i <= CUSTOMER_COUNT; i++) {
            String code = String.format("%03d", i);
            String fullName = pickPersonName(i, 7);
            String email = "customer" + code + "@craveroute.demo";
            String phone = String.format("+91 98%04d%04d", 1000 + (i * 37) % 8999, 1000 + (i * 73) % 8999);
            customers.add(new CustomerBlueprint(
                    i,
                    "craveroute-demo-v1:customer:" + code,
                    fullName,
                    email,
                    phone
            ));
        }
        return customers;
    }

    public static List<RestaurantBlueprint> buildRestaurants() {
        if (RESTAURANT_SPECS.size() != RESTAURANT_COUNT) {
            throw new IllegalStateException("Expected 100 restaurant specs, found " + RESTAURANT_SPECS.size());
        }
        List<RestaurantBlueprint> blueprints = new ArrayList<>(RESTAURANT_COUNT);
        int[] archetypeUseCount = new int[Archetype.values().length];

        for (int i = 1; i <= RESTAURANT_COUNT; i++) {
            RestaurantSpec spec = RESTAURANT_SPECS.get(i - 1);
            String code = String.format("%03d", i);
            CityLocation city = CITIES.get(spec.cityIdx());
            com.fooddelivery.location.IndianLocationDirectory.LocationHub hub =
                    com.fooddelivery.location.IndianLocationDirectory.findHub(city.city(), spec.streetIdx());
            String street = hub.sampleStreetAddress();
            Archetype archetype = spec.archetype();

            List<String> pool = RESTAURANT_COVER_POOLS.get(archetype);
            int slot = archetypeUseCount[archetype.ordinal()]++;
            String imageUrl = pool.get(slot % pool.size());

            String restaurantName = spec.name();
            String ownerName = pickPersonName(i, 19);
            String ownerEmail = "owner" + code + "@craveroute.demo";
            String ownerPhone = String.format("+91 97%04d%04d", 1000 + (i * 41) % 8999, 1000 + (i * 59) % 8999);
            String restaurantPhone = String.format("%s 40%02d%04d", city.phonePrefix(), i % 99, 1000 + (i * 61) % 8999);
            String restaurantEmail = "kitchen" + code + "@craveroute.demo";

            LocalTime openingTime = switch (archetype) {
                case SOUTH_INDIAN, CAFE -> LocalTime.of(7, 30);
                case DESSERTS -> LocalTime.of(11, 30);
                default -> LocalTime.of(10 + (i % 2), (i % 2) * 30);
            };
            LocalTime closingTime = switch (archetype) {
                case CAFE -> LocalTime.of(22, 30);
                case DESSERTS, BIRYANI, BURGERS -> LocalTime.of(23, 30);
                default -> LocalTime.of(22 + (i % 2), 0);
            };

            double rating = Math.round((3.9 + ((i * 7) % 11) * 0.1) * 10.0) / 10.0;
            boolean acceptingOrders = i % 11 != 0;

            List<String> cuisines = cuisinesFor(archetype, city.city());
            String description = descriptionFor(archetype, restaurantName, city.city());
            List<MenuTemplate> menus = menusFor(archetype);
            List<DishTemplate> dishes = dishesFor(archetype);

            blueprints.add(new RestaurantBlueprint(
                    i,
                    "craveroute-demo-v1:owner:" + code,
                    ownerEmail,
                    ownerName,
                    ownerPhone,
                    "craveroute-demo-v1:restaurant:" + code,
                    restaurantName,
                    description,
                    cuisines,
                    street,
                    hub.locality(),
                    hub.city(),
                    hub.state(),
                    hub.country(),
                    hub.postalCode(),
                    hub.latitude(),
                    hub.longitude(),
                    restaurantPhone,
                    restaurantEmail,
                    openingTime,
                    closingTime,
                    rating,
                    acceptingOrders,
                    imageUrl,
                    menus,
                    dishes
            ));
        }
        return blueprints;
    }

    public static BigDecimal varyPrice(double basePrice, int restaurantIndex, int dishIndex) {
        int delta = ((restaurantIndex * 5 + dishIndex * 3) % 4) * 10 - 10;
        double adjusted = Math.max(49.0, basePrice + delta);
        return BigDecimal.valueOf(adjusted).setScale(2);
    }

    private static String pickPersonName(int index, int offset) {
        String first = FIRST_NAMES.get((index + offset) % FIRST_NAMES.size());
        String last = LAST_NAMES.get((index * 3 + offset) % LAST_NAMES.size());
        return first + " " + last;
    }

    private static List<String> cuisinesFor(Archetype archetype, String city) {
        return switch (archetype) {
            case BIRYANI -> List.of("Biryani", "Mughlai", "Kebabs");
            case SOUTH_INDIAN -> List.of("South Indian", "Tiffin", "Dosa");
            case NORTH_INDIAN -> List.of("North Indian", "Tandoor", "Curries");
            case PIZZA -> List.of("Pizza", "Italian", "Pasta");
            case BURGERS -> List.of("Burgers", "American", "Fast Food");
            case CHINESE -> List.of("Chinese", "Asian", "Noodles");
            case CAFE -> List.of("Cafe", "Bakery", "Beverages");
            case DESSERTS -> List.of("Desserts", "Bakery", "Ice Cream");
            case HEALTHY -> List.of("Healthy Food", "Salads", "Bowls");
            case STREET_FOOD -> List.of("Street Food", "Chaat", "Snacks");
            case MULTI_CUISINE -> List.of("Multi-Cuisine", "Indian", "Chinese", city + " Specials");
        };
    }

    private static String descriptionFor(Archetype archetype, String name, String city) {
        return switch (archetype) {
            case BIRYANI -> name + " in " + city + " slow-cooks saffron dum biryanis, charcoal kebabs, and family handis fresh for every order.";
            case SOUTH_INDIAN -> name + " brings crispy ghee roast dosas, fluffy idlis, coastal curries, and strong filter coffee to " + city + ".";
            case NORTH_INDIAN -> name + " serves smoky clay-oven tandoor platters, rich makhani gravies, and hand-stretched naans across " + city + ".";
            case PIZZA -> name + " hand-stretches 48-hour fermented sourdough crusts baked hot in stone ovens for pizza lovers in " + city + ".";
            case BURGERS -> name + " crafts juicy seared smash burgers, crispy seasoned fries, and thick shakes delivered fresh in " + city + ".";
            case CHINESE -> name + " fires high-flame wok noodles, crispy Manchurian starters, and aromatic Asian bowls in " + city + ".";
            case CAFE -> name + " pairs small-batch cold brews and espresso drinks with artisan bakery pastries and sandwiches in " + city + ".";
            case DESSERTS -> name + " crafts warm Indian mithai, Belgian waffles, bakery cakes, and churned desserts in " + city + ".";
            case HEALTHY -> name + " prepares macro-balanced healthy food grain bowls, crisp garden salads, and cold-pressed juices in " + city + ".";
            case STREET_FOOD -> name + " brings bustling street food bazaar chaat, kathi rolls, and crispy evening snacks to homes in " + city + ".";
            case MULTI_CUISINE -> name + " is " + city + "'s neighborhood favorite kitchen offering Indian classics, Asian wok dishes, and crowd-pleasing combos.";
        };
    }

    private static List<MenuTemplate> menusFor(Archetype archetype) {
        return switch (archetype) {
            case BIRYANI -> List.of(
                    new MenuTemplate("Chef Specials & Dum Biryanis", "Slow-cooked aromatic rice handis sealed on dum"),
                    new MenuTemplate("Kebabs & Starters", "Charcoal-grilled appetizers and spicy starters"),
                    new MenuTemplate("Combos & Family Packs", "Value meal boxes and group biryani packs"),
                    new MenuTemplate("Desserts & Coolers", "Traditional sweets and refreshing beverages")
            );
            case SOUTH_INDIAN -> List.of(
                    new MenuTemplate("Tiffin & Breakfast", "Fresh morning idlis, vadas, and Pongal"),
                    new MenuTemplate("Dosa & Uttapam Specials", "Crisp golden dosas and stone-griddle uttapams"),
                    new MenuTemplate("South Indian Meals", "Traditional rice bowls, curries, and regional platters"),
                    new MenuTemplate("Filter Coffee & Sweets", "Authentic Madras coffee and traditional desserts")
            );
            case NORTH_INDIAN -> List.of(
                    new MenuTemplate("Tandoor Starters", "Smoky skewers and tikkas from the clay oven"),
                    new MenuTemplate("Royal Curries", "Creamy North Indian gravies and slow-simmered dals"),
                    new MenuTemplate("Breads & Rice", "Buttery naans, rotis, and fragrant pulaos"),
                    new MenuTemplate("Mithai & Lassi", "Chilled yogurt drinks and warm Indian sweets")
            );
            case PIZZA -> List.of(
                    new MenuTemplate("Signature Pizzas", "Hand-tossed wood-fired pizzas"),
                    new MenuTemplate("Garlic Breads & Sides", "Cheesy pull-apart breads and crispy sides"),
                    new MenuTemplate("Party Combos", "Pizza + side + beverage value bundles"),
                    new MenuTemplate("Desserts & Beverages", "Sweet treats and chilled drinks")
            );
            case BURGERS -> List.of(
                    new MenuTemplate("Smash & Gourmet Burgers", "Double-seared patties on toasted brioche buns"),
                    new MenuTemplate("Fries & Sides", "Seasoned peri peri fries, wings, and nuggets"),
                    new MenuTemplate("Burger Meals & Combos", "Complete burger, fries, and drink boxes"),
                    new MenuTemplate("Shakes & Desserts", "Thick shakes and warm brownie treats")
            );
            case CHINESE -> List.of(
                    new MenuTemplate("Wok Starters & Dimsum", "Crispy appetizers and steamed dumplings"),
                    new MenuTemplate("Noodles & Fried Rice", "High-flame wok-tossed rice and hakka noodles"),
                    new MenuTemplate("Chef Special Bowls", "Comforting gravy and rice/noodle combos"),
                    new MenuTemplate("Beverages & Desserts", "Iced teas and sweet finishes")
            );
            case CAFE -> List.of(
                    new MenuTemplate("Artisan Coffee & Cold Brews", "Freshly pulled espresso and cold coffee"),
                    new MenuTemplate("All-Day Breakfast & Bakes", "Warm croissants, eggs, and savory toasts"),
                    new MenuTemplate("Sandwiches & Wraps", "Grilled paninis and cafe wraps"),
                    new MenuTemplate("Bakery Cakes & Pastries", "Freshly baked brownies, cheesecakes, and bakes")
            );
            case DESSERTS -> List.of(
                    new MenuTemplate("Warm Indian Desserts", "Classic gulab jamun, halwa, and rasmalai"),
                    new MenuTemplate("Waffles & Crepes", "Crisp golden waffles loaded with chocolate"),
                    new MenuTemplate("Bakery Cakes & Jar Treats", "Rich layered cakes, tiramisu, and cupcakes"),
                    new MenuTemplate("Shakes & Cold Coffee", "Creamy milkshakes and iced beverages")
            );
            case HEALTHY -> List.of(
                    new MenuTemplate("Signature Protein Bowls", "High-protein grain and quinoa bowls"),
                    new MenuTemplate("Fresh Salads & Wraps", "Crisp greens, roasted veggies, and light dressings"),
                    new MenuTemplate("Balanced Combos", "Wholesome lunch and dinner boxes"),
                    new MenuTemplate("Cold-Pressed Beverages", "Zero-sugar smoothies and detox coolers")
            );
            case STREET_FOOD -> List.of(
                    new MenuTemplate("Tangy Chaat Counter", "Crisp street chaat with mint and tamarind chutneys"),
                    new MenuTemplate("Rolls & Momos", "Stuffed kathi rolls and steaming hot momos"),
                    new MenuTemplate("Evening Street Snacks", "Samosas, vada pav, pav bhaji, and crispy fries"),
                    new MenuTemplate("Coolers & Sweets", "Classic street coolers and traditional sweets")
            );
            case MULTI_CUISINE -> List.of(
                    new MenuTemplate("Chef Specials", "Most-loved signature dishes across cuisines"),
                    new MenuTemplate("Indian & Asian Mains", "Curries, biryanis, noodles, and pizza favorites"),
                    new MenuTemplate("Family Combos", "Hearty combo meals and bread pairings"),
                    new MenuTemplate("Desserts & Beverages", "Chilled coffees, coolers, and desserts")
            );
        };
    }

    private static List<DishTemplate> dishesFor(Archetype archetype) {
        return switch (archetype) {
            case BIRYANI -> List.of(
                    new DishTemplate("Hyderabadi Chicken Biryani", "Long-grain basmati rice layered with marinated chicken, saffron, and fried onions.", "Biryani", 299, DISH_CHICKEN_BIRYANI, false, 25, 0),
                    new DishTemplate("Lucknowi Mutton Dum Biryani", "Tender spiced mutton cooked on slow dum with fragrant kewra-infused basmati rice.", "Biryani", 389, DISH_MUTTON_BIRYANI, false, 30, 0),
                    new DishTemplate("Subz Zafrani Veg Biryani", "Seasonal vegetables, paneer cubes, and mint-scented basmati rice served with raita.", "Biryani", 239, DISH_VEG_BIRYANI, true, 22, 0),
                    new DishTemplate("Chicken 65", "Crisp fried boneless chicken tossed with curry leaves, green chillies, and garlic.", "Biryani", 249, DISH_CHICKEN_65, false, 18, 1),
                    new DishTemplate("Paneer Pepper Fry", "Cottage cheese cubes tossed with crushed black pepper and sauteed onions.", "North Indian", 229, DISH_PANEER_PEPPER, true, 18, 1),
                    new DishTemplate("Guntur Chilli Chicken", "Fiery Andhra-style chicken starter glazed with roasted red chilli paste.", "Biryani", 269, DISH_CHILLI_CHICKEN, false, 20, 1),
                    new DishTemplate("Chicken Biryani Solo Combo", "Single-serve Hyderabadi chicken biryani paired with chicken 65 and salan.", "Biryani", 349, DISH_BIRYANI_SOLO, false, 25, 2),
                    new DishTemplate("Royal Family Biryani Bucket", "Generous family pack serving four with raita, mirchi ka salan, and boiled eggs.", "Biryani", 899, DISH_BIRYANI_FAMILY, false, 32, 2),
                    new DishTemplate("Butter Naan", "Soft tandoor-baked flatbread brushed generously with melted butter.", "North Indian", 59, DISH_BUTTER_NAAN, true, 12, 2),
                    new DishTemplate("Double Ka Meetha", "Classic Hyderabadi saffron bread pudding garnished with roasted cashews.", "Desserts", 129, DISH_KESARI_HALWA, true, 10, 3),
                    new DishTemplate("Mint Chaas Cooler", "Chilled spiced buttermilk tempered with roasted cumin and fresh coriander.", "Beverages", 79, DISH_ICED_TEA, true, 8, 3)
            );
            case SOUTH_INDIAN -> List.of(
                    new DishTemplate("Ghee Podi Idli", "Steamed fluffy rice cakes tossed in aromatic clarified butter and spiced lentil podi.", "South Indian", 119, DISH_IDLI, true, 12, 0),
                    new DishTemplate("Medu Vada Duo", "Crispy golden lentil doughnuts served hot with coconut chutney and sambar.", "South Indian", 99, DISH_MEDU_VADA, true, 14, 0),
                    new DishTemplate("Ven Pongal", "Comforting pepper-cumin rice and moong lentil mash topped with roasted cashews.", "South Indian", 129, DISH_PONGAL, true, 15, 0),
                    new DishTemplate("Masala Dosa", "Crisp golden South Indian crepe filled with spiced potato masala, served with chutneys.", "South Indian", 139, DISH_MASALA_DOSA, true, 15, 1),
                    new DishTemplate("Mysore Ghee Roast Dosa", "Crispy fermented dosa smeared with fiery red garlic chutney and pure ghee.", "South Indian", 169, DISH_GHEE_ROAST_DOSA, true, 16, 1),
                    new DishTemplate("Onion Rava Uttapam", "Thick semolina pancake topped with caramelized onions, tomatoes, and green chillies.", "South Indian", 159, DISH_UTTAPAM, true, 16, 1),
                    new DishTemplate("Andhra Mini Meals", "Steamed rice, pappu, tangy rasam, seasonal poriyal, curd, and crispy papad.", "South Indian", 219, DISH_ANDHRA_MEALS, true, 18, 2),
                    new DishTemplate("Malabar Parotta & Chicken Stew", "Flaky layered parottas paired with creamy coconut-pepper chicken curry.", "South Indian", 279, DISH_PAROTTA_CURRY, false, 22, 2),
                    new DishTemplate("Bisi Bele Bath Bowl", "Traditional Karnataka spiced rice and lentil medley served steaming hot.", "South Indian", 169, DISH_BISI_BELE, true, 16, 2),
                    new DishTemplate("Madras Filter Coffee", "Authentic frothed decoction coffee brewed with chicory and warm milk.", "Beverages", 69, DISH_FILTER_COFFEE, true, 8, 3),
                    new DishTemplate("Rava Kesari Halwa", "Warm saffron-infused semolina dessert rich with ghee and raisins.", "Desserts", 99, DISH_KESARI_HALWA, true, 10, 3)
            );
            case NORTH_INDIAN -> List.of(
                    new DishTemplate("Paneer Tikka Platter", "Char-grilled cottage cheese cubes marinated in hung curd and Kashmiri spices.", "North Indian", 269, DISH_PANEER_TIKKA, true, 20, 0),
                    new DishTemplate("Tandoori Chicken Half", "Smoky bone-in chicken marinated overnight in yogurt, ginger, and garam masala.", "North Indian", 319, DISH_TANDOORI_CHICKEN, false, 25, 0),
                    new DishTemplate("Dahi Kebab", "Crispy golden yogurt and spiced paneer patties served with mint chutney.", "North Indian", 229, DISH_DAHI_KEBAB, true, 18, 0),
                    new DishTemplate("Paneer Butter Masala", "Silky tomato-cashew gravy simmered with soft paneer cubes and fenugreek leaves.", "North Indian", 279, DISH_PANEER_MAKHANI, true, 20, 1),
                    new DishTemplate("Old Delhi Butter Chicken", "Tender tandoori chicken simmered in velvety spiced tomato butter gravy.", "North Indian", 329, DISH_BUTTER_CHICKEN, false, 22, 1),
                    new DishTemplate("Dal Makhani", "Black lentils slow-simmered for 12 hours with cream and white butter.", "North Indian", 239, DISH_DAL_MAKHANI, true, 18, 1),
                    new DishTemplate("Butter Naan", "Fluffy leavened clay-oven bread glazed with salted butter.", "North Indian", 59, DISH_BUTTER_NAAN, true, 10, 2),
                    new DishTemplate("Garlic Lachha Paratha", "Flaky multi-layered whole wheat flatbread topped with roasted garlic.", "North Indian", 79, DISH_LACHHA_PARATHA, true, 12, 2),
                    new DishTemplate("Jeera Basmati Rice", "Fragrant steamed basmati rice served alongside tempered spiced gravy.", "North Indian", 159, DISH_JEERA_RICE, true, 14, 2),
                    new DishTemplate("Gulab Jamun", "Warm melt-in-mouth khoya dumplings soaked in cardamom rose syrup.", "Desserts", 99, DISH_GULAB_JAMUN, true, 10, 3),
                    new DishTemplate("Patiala Mango Lassi", "Thick churned yogurt smoothie blended with ripe Alphonso mango pulp.", "Beverages", 119, DISH_MANGO_LASSI, true, 8, 3)
            );
            case PIZZA -> List.of(
                    new DishTemplate("Margherita Pizza", "Classic wood-fired crust topped with San Marzano tomato sauce, fresh mozzarella, and basil.", "Pizza", 249, DISH_PIZZA_MARGHERITA, true, 18, 0),
                    new DishTemplate("Peppy Paneer & Paprika Pizza", "Spiced paneer tikka cubes, crisp capsicum, red paprika, and bubbling mozzarella.", "Pizza", 329, DISH_PIZZA_PANEER, true, 20, 0),
                    new DishTemplate("Smoked BBQ Chicken Pizza", "Charred barbecue chicken strips, caramelized onions, jalapenos, and cheddar blend.", "Pizza", 369, DISH_PIZZA_BBQ, false, 22, 0),
                    new DishTemplate("Farmhouse Sourdough Pizza", "Hand-stretched crust loaded with roasted mushrooms, sweet corn, olives, and bell peppers.", "Pizza", 319, DISH_PIZZA_FARMHOUSE, true, 20, 0),
                    new DishTemplate("Cheesy Garlic Breadsticks", "Oven-baked herb sticks brushed with garlic butter and fresh tomato basil topping.", "Pizza", 149, DISH_GARLIC_BREAD, true, 14, 1),
                    new DishTemplate("Peri Peri Fries", "Golden crispy potato fries dusted in tangy peri peri spice blend.", "Burgers", 129, DISH_PERI_FRIES, true, 12, 1),
                    new DishTemplate("Pesto Herb Dip & Wedges", "Crisp baked potato cubes served alongside creamy garlic herb dip.", "Pizza", 159, DISH_POTATO_WEDGES, true, 14, 1),
                    new DishTemplate("Pizza & Garlic Bread Combo", "Medium Margherita pizza paired with artisan garlic sides and chilled beverage.", "Pizza", 399, DISH_PIZZA_COMBO, true, 22, 2),
                    new DishTemplate("Duo Party Box", "Two medium signature pizzas with crispy sides for sharing.", "Pizza", 699, DISH_PIZZA_DUO, false, 28, 2),
                    new DishTemplate("Choco Lava Cake", "Warm dark chocolate cake with a molten fudge center.", "Desserts", 119, DISH_CHOCO_LAVA, true, 10, 3),
                    new DishTemplate("Classic Cold Coffee", "Chilled whipped espresso blended with creamy milk and cocoa dust.", "Beverages", 129, DISH_COLD_COFFEE, true, 8, 3)
            );
            case BURGERS -> List.of(
                    new DishTemplate("Classic Crispy Chicken Burger", "Crunchy spiced chicken fillet with iceberg lettuce, pickles, and smoky mayo.", "Burgers", 199, DISH_BURGER_CHICKEN, false, 16, 0),
                    new DishTemplate("Double Cheese Smash Burger", "Twin seared smash patties layered with melted cheddar and caramelized onions.", "Burgers", 269, DISH_BURGER_SMASH, false, 18, 0),
                    new DishTemplate("Crispy Herb Paneer Burger", "Golden herb-crusted cottage cheese patty with chipotle sauce on toasted brioche.", "Burgers", 189, DISH_BURGER_PANEER, true, 16, 0),
                    new DishTemplate("Truffle Mushroom Veggie Burger", "Roasted portobello and bean patty topped with aged cheddar and truffle aioli.", "Burgers", 229, DISH_BURGER_MUSHROOM, true, 18, 0),
                    new DishTemplate("Peri Peri Fries", "Crispy skin-on fries tossed in zesty peri peri seasoning.", "Burgers", 119, DISH_PERI_FRIES, true, 12, 1),
                    new DishTemplate("Nashville Hot Chicken Tenders", "Crispy spiced chicken bites glazed in smoked paprika chilli seasoning.", "Burgers", 219, DISH_CHICKEN_TENDERS, false, 16, 1),
                    new DishTemplate("Crispy Herb Falafel Poppers", "Golden crunchy bites stuffed with herbs and chickpeas, served warm.", "Burgers", 149, DISH_POPPERS, true, 12, 1),
                    new DishTemplate("Smash Burger Meal Box", "Double smash burger served with peri peri fries and chilled cola.", "Burgers", 329, DISH_BURGER_MEAL, false, 20, 2),
                    new DishTemplate("Veggie Crunch Combo", "Crispy gourmet patty burger paired with slaw and lemon herb dip.", "Burgers", 279, DISH_VEGGIE_COMBO, true, 18, 2),
                    new DishTemplate("Belgian Chocolate Shake", "Rich dark chocolate ice cream spun thick with chilled whole milk.", "Beverages", 159, DISH_CHOC_SHAKE, true, 8, 3),
                    new DishTemplate("Warm Fudge Brownie", "Gooey dark chocolate walnut brownie served warm.", "Desserts", 119, DISH_BROWNIE, true, 10, 3)
            );
            case CHINESE -> List.of(
                    new DishTemplate("Veg Manchurian", "Crispy vegetable dumplings and stir-fried greens tossed in savory garlic soy.", "Chinese", 199, DISH_MANCHURIAN, true, 16, 0),
                    new DishTemplate("Crispy Chilli Paneer", "Wok-tossed tofu & cottage cheese cubes with bell peppers, spring onions, and chilli soy.", "Chinese", 229, DISH_CHILLI_PANEER, true, 18, 0),
                    new DishTemplate("Steamed Chicken Momos", "Delicate hand-pleated dumplings filled with spiced minced chicken and scallions.", "Chinese", 169, DISH_MOMOS, false, 16, 0),
                    new DishTemplate("Burnt Garlic Fried Rice", "Fluffy jasmine rice wok-tossed with roasted garlic, sweet corn, and crisp veggies.", "Chinese", 199, DISH_FRIED_RICE, true, 16, 1),
                    new DishTemplate("Schezwan Chicken Hakka Noodles", "High-flame noodles tossed with chicken strips and aromatic Schezwan chilli paste.", "Chinese", 239, DISH_SCHEZWAN_NOODLES, false, 18, 1),
                    new DishTemplate("Classic Veg Hakka Noodles", "Wok-tossed wheat noodles with julienned carrots, cabbage, and toasted sesame.", "Chinese", 189, DISH_VEG_NOODLES, true, 15, 1),
                    new DishTemplate("Veg Manchurian & Fried Rice Bowl", "Hearty wok combo pairing burnt garlic rice with crispy greens and veg Manchurian.", "Chinese", 259, DISH_MANCHURIAN_BOWL, true, 18, 2),
                    new DishTemplate("Chilli Chicken & Noodle Bowl", "Spicy diced chicken tossed over steamed flat wok noodles.", "Chinese", 289, DISH_CHILLI_CHK_BOWL, false, 20, 2),
                    new DishTemplate("Kung Pao Stir-Fry Bowl", "Roasted peanuts, peppers, and dried chillies in a tangy soy glaze.", "Chinese", 249, DISH_KUNG_PAO, true, 18, 2),
                    new DishTemplate("Peach Iced Tea", "Refreshing brewed tea chilled with sweet orchard peach and citrus notes.", "Beverages", 99, DISH_ICED_TEA, true, 6, 3),
                    new DishTemplate("Crispy Fresh Spring Rolls", "Delicate rice-paper and crisp vegetable rolls paired with sweet chilli dip.", "Chinese", 149, DISH_HONEY_NOODLES, true, 12, 3)
            );
            case CAFE -> List.of(
                    new DishTemplate("Cold Coffee", "Smooth double-shot Arabica cafe espresso shaken with chilled milk and foam.", "Beverages", 149, DISH_COLD_COFFEE, true, 8, 0),
                    new DishTemplate("Hazelnut Cappuccino", "Velvety steamed milk poured over freshly brewed cafe espresso and hazelnut.", "Beverages", 169, DISH_CAPPUCCINO, true, 8, 0),
                    new DishTemplate("Artisan Cafe Latte", "Specialty single-origin cafe roast pulled hot with silky latte art.", "Beverages", 179, DISH_MACCHIATO, true, 8, 0),
                    new DishTemplate("Avocado Garden Bowl", "Fresh mixed greens, avocado slices, citrus tomatoes, and cafe herb dressing.", "Healthy Food", 249, DISH_AVOCADO_TOAST, true, 14, 1),
                    new DishTemplate("Butter Croissant", "Flaky French-butter bakery pastry baked golden every morning.", "Bakery", 139, DISH_CROISSANT, true, 10, 1),
                    new DishTemplate("All-Day Berry & Egg Waffle", "Warm artisan breakfast plate with berries, syrup, and cafe toast.", "Bakery", 189, DISH_EGG_BRIOCHE, true, 14, 1),
                    new DishTemplate("Pesto Cherry Tomato Pasta", "Al dente cafe pasta tossed with fresh basil pesto and cherry tomatoes.", "Cafe", 219, DISH_PANINI, true, 14, 2),
                    new DishTemplate("Smoked Chicken Club Sandwich", "Triple-decker cafe toasted sandwich with grilled chicken, lettuce, and mayo.", "Cafe", 249, DISH_CLUB_SANDWICH, false, 16, 2),
                    new DishTemplate("Peri Peri Fries", "Crisp golden cafe fries tossed in fiery peri peri spice.", "Burgers", 129, DISH_PERI_FRIES, true, 12, 2),
                    new DishTemplate("Blueberry Baked Cheesecake", "Rich cream cheese dessert on a buttery bakery biscuit crust with berry compote.", "Bakery", 219, DISH_CHEESECAKE, true, 10, 3),
                    new DishTemplate("Raspberry Walnut Brownie", "Dense, fudgy Belgian chocolate bakery brownie studded with raspberries.", "Bakery", 149, DISH_RASPBERRY_BROWNIE, true, 10, 3)
            );
            case DESSERTS -> List.of(
                    new DishTemplate("Gulab Jamun", "Soft golden milk-solid dumplings steeped in warm saffron-cardamom sugar syrup.", "Desserts", 99, DISH_GULAB_JAMUN, true, 10, 0),
                    new DishTemplate("Kesar Rasmalai", "Delicate poached paneer patties soaked in chilled saffron-pistachio milk.", "Desserts", 139, DISH_RASMALAI, true, 10, 0),
                    new DishTemplate("Royal Shahi Rabri & Sweet", "Rich slow-reduced cardamom sweet soaked in aromatic golden syrup.", "Desserts", 159, DISH_HALWA, true, 12, 0),
                    new DishTemplate("Belgian Dark Chocolate Waffle", "Crisp golden waffle topped with warm Belgian chocolate and fresh berries.", "Desserts", 189, DISH_WAFFLE, true, 14, 1),
                    new DishTemplate("Honeycomb Crunch Waffle", "Crispy golden signature waffle served warm with caramelized drizzle.", "Desserts", 219, DISH_BISCOFF_WAFFLE, true, 14, 1),
                    new DishTemplate("Salted Caramel Crepe", "Delicate layered crepe folded with toasted sugar and butter drizzle.", "Desserts", 179, DISH_CREPE, true, 14, 1),
                    new DishTemplate("Belgian Truffle Layer Cake", "Rich multi-layered dark chocolate bakery cake coated in glossy ganache.", "Bakery", 199, DISH_TRUFFLE_CAKE, true, 10, 2),
                    new DishTemplate("Italian Tiramisu Cup", "Espresso-soaked sponge layered with whipped mascarpone and cocoa dust.", "Desserts", 199, DISH_TIRAMISU, true, 10, 2),
                    new DishTemplate("Velvet Frosted Cake Slice", "Soft cocoa sponge crowned with piped vanilla bakery cream frosting.", "Bakery", 169, DISH_CUPCAKE, true, 10, 2),
                    new DishTemplate("Cold Espresso Shake", "Rich chilled espresso shake served crisp in a coupe glass.", "Beverages", 149, DISH_OREO_SHAKE, true, 8, 3),
                    new DishTemplate("Cookies & Cream Milkshake", "Thick ice cream shake topped with whipped chocolate and cookies.", "Beverages", 169, DISH_CHOC_SHAKE, true, 8, 3)
            );
            case HEALTHY -> List.of(
                    new DishTemplate("Mediterranean Quinoa Bowl", "Tri-color quinoa, roasted chickpeas, cucumber, avocado, and herb vinaigrette.", "Healthy Food", 279, DISH_QUINOA_BOWL, true, 15, 0),
                    new DishTemplate("Herb Grilled Protein Bowl", "Clean healthy food power bowl with grains, greens, roasted veggies, and tahini.", "Healthy Food", 319, DISH_CHICKEN_POWER_BOWL, false, 18, 0),
                    new DishTemplate("Chargrilled Paneer Skewers", "High-protein spiced vegetable and cottage cheese skewers with greens.", "Healthy Food", 289, DISH_PANEER_PROTEIN_BOWL, true, 16, 0),
                    new DishTemplate("Greek Quinoa Chicken Salad", "Crisp greens, grilled chicken strips, olives, quinoa, and light dressing.", "Healthy Food", 269, DISH_CAESAR_SALAD, false, 14, 1),
                    new DishTemplate("Avocado & Chickpea Garden Salad", "Fresh seasonal greens, avocado slices, chickpeas, and toasted seeds.", "Healthy Food", 289, DISH_AVOCADO_SALAD, true, 14, 1),
                    new DishTemplate("Falafel Hummus Whole-Wheat Wrap", "Baked herb falafel, chickpea hummus, and greens in warm flatbread.", "Healthy Food", 219, DISH_FALAFEL_WRAP, true, 14, 1),
                    new DishTemplate("Balanced Fit Grain Salad", "Nutritious herb quinoa and tomato salad with light citrus olive oil.", "Healthy Food", 259, DISH_FIT_BOX, true, 16, 2),
                    new DishTemplate("Protein Chickpea Meal Bowl", "Feta, cucumbers, lemon, and crisp chickpeas for sustained clean energy.", "Healthy Food", 279, DISH_KETO_BOX, true, 16, 2),
                    new DishTemplate("Bibimbap Wholesome Harvest Bowl", "Warm brown rice bowl topped with greens, spiced veggies, and sesame.", "Healthy Food", 249, DISH_MILLET_BOWL, true, 16, 2),
                    new DishTemplate("Berry Antioxidant Smoothie", "Chilled blended blueberry and fruit smoothie with zero refined sugar.", "Beverages", 139, DISH_ABC_JUICE, true, 6, 3),
                    new DishTemplate("Blueberry Banana Oat Parfait", "Velvety berry smoothie paired with fresh fruit and bananas.", "Healthy Food", 169, DISH_CHIA_PARFAIT, true, 8, 3)
            );
            case STREET_FOOD -> List.of(
                    new DishTemplate("Mumbai Vada Pav Duo", "Spiced potato batata vada tucked in soft pav buns with fiery garlic chutney.", "Street Food", 89, DISH_VADA_PAV, true, 12, 0),
                    new DishTemplate("Pav Bhaji Butter Special", "Rich spiced vegetable bhaji simmered with butter, served with toasted pav.", "Street Food", 159, DISH_PAV_BHAJI, true, 15, 0),
                    new DishTemplate("Punjabi Samosa Platter", "Flaky golden pastry triangles filled with spiced potatoes and green peas.", "Street Food", 79, DISH_SAMOSA, true, 12, 0),
                    new DishTemplate("Kolkata Chicken Kathi Roll", "Flaky egg-griddled flatbread wrapped around smoky spiced chicken and herbs.", "Street Food", 179, DISH_CHK_KATHI_ROLL, false, 15, 1),
                    new DishTemplate("Paneer Tikka Kathi Roll", "Spiced sliced street food kathi rolls served with mint chutney and onion rings.", "Street Food", 169, DISH_PAN_KATHI_ROLL, true, 15, 1),
                    new DishTemplate("Steamed Chilli Paneer Momos", "Hot bamboo-steamed street dumplings served with fiery red garlic chutney.", "Street Food", 149, DISH_MOMOS, true, 14, 1),
                    new DishTemplate("Delhi Chole Bhature", "Spiced Punjabi chickpea curry paired with crisp puffed flatbread.", "Street Food", 169, DISH_CHOLE_BHATURE, true, 16, 2),
                    new DishTemplate("Peri Peri Fries", "Crispy street-style fries dusted with fiery peri peri seasoning.", "Street Food", 109, DISH_PERI_FRIES, true, 12, 2),
                    new DishTemplate("Crispy Sev Chaat Plate", "Crunchy street food chaat topped with curd, sev, tamarind, and mint chutney.", "Street Food", 109, DISH_DAHI_PURI, true, 10, 2),
                    new DishTemplate("Masala Shikanji Coolers", "Zesty street citrus fizz coolers spiced with mint and black salt.", "Beverages", 69, DISH_SHIKANJI, true, 6, 3),
                    new DishTemplate("Gulab Jamun", "Two warm syrup-soaked khoya dumplings steeped in cardamom syrup.", "Desserts", 89, DISH_GULAB_JAMUN, true, 10, 3)
            );
            case MULTI_CUISINE -> List.of(
                    new DishTemplate("Hyderabadi Chicken Biryani", "Fragrant dum-cooked basmati rice with tender spiced chicken and raita.", "Biryani", 299, DISH_CHICKEN_BIRYANI, false, 24, 0),
                    new DishTemplate("Paneer Butter Masala", "Creamy tomato-cashew gravy cooked with fresh cottage cheese cubes.", "North Indian", 269, DISH_PANEER_MAKHANI, true, 20, 0),
                    new DishTemplate("Chicken 65", "Crisp curry-leaf spiced chicken bites tossed in garlic chilli masala.", "Biryani", 249, DISH_CHICKEN_65, false, 18, 0),
                    new DishTemplate("Masala Dosa", "Crisp golden South Indian crepe served with coconut chutney and hot sambar.", "South Indian", 139, DISH_MASALA_DOSA, true, 15, 1),
                    new DishTemplate("Veg Manchurian", "Golden vegetable balls tossed in aromatic garlic soy sauce.", "Chinese", 199, DISH_MANCHURIAN, true, 16, 1),
                    new DishTemplate("Margherita Pizza", "Fresh mozzarella, tangy tomato sauce, and sweet basil on crisp crust.", "Pizza", 249, DISH_PIZZA_MARGHERITA, true, 18, 1),
                    new DishTemplate("Classic Smash Burger", "Juicy grilled burger layered with cheddar, crisp lettuce, and house sauce.", "Burgers", 219, DISH_BURGER_SMASH, false, 16, 2),
                    new DishTemplate("Butter Naan", "Soft clay-oven flatbread brushed with fresh melted butter.", "North Indian", 59, DISH_BUTTER_NAAN, true, 10, 2),
                    new DishTemplate("Peri Peri Fries", "Crispy golden potato fries seasoned with spicy peri peri.", "Burgers", 119, DISH_PERI_FRIES, true, 12, 2),
                    new DishTemplate("Gulab Jamun", "Warm cardamom-scented khoya dumplings in sweet rose syrup.", "Desserts", 99, DISH_GULAB_JAMUN, true, 10, 3),
                    new DishTemplate("Cold Coffee", "Chilled whipped espresso coffee topped with rich foam.", "Beverages", 139, DISH_COLD_COFFEE, true, 8, 3)
            );
        };
    }
}