package com.chroniclecaravans;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Every feature has its own switch or dial (config/chroniclecaravans-common.toml). */
public final class CCConfig {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue VISIT_INTERVAL = B
            .comment("Average time between two caravan visits at the same milestone, in seconds.")
            .defineInRange("visitIntervalSeconds", 1200, 60, 86400);
    public static final ModConfigSpec.IntValue FIRST_VISIT_DELAY = B
            .comment("Delay before the very first caravan reaches a freshly placed milestone, in seconds.")
            .defineInRange("firstVisitDelaySeconds", 150, 10, 86400);
    public static final ModConfigSpec.IntValue HALT_TIME = B
            .comment("How long a caravan stays at a milestone before moving on, in seconds.")
            .defineInRange("haltSeconds", 180, 20, 3600);
    public static final ModConfigSpec.IntValue MAX_CARAVANS = B
            .comment("Maximum number of caravans on the roads of the world (loaded or not). Caravans travel from stop to stop:",
                    "a stop that waits gets a caravan that is free nearby before a new one is ever created.")
            .defineInRange("maxActiveCaravans", 3, 1, 32);
    public static final ModConfigSpec.IntValue NEW_CARAVAN_COOLDOWN = B
            .comment("Shortest time between the arrivals of two brand new caravans in the world, in seconds.")
            .defineInRange("newCaravanCooldownSeconds", 600, 0, 86400);
    public static final ModConfigSpec.BooleanValue WAGON_ENABLED = B
            .comment("Caravans travel with a covered wagon pulled by a draft llama.")
            .define("wagonEnabled", true);
    public static final ModConfigSpec.IntValue MIN_LLAMAS = B
            .comment("Smallest number of pack llamas walking behind the wagon (the draft llama is not counted).")
            .defineInRange("minLlamas", 1, 0, 6);
    public static final ModConfigSpec.IntValue MAX_LLAMAS = B
            .comment("Largest number of pack llamas walking behind the wagon (the draft llama is not counted).")
            .defineInRange("maxLlamas", 2, 0, 6);
    public static final ModConfigSpec.IntValue LINK_RANGE = B
            .comment("Two milestones closer than this (in blocks) are linked: caravans travel from one to the other.")
            .defineInRange("milestoneLinkRange", 320, 32, 2048);
    public static final ModConfigSpec.IntValue SEA_RANGE = B
            .comment("Two harbor stops closer than this (in blocks) are linked by sea: they share a trade network and count as a built road, so ferries and ships can join islands and coasts.")
            .defineInRange("harborLinkRange", 960, 32, 4096);
    public static final ModConfigSpec.IntValue CALL_COOLDOWN = B
            .comment("Cooldown after hiring a caravan with an emerald block, in seconds.")
            .defineInRange("hireCooldownSeconds", 600, 0, 86400);

    public static final ModConfigSpec.BooleanValue VILLAGE_STOPS = B
            .comment("Village bells are caravan stops too: caravans travel between villages without any milestone.")
            .define("villageStops", true);

    public static final ModConfigSpec.BooleanValue ROADS_ENABLED = B
            .comment("Caravans prefer walking on road blocks (block tag chroniclecaravans:roads) and are faster on them.")
            .define("roadsEnabled", true);
    public static final ModConfigSpec.DoubleValue OFF_ROAD_PENALTY = B
            .comment("Extra pathfinding cost of every block that is not a road. Higher = caravans make longer detours to stay on roads.")
            .defineInRange("offRoadPenalty", 2.0, 0.0, 16.0);
    public static final ModConfigSpec.DoubleValue ROAD_SPEED_BONUS = B
            .comment("Speed bonus on road blocks (0.3 = +30%).")
            .defineInRange("roadSpeedBonus", 0.3, 0.0, 2.0);

    public static final ModConfigSpec.BooleanValue AMBUSH_ENABLED = B
            .comment("Bandits may ambush a caravan while a player is nearby (never in Peaceful).")
            .define("ambushEnabled", true);
    public static final ModConfigSpec.DoubleValue AMBUSH_CHANCE = B
            .comment("Chance of an ambush, checked every 10 seconds while a player is within 48 blocks (0.015 = 1.5%). At most one ambush per caravan.")
            .defineInRange("ambushChance", 0.015, 0.0, 1.0);

    public static final ModConfigSpec.BooleanValue REPUTATION_ENABLED = B
            .comment("If false, every player sees the full stock of every caravan and guild experience is not tracked.")
            .define("reputationEnabled", true);
    public static final ModConfigSpec.BooleanValue ANNOUNCEMENTS = B
            .comment("Chat messages when a caravan arrives, leaves or is attacked.")
            .define("announcements", true);

    public static final ModConfigSpec.BooleanValue WEATHER = B
            .comment("Weather matters: rain slows caravans down by a quarter, thunderstorms make them camp until the storm passes.")
            .define("weatherEffects", true);
    public static final ModConfigSpec.BooleanValue NIGHT_CAMPS = B
            .comment("At night, a travelling caravan with no inn within reach makes camp until morning (you can still trade with it).")
            .define("nightCamps", true);
    public static final ModConfigSpec.BooleanValue CAMPFIRES = B
            .comment("Camping caravans light a campfire beside the road (removed when they leave).")
            .define("campfires", true);
    public static final ModConfigSpec.BooleanValue MARKET_PRICES = B
            .comment("Supply and demand: goods sold a lot are paid less, goods bought a lot cost more (it fades by half every day),",
                    "plus a daily shortage and surplus per region.")
            .define("marketPrices", true);
    public static final ModConfigSpec.BooleanValue FREIGHT = B
            .comment("Freight: parcels and loading docks, carried by the caravans from stop to stop.")
            .define("freightEnabled", true);
    public static final ModConfigSpec.BooleanValue TRADING_POSTS = B
            .comment("Trading posts trade on their own with the caravans halting nearby.")
            .define("tradingPostsEnabled", true);
    public static final ModConfigSpec.BooleanValue REDSTONE = B
            .comment("Milestones give a comparator signal (caravan coming / halted) and a redstone pulse calls a caravan,",
                    "paid with an emerald block from a container next to the milestone.")
            .define("redstoneMilestones", true);
    public static final ModConfigSpec.BooleanValue RELAYS = B
            .comment("Relay charters raise a milestone's tier: it then takes several caravans at once, one per hitching post nearby,",
                    "and caravans come more often.")
            .define("relayMilestones", true);
    public static final ModConfigSpec.IntValue MAX_TIER = B
            .comment("Highest tier of a milestone (1 = no upgrades).")
            .defineInRange("maxMilestoneTier", 4, 1, 4);
    public static final ModConfigSpec.BooleanValue PARKING = B
            .comment("Caravans park their train (off the road, or at a hitching post) before going to bed at an inn",
                    "or to an upgraded milestone that already has a caravan.")
            .define("parking", true);
    public static final ModConfigSpec.BooleanValue TOWNS = B
            .comment("Merchant towns: a prosperous relay is founded as a hamlet and grows into a trade city, building by building.")
            .define("merchantTowns", true);
    public static final ModConfigSpec.IntValue TOWN_TIER = B
            .comment("Relay tier a milestone needs before a town can be founded around it.")
            .defineInRange("townMinimumTier", 2, 1, 4);
    public static final ModConfigSpec.DoubleValue TOWN_GROWTH = B
            .comment("Prosperity needed for each town level, as a multiple of the default (60, 250, 600, 1200).")
            .defineInRange("townProsperityScale", 1.0, 0.05, 20.0);
    public static final ModConfigSpec.IntValue TOWN_BUILD_SPEED = B
            .comment("Blocks the town's builders lay per second.")
            .defineInRange("townBuildSpeed", 8, 1, 400);
    public static final ModConfigSpec.BooleanValue TOWN_VILLAGERS = B
            .comment("Villagers move into the town: three settlers when it is founded, two per house, with jobs that suit the town's profession.",
                    "A town also replaces villagers it loses (one every five minutes).")
            .define("townVillagers", true);
    public static final ModConfigSpec.IntValue TOWN_RADIUS = B
            .comment("How far from its milestone a town lays out its plots, in blocks.")
            .defineInRange("townRadius", 48, 16, 128);
    public static final ModConfigSpec.ConfigValue<String> TOWN_DISABLED = B
            .comment("Buildings the towns never build, separated by commas (town_hall, stall, house, well, warehouse, inn, stable,",
                    "watchtower). They count as built for the town's growth but bring nothing. Owners can also skip a building in the town's ledger.")
            .define("townDisabledBuildings", "");

    // ---------------------------------------------------------------- frontier: bells, villages, income
    public static final ModConfigSpec.BooleanValue BELL_UNBREAKABLE = B
            .comment("Village bells cannot be broken or placed freely. A Founder Bell (/foundbell) founds a new village, and only the team that placed it can pick it up again.",
                    "false = vanilla bells.")
            .define("bellUnbreakable", true);
    public static final ModConfigSpec.BooleanValue CAP_TRADING = B
            .comment("Villagers farther than tradeRadius from their village bell close the trade window.")
            .define("capTrading", true);
    public static final ModConfigSpec.IntValue TRADE_RADIUS = B
            .comment("How far from its bell a villager still trades, in blocks.")
            .defineInRange("tradeRadius", 48, 8, 256);
    public static final ModConfigSpec.BooleanValue CAP_BREEDING = B
            .comment("Baby villagers are only born within breedRadius blocks of a village bell.")
            .define("capBreeding", true);
    public static final ModConfigSpec.IntValue BREED_RADIUS = B
            .comment("How far from a bell a baby villager may be born, in blocks.")
            .defineInRange("breedRadius", 48, 8, 256);
    public static final ModConfigSpec.BooleanValue DISABLE_TRADER = B
            .comment("Turns the vanilla wandering trader off (gamerule doTraderSpawning): caravans replace it.")
            .define("disableWanderingTrader", true);
    public static final ModConfigSpec.IntValue FOUNDER_COST = B
            .comment("Emeralds a Founder Bell costs (/foundbell). 0 = free.")
            .defineInRange("founderBellCost", 64, 0, 4096);
    public static final ModConfigSpec.IntValue FOUNDER_SETTLERS = B
            .comment("Villagers that arrive when a Founder Bell is placed, and that the village keeps (one replacement every five minutes). They get jobs that suit the village's profession. 0 = none.")
            .defineInRange("founderSettlers", 3, 0, 12);
    public static final ModConfigSpec.BooleanValue VILLAGE_JOBS = B
            .comment("The bell decides the jobs of the villagers of its village (a mining village has masons and toolsmiths...). Every adult villager gets one, and workstation blocks only pick among the village's own jobs.",
                    "Villagers with trade experience keep the job they have. Workstations are still needed for villagers to restock.")
            .define("villageJobs", true);
    public static final ModConfigSpec.BooleanValue MENUS = B
            .comment("Right-clicking a village bell or a milestone opens a menu (claim, collect, caravans, travel, books, professions, party). Sneak-click keeps the old behaviour. False: chat and commands only.")
            .define("menus", true);
    public static final ModConfigSpec.BooleanValue RIDE = B
            .comment("Whether /caravanride sells passage to linked stops (with a caravan standing nearby).")
            .define("caravanRide", true);
    public static final ModConfigSpec.IntValue FARE_BASE = B
            .comment("Base fare of a caravan passage, in emeralds.")
            .defineInRange("fareBase", 6, 0, 64);
    public static final ModConfigSpec.IntValue FARE_PER_100 = B
            .comment("Emeralds added to the fare per 100 blocks of the journey.")
            .defineInRange("farePer100Blocks", 2, 0, 32);
    public static final ModConfigSpec.IntValue PASS_DAYS = B
            .comment("How many days the free passages earned by guarding a caravan stay good (0: guards earn no passages).")
            .defineInRange("guardPassDays", 7, 0, 365);
    public static final ModConfigSpec.BooleanValue GUARD = B
            .comment("Whether players can sign on with /caravanguard as a caravan's guard for a stint (a wage and guild reputation on arrival).")
            .define("caravanGuard", true);
    public static final ModConfigSpec.DoubleValue ORDER_MARKUP = B
            .comment("Price multiplier of a book ordered with /caravanorder instead of waiting for it to be on the caravans' shelf (mending 38 -> 57 at 1.5).")
            .defineInRange("specialOrderMarkup", 1.5, 1.0, 4.0);
    public static final ModConfigSpec.IntValue ORDER_DAYS = B
            .comment("How many days an order waits for a caravan to bring it.")
            .defineInRange("specialOrderDays", 7, 1, 60);
    public static final ModConfigSpec.IntValue CLAIM_COST = B
            .comment("Emeralds to claim a village, times the number of villages you will own.")
            .defineInRange("villageClaimCost", 24, 0, 4096);
    public static final ModConfigSpec.IntValue PROTECT_RADIUS = B
            .comment("Only the owning team may break or place blocks this close to a claimed village bell (operators excepted). 0 = off.")
            .defineInRange("villageProtectRadius", 40, 0, 128);
    public static final ModConfigSpec.BooleanValue VILLAGE_INCOME = B
            .comment("Claimed villages pay emeralds (and goods) to their owners over time.")
            .define("villageIncome", true);
    public static final ModConfigSpec.DoubleValue INCOME_SCALE = B
            .comment("Multiplier on all village income.")
            .defineInRange("villageIncomeScale", 1.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue RAID_CHANCE = B
            .comment("Chance of a bandit raid per hour the profit waits, before defenders. 0 = no raids.")
            .defineInRange("villageRaidChancePerHour", 0.12, 0.0, 1.0);

    public static final ModConfigSpec.IntValue MAX_PROFESSIONS = B
            .comment("How many professions a player can hold at once.")
            .defineInRange("maxProfessions", 2, 1, 7);
    public static final ModConfigSpec.IntValue SWAP_COST = B
            .comment("Emeralds to swap one profession for another (joining a free slot is free).")
            .defineInRange("professionSwapCost", 32, 0, 4096);
    public static final ModConfigSpec.BooleanValue STARTER_KITS = B
            .comment("A profession gives a starter kit (tools, food and a few emeralds), once per player and profession.")
            .define("starterKits", true);
    public static final ModConfigSpec.BooleanValue PROFESSION_DISCOUNT = B
            .comment("A villager of your own trade gives you the Hero of the Village discount (merchants: every villager).")
            .define("professionDiscount", true);
    public static final ModConfigSpec.BooleanValue GIVE_HANDBOOK = B
            .comment("Every player gets the Frontier Handbook the first time they join. /handbook gives a new copy.")
            .define("giveHandbook", true);

    public static final ModConfigSpec SPEC = B.build();

    private CCConfig() {}
}
