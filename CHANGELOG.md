# Changelog

## 2.2.0

The frontier module: villages as places with a profession, a bell and an owner. No other mod needed.

- **The bell sets the village's profession**: farming, hunting, mining, military, merchant or harbor, rolled by dice weighted by biome (mountains lean mining, plains farming, coasts harbor, never absolute). Caravans stock goods by it. Ringing a bell shows it.
- **Villagers belong to their bell**: farther than `tradeRadius` (48) from it they will not trade, and babies are only born within `breedRadius` (48) of a bell. Both can be switched off (`capTrading`, `capBreeding`).
- **Bells are unbreakable** (`bellUnbreakable`), and cannot be placed freely: a **Founder Bell** (`/foundbell`, 64 emeralds) founds a new village. Only the team that placed it can pick it up and move the village.
- **Claim a village**: sneak and right-click its bell (24 emeralds times the villages you will own, 3+ villagers, 128 blocks between villages). Right-click again to collect its profit, up to three hours' worth. The more claimed villages are linked within caravan range, the higher the trade tier and the better the pay; iron golems cut bandit raids. `/villages` lists yours. Parties share villages. Others cannot build or break near your village (`villageProtectRadius`).
- **Caravans carry every profession of the villages linked to their stop**: goods are sorted by profession from the item itself (works for modded items), taken in turn from each linked profession, and every profession in the network adds more goods. A caravan linked to all six carries nearly everything.
- **Maps to villages**: caravans sell maps (a red X) to the nearest known village of each profession the stop is not linked to; the price grows with distance. They can be used to find new villages to link.
- **Ring the bell with an emerald block** in hand to call a caravan to that village (same cooldown as milestones).
- **Guild level and roads count**: the guild level raises settlement rank (more villages allowed) and village pay (+3% per level); every built road between linked villages adds +6% (up to five). Collecting a village's profit earns guild standing.
- **Professions**: farmer, hunter, miner, military, merchant, seafarer, outlaw (`/profession`; two at a time by default, `maxProfessions`). A profession pays villages better (merchants the most, growing with trade tier), gives the Hero of the Village discount from villagers of your trade (merchants: every villager), and a starter kit once. Swapping costs emeralds (`professionSwapCost`); `/professionreset` is for operators.
- **Frontier Handbook**: a written book given on first join (`giveHandbook`) and by `/handbook`.
- **Parties** (`/party create|invite|join|leave`): members share villages, settlement rank and pay. No other mod and no operator rights needed.
- **The bell decides villagers' jobs** (`villageJobs`): every adult villager of a village takes one of its profession's jobs (mining village: masons, toolsmiths, armorers; farming: farmers, shepherds, butchers; merchant: librarians, cartographers, clerics; hunting: fletchers, leatherworkers, butchers; military: armorers, weaponsmiths, fletchers; harbor: fishermen, cartographers, leatherworkers). Workstation blocks can only pick among those jobs, and villagers who have gained experience keep theirs.
- **Caravans are labeled by region and profession** ("Coastal Harbor Caravan", "Plains Farming Caravan"): each comes from a village of a profession weighted by its region, and its stock is that profession's goods plus its region's specialities plus every profession linked to the stop it is bound for.
- **Menus**: right-click a village bell or a milestone for a chest-style menu with claim and collect, calling a caravan, caravan passage and guard duty, ordering books, professions, parties and the handbook. Server-side only (no client mod needed); every button runs the same code as its command, so the commands still work. Sneak-click keeps the old behaviour on a milestone; set `menus = false` to go back to chat and commands.
- **Caravan services**: `/caravanride` (near a caravan) lists the stops linked to it and sells passage for a fare (`fareBase` + `farePer100Blocks`); `/caravanguard` signs you on as guard of a caravan on the road: stay within 48 blocks until it halts at its stop for emeralds, guild reputation and free passages (1 to 3 by distance, up to ten held, good for `guardPassDays`, default 7), and the fare to the stop you escorted it to is free for good. Both can be switched off (`caravanRide`, `caravanGuard`). Guard stints are not saved over a restart.
- **Caravan book shelf and special orders**: every caravan carries a few enchanted books at base price, a different selection each day (six on a caravan from a merchant village); a shelf book costs the dearest price a villager could ask for it (mending 38). `/caravanorder <book>` at a stop orders any other: the next caravan to restock there brings it at a markup (`specialOrderMarkup`, 1.5: mending 57). Villager trades stay random; this is the reliable way to get a particular book.
- **Founder Bells bring settlers**: three villagers arrive with the bell (`founderSettlers`), with jobs that suit the village's profession, and the village replaces lost ones every five minutes.
- **Merchant towns fill with villagers**: three settlers arrive when a hamlet is founded, two more with every house, and the town replaces lost villagers (one every five minutes). Their jobs suit the town's profession (a mining town gets masons and toolsmiths, a merchant town librarians and cartographers).
- The vanilla wandering trader is turned off (`disableWanderingTrader`): caravans replace it. `/bellcheck` (operators) shows which bell a villager is bound to.

## 2.1.0

Thanks to your comments on CurseForge:

- **Plots are found wherever there is room**: the town now tries every spot within its radius, nearest first, instead of a few directions, so a clearing between old buildings or off to the side is found. The radius is a new setting (`townRadius`, 48 blocks by default), and the stable may stand farther from the milestone.
- **Choose a plot yourself**: in the town's ledger, "Choose plot" (or "Move plot") gives a **Plot Stake** for that building. Use it on the ground where the door should open: the building rises behind the stake, facing you, even on land that is not natural. The builders take down whatever stands there (never a container) and leave it by the door. Green sparks show where a plot lies.
- **Skip the buildings you don't want**: click a building in the ledger's list, then "Skip it". A skipped building counts as built for the town's growth but brings nothing (no mayor without the town hall, no villagers without houses...), and the materials already given come back to you. "Build it after all" brings it back. Server owners can leave buildings out for every town with the new `townDisabledBuildings` setting (for example `town_hall, house, watchtower`, handy with villager mods).
- **A milestone next to a village bell becomes the village's stop**: caravans no longer shuttle between a bell and a milestone a few blocks apart, or crowd both. Worlds that already have both are tidied up on their own, and parcels waiting at the bell move to the milestone. Caravans never go from one stop to another less than 10 blocks away.
- The ledger's list now shows every building's state (built, under way, waiting, skipped); click one to see it in the works card.

## 2.0.0

- **Merchant towns**: a relay that prospers grows into a town on its own. Every caravan halt (+10), every deal at a caravan or a trading post (+1) and every parcel sent or delivered (+2) makes a milestone prosper; a relay of tier 2 or more with 60 prosperity is founded as a **Hamlet**, then grows into a **Market Village** (250), a **Town** (600) and a **Trade City** (1,200).
- **Building orders**: each level marks out new plots around the milestone, facing it, on flat natural ground (never over a road, water or anything you built), and leaves a barrel on each. Fill the barrel with planks, logs, stone, glass, wool or iron ingots (any wood, any stone), hand them over from the town's ledger, or let the caravans bring them, paid from the town's treasury (one emerald per eight blocks). Once a plot has everything, a builder comes and the building rises block by block, with a path to the milestone.
- **Thirteen buildings in four levels**, in oak, spruce or sandstone depending on the climate: the **Town Hall** (and its **Mayor**), **Market Stalls** (each makes the deals at the caravans halted in town 4% better, up to three), **Houses** (two villagers move into each), a **Well**, a **Warehouse** (caravans bring twice the materials), an **Inn** (beds and an inn sign: caravans sleep in town), a **Stable** (hitching posts, counted up to 40 blocks from a town's milestone) and a **Watchtower** (no ambush within 64 blocks).
- **The town's ledger**: talk to the mayor, or use the milestone (crouch for its own news), to see the town's level and prosperity, its treasury (the dues each caravan pays: the town's level in emeralds; the owner can withdraw them), its residents, the works under way and what they still need, and every building. A town draws caravans 25% more often per level and makes room for one more caravan on the roads per level.
- **New guide scene, "Merchant Towns"**: hold [W] over a Relay Charter. The guide now has thirteen scenes.
- Everything can be adjusted or switched off in the config: towns, the tier they need, the prosperity per level, the builders' speed, the villagers.

## 1.4.1

- Freight tab: the "On board" column is wider (no more cut-off lines), the caravan ledger is a little taller, and the four steps on how parcels work now fit under the destinations.

## 1.4.0

- **Parcels you can see**: one package tied on the wagon's roof for each parcel the caravan carries (up to six). The caravan interface shows the parcels on board in its header, and the caravan announces how many parcels it leaves with.
- **The Freight tab explains itself**: the parcels on board (destination, size), the parcels waiting at the milestone and, for each one, whether it leaves with this caravan or waits for another going its way. When there is room, the four steps are written at the bottom; the **[?]** button lists them and opens the guide.
- **New guide scene, "Sending a Parcel"**: packing at a halted caravan, waiting at the milestone, boarding (packages on the roof), arrival in a barrel or chest against the destination milestone, unpacking. Hold [W] over a parcel to open it. The guide now has twelve scenes.
- The parcel crate says when the fee is paid and where the parcel will arrive; a parcel's tooltip says how to send and unpack one.

## 1.3.0

- **Relays**: a **Relay Charter** (paper + emerald block + gold ingot + honeycomb) used on a milestone raises it one tier, up to tier 4. A tier 2, 3 or 4 relay takes 2, 3 or 4 caravans at once, and caravans come 3, 6 or 10 times as often. Each caravan beyond the first needs a **Hitching Post** (wooden fence + iron ingot) within 16 blocks. The milestone shows its tier: a gold collar, then guild pennants. Silk Touch keeps the tier.
- **Hitching posts and parking**: when the main spot of a relay is taken, a caravan parks its train at a free hitching post, ties its draft llama to it and walks to the milestone to trade. When it leaves, it walks back to its train first.
- **Inns, for real**: at an inn, the caravan parks its train (at a hitching post near the inn, or on open ground off the road), then the master walks to a free bed and sleeps in it. In the morning he wakes up, walks back to his train and goes on. Doors open for him on the way. Talking to a sleeping master tells you to come back in the morning.
- **Fix: a sleeping caravan was forgotten**: a caravan at an inn (or on its way to one, or camping) still counts for the stop it serves, so no other caravan is sent there in its place. At night, no new caravan sets out from afar: the caravans of the area sleep at the inns or camp. A caravan heading to its inn no longer stops to camp in a thunderstorm.
- Placing a milestone also unlocks the Hitching Post and the Relay Charter recipes.

## 1.2.1

- **Recipes unlock when you place your first milestone**: the Caravan Atlas, the Inn Sign, the Loading Dock and the Trading Post appear in the recipe book as soon as you place a Caravan Milestone. The milestone itself is unlocked by picking up an emerald.

## 1.2.0

- **A new look for every screen**: the caravan interface, the atlas and the new blocks share a hand-drawn "trader's ledger" style: a wooden frame with brass corners, parchment pages, leather tabs, wooden buttons, wax seals and icons, the caravan master's portrait, the colours of his region, one card per offer and the market news of the day.
- **Freight**: send goods with the caravans. In the new **Freight** tab of a halted caravan, pack a parcel for any stop of the network: it travels from stop to stop (over several legs if needed) and lands in a dock or a chest at its destination. Fee: 1 emerald, plus 1 per leg.
- **Supply and demand**: every deal moves the market. Sell a lot of one good and the caravans pay less for it; buy a lot and the price rises. The effect fades by half every day. Each region also has its **news of the day**: a shortage (one request paid 50% more) and a surplus (one good 25% cheaper).
- **Weather and camps**: rain slows the caravans by a quarter. In a thunderstorm, or at night with no inn within reach, they make camp beside the road around a campfire, then set off again.
- **Loading Dock** (barrel + hopper + lead): name it after a stop with an anvil and place it near a milestone: what you put in (with emeralds for the fee) leaves with the next caravan. Unnamed, it receives the deliveries. Hoppers fill a sending dock and empty a receiving one.
- **Trading Post** (chest + emerald + comparator + wool + slab): a market stall that trades on its own with the caravans halting nearby. It sells them what they ask for from its stock, then buys what its orders show. Hoppers in and out, a comparator reads the takings, a redstone signal pauses it.
- **Redstone milestones**: a comparator next to a milestone reads 15 while a caravan halts there and 1 to 7 while one is on its way. A redstone pulse calls a caravan, paid with an emerald block taken from a chest or barrel next to the milestone.
- Docks and trading posts work with the pipes and funnels of other mods.
- Three new guide scenes: weather and camps, freight and docks, redstone and trading posts (eleven in all). Hold [W] over a dock or a trading post to open its scene.
- New config options: `weatherEffects`, `nightCamps`, `campfires`, `marketPrices`, `freightEnabled`, `tradingPostsEnabled`, `redstoneMilestones`.

## 1.1.1

- Atlas: names of nearby places no longer overlap.
- Services tab: says clearly when no other stop is within reach (instead of "every route already has its road").
- An inn without an owner is simply called "Inn".

## 1.1.0

- **New caravan interface**, in four tabs: **Market** (one click to buy, shift-click to buy as much as you can; no more dragging items into slots), **Requests** (goods the caravan pays emeralds for, with how many you have), **Services** and **Guild**.
- **Much better trades**: every region now sells a dozen real specialities in good quantities (32 sandstone, 16 blue ice, 10 iron ingots, diamonds, tridents, totems, heart of the sea...), barters (16 raw iron + 2 emeralds → 2 iron blocks...), asks for 3 goods it lacks, and hides **treasures**: max-level enchanted books (Mending, Fortune III, Efficiency V...) and rarities (sniffer egg, echo shards...). Requests restock at every stop.
- **Guild and skill tree** instead of the old ranks: guild experience gives levels (12), each level a skill point, to spend in three branches of four skills: **Trader** (discounts, better prices for requests, hidden stock), **Protector** (veteran guards, bounties, longer escorts, a free guard at your milestones), **Builder** (faster crews, paved roads with lamp posts, richer inns, caravans on the atlas). Your **title** shows what you do: *Merchant*, *Road Warden*, *Master Builder*...
- **Slower reputation**: one experience point per 10 emeralds traded (instead of one per trade), level 6 needs 150 xp.
- **Escorts**: hire guards for a caravan (14 emeralds, 2 guards for 10 minutes): they follow it and fight off monsters and bandits.
- **Road crews**: from a stop, hire builders who lay the road to the next stop for you (dirt path, plank bridges over water, trees cleared; paved in stone bricks with the skill).
- **Inns**: put up an **Inn Sign** (sign + bed + emerald) near a bed. At nightfall, caravans nearby come to sleep there, safe from bandits; in the morning they restock and pay the innkeeper in the chest or barrel next to the sign.
- **Caravan Atlas** (map + emerald): a map of the stops, inns and routes around you. **Rename** your milestones and the routes from it.
- **Fewer caravans out of nowhere**: caravans now travel from stop to stop. A stop that waits gets a free caravan nearby before a new one is ever created; a caravan asleep in faraway land is moved where it is needed; brand new caravans are rare (`newCaravanCooldownSeconds`) and appear out of sight. Caravans on a circuit head for villages too.
- **A real hitbox for the wagon**: it is solid (you can no longer walk through it), stays on the ground and only tilts gently. The caravan master no longer runs away or gets thrown around when hit.
- **Milestones**: breaking one gives back its lantern only. With **Silk Touch** you get the milestone back, and it keeps its schedule (picking it up and placing it again no longer brings a caravan sooner).
- Two new guide scenes: inns, road crews and escorts (eight scenes in all).

## 1.0.0

- **Caravans visit villages**: every village bell is now a caravan stop, with no milestone needed. Caravans travel between nearby villages and your milestones as one network of trade routes, and follow the village paths. Switch it off with `villageStops` in the config.
- Caravans arrive on a road when there is one, and never appear on a roof.
- New guide scene: "Villages" (six scenes in all).
- **Now on four versions**: NeoForge 1.21.1, Forge 1.21.1, Forge 1.20.1 and NeoForge 26.3.

## 0.2.0

- **A real caravan**: the master now leads a draft llama hitched to a **covered wagon** (new 3D model): spoked wheels with iron tyres that roll as it moves, wooden hoops, cargo crates and barrels, a lantern glowing at the front. The canopy takes the colour of the caravan's home region.
- Pack llamas follow the wagon on leads. The whole train walks exactly in the master's footsteps, so it stays on your roads, even around corners and up slopes; the wagon tilts with the ground.
- Right-click the wagon to trade with the caravan master.
- **Caravan Guide**, in the style of Create's Ponder: hold **[W]** while hovering the Caravan Milestone in your inventory. Five animated 3D scenes (the milestone, trade routes, the caravan, ambushes and reputation, hiring), with text bubbles, a timeline, and a scene you can turn and zoom. Also `/caravanguide [scene]`.
- New config options: `wagonEnabled`; `minLlamas` / `maxLlamas` now count the pack llamas behind the wagon (default 1 to 2).

## 0.1.0

First release (NeoForge 1.21.1).

- **Caravan Milestone**: a lit stone marker (lantern + emerald + 3 stone bricks). Each milestone is a stop for caravans; two milestones within 320 blocks form a trade route.
- **Caravans**: a caravan master leading a line of 2 to 4 pack llamas. They walk to the milestone, halt for three minutes, then set off for the next one.
- **Roads**: caravans prefer road blocks (dirt path, cobblestone, stone bricks, planks, gravel... block tag `chroniclecaravans:roads`) and move 30% faster on them.
- **Regional goods**: 8 home regions (Dunes, Frostlands, Jungle, Highlands, Coast, Marshes, Woodlands, Steppe), each with its own stock. A caravan never comes from the region it visits.
- **Reputation**: trade, host and defend caravans to climb 5 ranks (Stranger → Legend). Higher ranks unlock rarer offers and discounts.
- **Ambushes**: bandits may attack a caravan while you are nearby. Defeat them for reputation, emeralds and a gift.
- **Hire a caravan**: use an Emerald Block on a milestone to call one right away.
- Commands: `/caravans`, `/caravans stops`, and for operators `/caravans summon [region]`, `/caravans ambush`, `/caravans reputation <player> <value>`.
- Every feature can be tuned or switched off in `config/chroniclecaravans-common.toml`.
- English and French.
