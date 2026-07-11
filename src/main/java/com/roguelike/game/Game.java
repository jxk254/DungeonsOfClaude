package com.roguelike.game;

import com.roguelike.combat.Combat;
import com.roguelike.entity.Monster;
import com.roguelike.entity.Player;
import com.roguelike.item.Armor;
import com.roguelike.item.Consumable;
import com.roguelike.item.Item;
import com.roguelike.item.Tome;
import com.roguelike.item.Trinket;
import com.roguelike.item.Weapon;
import com.roguelike.magic.Spell;
import com.roguelike.magic.SpellBook;
import com.roguelike.map.DungeonGenerator;
import com.roguelike.map.Level;
import com.roguelike.map.TileType;
import com.roguelike.util.Point;
import com.roguelike.util.RNG;

import java.awt.event.KeyEvent;
import java.util.List;

/** Owns the model and drives all turn-based logic and input handling. */
public class Game {

    public enum Mode { NORMAL, INVENTORY, SPELLBOOK, TARGETING, LOOK, HELP, DEAD, VICTORY, PICKUP, DROP }

    private static final int FOV_RADIUS = 8;
    public static final int MAP_WIDTH = 72;
    public static final int MAP_HEIGHT = 34;

    /** The eight movement directions (orthogonal + diagonal), used by autoexplore. */
    private static final int[][] DIRS8 = {
            {0, -1}, {0, 1}, {-1, 0}, {1, 0}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1}
    };

    private final MessageLog log = new MessageLog();
    private final Player player;

    private Level level;
    private int depth = 1;
    private Mode mode = Mode.NORMAL;

    private int monstersSlain = 0;
    private int turns = 0;

    // ---- action economy -------------------------------------------------
    /** How near (Chebyshev) a monster must be to wake and join the action economy. */
    private static final int AWARENESS = 10;
    /** Total action-time the player has spent; monsters act to keep pace with it. */
    private double playerClock = 0;

    // Targeting state.
    private Spell pendingSpell;
    private Consumable pendingScroll;
    private boolean pendingRanged;
    private int cursorX, cursorY;

    public Game(Player player) {
        this.player = player;
        enterLevel(1, true);
        log.add("Welcome, " + player.getName() + " the " + player.getRace().displayName
                + " " + player.getCharClass().displayName + "!", MessageLog.SYSTEM);
        log.add("You descend into " + level.theme.name + ". Find the stairs (>) to go deeper.",
                MessageLog.SYSTEM);
    }

    // ---- accessors used by the renderer --------------------------------
    public MessageLog getLog() { return log; }
    public Player getPlayer() { return player; }
    public Level getLevel() { return level; }
    public int getDepth() { return depth; }
    public Mode getMode() { return mode; }
    public int getMonstersSlain() { return monstersSlain; }
    public int getTurns() { return turns; }
    public int getCursorX() { return cursorX; }
    public int getCursorY() { return cursorY; }
    public Spell getPendingSpell() { return pendingSpell; }
    public boolean isOver() { return mode == Mode.DEAD || mode == Mode.VICTORY; }

    // ---- level management ----------------------------------------------
    private void enterLevel(int newDepth, boolean firstTime) {
        this.depth = newDepth;
        this.level = DungeonGenerator.generate(MAP_WIDTH, MAP_HEIGHT, newDepth);
        Point start = level.getEntrance();
        player.setPosition(start.x(), start.y());
        if (!firstTime) player.restBetweenLevels();
        playerClock = 0; // action economy is per-floor; fresh monsters sync on engage
        level.computeFov(player.getX(), player.getY(), FOV_RADIUS);
    }

    private void descend() {
        if (!(level.tileAt(player.getX(), player.getY()) == TileType.STAIRS_DOWN)) {
            log.add("There are no down stairs here.", MessageLog.DEFAULT);
            return;
        }
        enterLevel(depth + 1, false);
        log.add("You descend to level " + depth + " — " + level.theme.name + ".", MessageLog.SYSTEM);
    }

    // ---- top-level input dispatch --------------------------------------
    public void handleKey(int code, char ch) {
        if (mode == Mode.DEAD || mode == Mode.VICTORY) return;
        char lc = Character.toLowerCase(ch);
        switch (mode) {
            case NORMAL -> handleNormalKey(code, lc);
            case INVENTORY -> handleInventoryKey(code, lc);
            case SPELLBOOK -> handleSpellbookKey(code, lc);
            case TARGETING -> handleTargetingKey(code, lc);
            case LOOK -> handleLookKey(code, lc);
            case PICKUP -> handlePickupKey(code, lc);
            case DROP -> handleDropKey(code, lc);
            case HELP -> mode = Mode.NORMAL; // any key closes help
            default -> { }
        }
    }

    private void handleNormalKey(int code, char lc) {
        int[] d = directionFor(code, lc);
        if (d != null) {
            if (d[0] == 0 && d[1] == 0) {
                endPlayerTurn();          // wait
            } else {
                movePlayer(d[0], d[1]);
            }
            return;
        }
        switch (lc) {
            case 'g' -> pickup();
            case 'd' -> startDrop();
            case '>' -> descend();
            case 'i' -> { if (!player.getInventory().isEmpty()) mode = Mode.INVENTORY;
                          else log.add("Your pack is empty.", MessageLog.DEFAULT); }
            case 'c' -> openSpellbook();
            case 'z' -> autoExplore();
            case 'f' -> fireRangedWeapon();
            case 'l' -> beginLook();
            case '?' -> mode = Mode.HELP;
            default -> { }
        }
    }

    // ---- ranged attacks -------------------------------------------------
    private void fireRangedWeapon() {
        Weapon w = player.getEquipment().getWeapon();
        if (w == null || !w.isRanged()) {
            log.add("You have no ranged weapon equipped.", MessageLog.DEFAULT);
            return;
        }
        if (nearestVisibleMonster() == null) {
            log.add("There are no targets in sight.", MessageLog.DEFAULT);
            return;
        }
        pendingRanged = true;
        beginTargeting();
    }

    /** Resolve a shot at the cursor. Returns false (keeping targeting open) if
     *  the cursor is not on a visible living monster. */
    private boolean resolveRangedAttack() {
        Monster target = level.monsterAt(cursorX, cursorY);
        if (target == null || !target.isAlive() || !level.isVisible(cursorX, cursorY)) {
            log.add("There is no target there.", MessageLog.WARN);
            return false;
        }
        Combat.attack(player, target, log);
        if (!target.isAlive()) onMonsterKilled(target);
        return true;
    }

    // ---- look mode ------------------------------------------------------
    private void beginLook() {
        mode = Mode.LOOK;
        cursorX = player.getX();
        cursorY = player.getY();
    }

    private void handleLookKey(int code, char lc) {
        if (code == KeyEvent.VK_ESCAPE || lc == 'l') { mode = Mode.NORMAL; return; }
        int[] d = directionFor(code, lc);
        if (d != null && !(d[0] == 0 && d[1] == 0)) {
            int nx = cursorX + d[0];
            int ny = cursorY + d[1];
            if (level.inBounds(nx, ny)) { cursorX = nx; cursorY = ny; }
        }
    }

    /**
     * Describe everything the player can tell about a tile: the terrain /
     * architecture, plus any creature or item standing on it. Used by the
     * "look" cursor box. Returns lines of text (first line is the heading).
     */
    public List<String> lookAt(int x, int y) {
        List<String> lines = new java.util.ArrayList<>();
        if (!level.inBounds(x, y) || !level.isExplored(x, y)) {
            lines.add("Unknown");
            lines.add("An unexplored area, lost in darkness.");
            return lines;
        }
        boolean visible = level.isVisible(x, y);

        // Creatures and items are only knowable when currently in view.
        if (visible) {
            if (x == player.getX() && y == player.getY()) {
                lines.add("You (" + player.getName() + ")");
                lines.add("The " + player.getRace().displayName + " "
                        + player.getCharClass().displayName + ", level " + player.getLevel() + ".");
                lines.add("HP " + player.getHp() + "/" + player.getMaxHp()
                        + (player.getMaxMp() > 0 ? "   MP " + player.getMp() + "/" + player.getMaxMp() : ""));
            } else {
                Monster m = level.monsterAt(x, y);
                if (m != null) {
                    lines.add(m.getName() + (m.isBoss() ? "  [BOSS]" : ""));
                    lines.add(describeMonster(m));
                    lines.add("HP " + m.getHp() + "/" + m.getMaxHp() + "   attack +" + m.attackPower()
                            + "   def " + m.defensePower());
                    lines.add(String.format("Speed: move %.1f  attack %.1f", m.moveSpeed(), m.attackSpeed()));
                    String status = monsterStatus(m);
                    if (!status.isEmpty()) lines.add(status);
                }
            }
            List<Item> ground = level.itemsAt(x, y);
            if (ground.size() == 1) {
                Item item = ground.get(0);
                lines.add("Item: " + item.getName());
                lines.add(describeItem(item));
                if (item.getMinDepth() > 1) {
                    lines.add("Seldom found above depth " + item.getMinDepth() + ".");
                }
            } else if (ground.size() > 1) {
                lines.add("Items (" + ground.size() + "):");
                for (Item item : ground) lines.add("  " + item.getName());
            }
        }

        // Terrain / architecture is always described (from memory if explored).
        String[] terrain = describeTerrain(x, y);
        lines.add(terrain[0]);
        lines.add(terrain[1]);
        if (!visible) lines.add("(remembered, not currently in view)");
        return lines;
    }

    private String describeMonster(Monster m) {
        String trait = switch (m.getTrait()) {
            case RANGED -> "Strikes from a distance.";
            case POISON -> "Its attacks inflict poison.";
            case CONFUSE -> "Its presence can leave you confused.";
            case REGEN -> "It steadily regenerates its wounds.";
            case FIRE -> "Wreathed in flame; deals extra fire damage.";
            default -> "A dangerous melee attacker.";
        };
        return trait;
    }

    private String monsterStatus(Monster m) {
        StringBuilder sb = new StringBuilder();
        if (m.isPoisoned()) sb.append("poisoned ");
        if (m.isConfused()) sb.append("confused ");
        return sb.toString().trim().isEmpty() ? "" : "Afflicted: " + sb.toString().trim();
    }

    private String describeItem(Item item) {
        if (item instanceof Weapon w) {
            return "Weapon — " + w.damageString()
                    + (w.isTwoHanded() ? ", two-handed" : "")
                    + (w.isRanged() ? ", ranged (range " + w.range() + ", press f)" : "");
        }
        if (item instanceof Armor a) {
            String slot = switch (a.getSlot()) {
                case SHIELD -> "Shield";
                case HELMET -> "Helmet";
                case GLOVES -> "Gloves";
                case BOOTS -> "Boots";
                case CLOAK -> "Cloak";
                default -> "Body armour";
            };
            return slot + " — +" + a.getDefense() + " defence";
        }
        if (item instanceof Trinket t) {
            return (t.getSlot() == Trinket.Slot.RING ? "Ring" : "Amulet") + " — " + t.bonusString();
        }
        if (item instanceof Tome tm) {
            Spell sp = SpellBook.get(tm.getSpellId());
            return "Spell tome — teaches " + sp.name + " (needs INT " + sp.minInt
                    + ", costs " + sp.mpCost + " MP to cast)";
        }
        if (item instanceof Consumable) {
            return "Consumable — quaff or read it from your pack (i).";
        }
        return "An object of uncertain purpose.";
    }

    private String[] describeTerrain(int x, int y) {
        TileType t = level.tileAt(x, y);
        var theme = level.theme;
        return switch (t) {
            case WALL -> new String[]{"Wall", theme.wallDesc + " Blocks movement and sight."};
            case FLOOR -> new String[]{"Floor", theme.floorDesc + " You can walk here."};
            case DECOR_FLOOR -> new String[]{"Floor", theme.decorFloorDesc + " Passable."};
            case DECOR_BLOCK -> new String[]{"Obstruction", theme.decorBlockDesc
                    + " Blocks movement and sight."};
            case STAIRS_DOWN -> new String[]{"Stairs down", "A staircase descending deeper. Press > here."};
            case STAIRS_UP -> new String[]{"Stairs up", "A staircase back the way you came."};
            default -> new String[]{"Ground", "Unremarkable ground."};
        };
    }

    // ---- movement & melee ----------------------------------------------
    private void movePlayer(int dx, int dy) {
        if (player.isConfused() && RNG.chance(0.5)) {
            dx = RNG.between(-1, 1);
            dy = RNG.between(-1, 1);
        }
        int nx = player.getX() + dx;
        int ny = player.getY() + dy;

        Monster m = level.monsterAt(nx, ny);
        if (m != null) {
            Combat.attack(player, m, log);
            if (!m.isAlive()) onMonsterKilled(m);
            endPlayerTurn(weaponCost());
            return;
        }
        if (level.isWalkable(nx, ny)) {
            player.setPosition(nx, ny);
            describeTile();
            endPlayerTurn();
        } else {
            // Bumping a wall doesn't cost a turn.
        }
    }

    private void describeTile() {
        List<Item> here = level.itemsAt(player.getX(), player.getY());
        if (here.size() == 1) {
            log.add("You see here a " + here.get(0).getName() + " (press g to pick up).", MessageLog.DEFAULT);
        } else if (here.size() > 1) {
            log.add("You see a pile of " + here.size() + " items here (press g to pick up).", MessageLog.DEFAULT);
        }
        TileType t = level.tileAt(player.getX(), player.getY());
        if (t == TileType.STAIRS_DOWN) {
            log.add("A staircase leads down. Press > to descend.", MessageLog.SYSTEM);
        }
    }

    // ---- autoexplore ----------------------------------------------------
    /**
     * Travel toward the nearest unexplored area, one step at a time, taking a
     * real turn per move (so monsters act). Halts the moment an enemy or a
     * previously-unseen item comes into view, or when nothing reachable is left
     * to explore. Each step runs a breadth-first search over known-walkable
     * tiles (8-directional, so diagonals are used) for the shortest route to the
     * nearest "frontier" — an explored tile bordering the unknown.
     */
    private void autoExplore() {
        if (player.isConfused()) {
            log.add("You are too disoriented to explore carefully.", MessageLog.WARN);
            return;
        }
        Monster inSight = nearestVisibleMonster();
        if (inSight != null) {
            log.add("Not while the " + inSight.getName() + " is in sight.", MessageLog.WARN);
            return;
        }
        // Items already visible are ignored, so pressing z again walks past them.
        java.util.Set<Long> knownItems = visibleItemKeys();

        int maxSteps = level.width * level.height * 2;
        boolean movedAny = false;
        String stop = null;
        for (int i = 0; i < maxSteps; i++) {
            int[] dir = stepTowardUnexplored();
            if (dir == null) {
                stop = movedAny ? "You have explored everything you can reach here."
                                : "There is nothing left to explore here.";
                break;
            }
            int px = player.getX(), py = player.getY();
            movePlayer(dir[0], dir[1]);
            if (mode == Mode.DEAD || mode == Mode.VICTORY) return;
            if (player.getX() == px && player.getY() == py) { // blocked unexpectedly
                stop = "Your way is blocked.";
                break;
            }
            movedAny = true;

            Monster spotted = nearestVisibleMonster();
            if (spotted != null) {
                stop = "You spot the " + spotted.getName() + " and stop.";
                break;
            }
            Item item = firstNewVisibleItem(knownItems);
            if (item != null) {
                stop = "You spot " + item.getName() + " nearby and stop.";
                break;
            }
        }
        log.add(stop == null ? "Autoexplore stops." : stop, MessageLog.SYSTEM);
    }

    private long cellKey(int x, int y) {
        return (long) y * level.width + x;
    }

    private java.util.Set<Long> visibleItemKeys() {
        java.util.Set<Long> keys = new java.util.HashSet<>();
        for (int y = 0; y < level.height; y++) {
            for (int x = 0; x < level.width; x++) {
                if (level.isVisible(x, y) && level.itemAt(x, y) != null) keys.add(cellKey(x, y));
            }
        }
        return keys;
    }

    private Item firstNewVisibleItem(java.util.Set<Long> ignore) {
        for (int y = 0; y < level.height; y++) {
            for (int x = 0; x < level.width; x++) {
                if (level.isVisible(x, y) && level.itemAt(x, y) != null && !ignore.contains(cellKey(x, y))) {
                    return level.itemAt(x, y);
                }
            }
        }
        return null;
    }

    /**
     * BFS from the player over known-walkable, monster-free tiles for the
     * nearest frontier. Returns the first step {dx,dy} of the shortest path to
     * it, or null if none is reachable (level fully explored).
     */
    private int[] stepTowardUnexplored() {
        int w = level.width, h = level.height;
        int sx = player.getX(), sy = player.getY();
        boolean[][] seen = new boolean[h][w];
        int[][] fromX = new int[h][w];
        int[][] fromY = new int[h][w];
        java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>();
        queue.add(new int[]{sx, sy});
        seen[sy][sx] = true;
        int[] goal = null;
        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            int cx = c[0], cy = c[1];
            if ((cx != sx || cy != sy) && isFrontier(cx, cy)) { goal = c; break; }
            for (int[] d : DIRS8) {
                int nx = cx + d[0], ny = cy + d[1];
                if (!level.inBounds(nx, ny) || seen[ny][nx]) continue;
                if (!level.isExplored(nx, ny) || !level.isWalkable(nx, ny)) continue;
                if (level.monsterAt(nx, ny) != null) continue;
                seen[ny][nx] = true;
                fromX[ny][nx] = cx;
                fromY[ny][nx] = cy;
                queue.add(new int[]{nx, ny});
            }
        }
        if (goal == null) return null;
        int gx = goal[0], gy = goal[1];
        while (!(fromX[gy][gx] == sx && fromY[gy][gx] == sy)) {
            int px = fromX[gy][gx], py = fromY[gy][gx];
            gx = px;
            gy = py;
        }
        return new int[]{gx - sx, gy - sy};
    }

    /** An explored, walkable tile adjacent to at least one still-unexplored tile. */
    private boolean isFrontier(int x, int y) {
        if (!level.isWalkable(x, y)) return false;
        for (int[] d : DIRS8) {
            int nx = x + d[0], ny = y + d[1];
            if (level.inBounds(nx, ny) && !level.isExplored(nx, ny)) return true;
        }
        return false;
    }

    private void onMonsterKilled(Monster m) {
        monstersSlain++;
        log.add("You have slain the " + m.getName() + "! (+" + m.getXpReward() + " xp)",
                MessageLog.GOOD);
        if (player.gainXp(m.getXpReward())) {
            log.add("You reach experience level " + player.getLevel() + "!", MessageLog.WARN);
        }
        if (RNG.chance(0.6)) {
            int gold = RNG.between(1, 6) + depth * 2;
            player.addGold(gold);
        }
        if (m.isBoss()) {
            mode = Mode.VICTORY;
        }
    }

    // ---- items ----------------------------------------------------------
    private void pickup() {
        List<Item> here = level.itemsAt(player.getX(), player.getY());
        if (here.isEmpty()) {
            log.add("There is nothing here to pick up.", MessageLog.DEFAULT);
        } else if (here.size() == 1) {
            pickUpItem(here.get(0));
        } else {
            mode = Mode.PICKUP; // several items here — let the player choose one
        }
    }

    /** Move one ground item at the player's feet into the pack (costs a turn). */
    private void pickUpItem(Item item) {
        if (player.getInventory().add(item)) {
            level.removeItem(player.getX(), player.getY(), item);
            log.add("You pick up the " + item.getName() + ".", MessageLog.GOOD);
            endPlayerTurn();
        } else {
            log.add("Your pack is full!", MessageLog.WARN);
        }
    }

    /** Pick-up selection: a letter grabs that item from the pile underfoot. */
    private void handlePickupKey(int code, char lc) {
        if (code == KeyEvent.VK_ESCAPE || lc == 'g') { mode = Mode.NORMAL; return; }
        List<Item> here = level.itemsAt(player.getX(), player.getY());
        int index = lc - 'a';
        if (index < 0 || index >= here.size()) return;
        Item item = here.get(index);
        mode = Mode.NORMAL;
        pickUpItem(item);
    }

    private void startDrop() {
        if (player.getInventory().isEmpty()) {
            log.add("You have nothing to drop.", MessageLog.DEFAULT);
            return;
        }
        mode = Mode.DROP;
    }

    /** Drop selection: a letter drops that pack item onto the floor underfoot. */
    private void handleDropKey(int code, char lc) {
        if (code == KeyEvent.VK_ESCAPE || lc == 'd') { mode = Mode.NORMAL; return; }
        int index = lc - 'a';
        Item item = player.getInventory().get(index);
        if (item == null) return;
        player.getInventory().remove(index);
        level.addItem(player.getX(), player.getY(), item);
        log.add("You drop the " + item.getName() + ".", MessageLog.DEFAULT);
        mode = Mode.NORMAL;
        endPlayerTurn();
    }

    private void handleInventoryKey(int code, char lc) {
        if (code == KeyEvent.VK_ESCAPE || lc == 'i') { mode = Mode.NORMAL; return; }
        int index = lc - 'a';
        Item item = player.getInventory().get(index);
        if (item == null) return;
        if (item instanceof Consumable c) {
            mode = Mode.NORMAL;
            useConsumable(c, index);
        } else if (item instanceof Tome t) {
            mode = Mode.NORMAL;
            readTome(t, index);
        } else if (item instanceof Weapon || item instanceof Armor || item instanceof Trinket) {
            equip(item, index);
            mode = Mode.NORMAL;
        }
    }

    private void readTome(Tome tome, int index) {
        Spell spell = SpellBook.get(tome.getSpellId());
        if (player.knowsSpell(spell)) {
            log.add("You already know " + spell.name + ".", MessageLog.DEFAULT);
            return; // keep the tome; no turn spent
        }
        if (player.effIntelligence() < spell.minInt) {
            log.add("The " + tome.getName() + " is beyond you — it demands INT "
                    + spell.minInt + " (you have " + player.effIntelligence() + ").", MessageLog.WARN);
            return; // keep the tome to study once you are wiser
        }
        player.learnSpell(spell);
        player.getInventory().remove(index);
        log.add("You study the tome and learn " + spell.name + "! Cast it with z.", MessageLog.MAGIC);
        endPlayerTurn();
    }

    private void equip(Item item, int index) {
        player.getInventory().remove(index);
        Item displaced;
        if (item instanceof Weapon w) {
            displaced = player.getEquipment().equip(w);
            if (w.isTwoHanded()) {
                Armor sh = player.getEquipment().unequipShield();
                if (sh != null) giveOrDrop(sh);
            }
            log.add("You wield the " + w.getName() + " (" + w.damageString() + ").", MessageLog.GOOD);
        } else if (item instanceof Trinket t) {
            displaced = player.getEquipment().equip(t);
            log.add("You put on the " + t.getName() + " (" + t.bonusString() + ").", MessageLog.GOOD);
        } else {
            Armor a = (Armor) item;
            displaced = player.getEquipment().equip(a);
            log.add("You don the " + a.getName() + " (+" + a.getDefense() + " def).", MessageLog.GOOD);
        }
        if (displaced != null) giveOrDrop(displaced);
        player.refreshEquipmentBonuses();
        endPlayerTurn();
    }

    /** Return an item to the pack, or drop it underfoot if the pack is full. */
    private void giveOrDrop(Item item) {
        if (player.getInventory().add(item)) return;
        level.addItem(player.getX(), player.getY(), item); // tiles hold any number of items
        log.add("No room in your pack — the " + item.getName() + " drops to the floor.", MessageLog.WARN);
    }

    private void useConsumable(Consumable c, int index) {
        switch (c.getEffect()) {
            case HEAL -> {
                player.heal(c.getMagnitude());
                consume(c, index);
                log.add("You drink the " + c.getName() + " and recover " + c.getMagnitude() + " HP.",
                        MessageLog.GOOD);
                endPlayerTurn();
            }
            case FULL_HEAL -> {
                player.fullHeal();
                consume(c, index);
                log.add("Vitality floods through you — fully restored!", MessageLog.GOOD);
                endPlayerTurn();
            }
            case RESTORE_MANA -> {
                player.restoreMana(c.getMagnitude());
                consume(c, index);
                log.add("You drink the " + c.getName() + " and recover " + c.getMagnitude() + " MP.",
                        MessageLog.MAGIC);
                endPlayerTurn();
            }
            case CURE_POISON -> {
                player.curePoison();
                consume(c, index);
                log.add("The antidote cleanses the poison from your veins.", MessageLog.GOOD);
                endPlayerTurn();
            }
            case STRENGTH -> {
                player.buffStrength(c.getMagnitude());
                consume(c, index);
                log.add("You feel mightier! (+" + c.getMagnitude() + " STR)", MessageLog.GOOD);
                endPlayerTurn();
            }
            case DEXTERITY -> {
                player.buffDexterity(c.getMagnitude());
                consume(c, index);
                log.add("You feel nimbler! (+" + c.getMagnitude() + " DEX)", MessageLog.GOOD);
                endPlayerTurn();
            }
            case INTELLECT -> {
                player.buffIntelligence(c.getMagnitude());
                consume(c, index);
                log.add("Your mind sharpens! (+" + c.getMagnitude() + " INT)", MessageLog.GOOD);
                endPlayerTurn();
            }
            case MAX_HP -> {
                player.boostMaxHp(c.getMagnitude());
                consume(c, index);
                log.add("You feel more robust! (+" + c.getMagnitude() + " max HP)", MessageLog.GOOD);
                endPlayerTurn();
            }
            case MAX_MP -> {
                player.boostMaxMp(c.getMagnitude());
                consume(c, index);
                log.add("Your reserves deepen! (+" + c.getMagnitude() + " max MP)", MessageLog.MAGIC);
                endPlayerTurn();
            }
            case EXPERIENCE -> {
                consume(c, index);
                log.add("Insight floods your mind. (+" + c.getMagnitude() + " xp)", MessageLog.MAGIC);
                if (player.gainXp(c.getMagnitude())) {
                    log.add("You reach experience level " + player.getLevel() + "!", MessageLog.WARN);
                }
                endPlayerTurn();
            }
            case FEAR -> {
                consume(c, index);
                int n = confuseVisibleMonsters(6);
                log.add(n > 0 ? "A wave of terror grips " + n + " nearby foe(s)!"
                        : "You read the scroll, but nothing is near.", MessageLog.MAGIC);
                endPlayerTurn();
            }
            case TORMENT -> {
                consume(c, index);
                int n = tormentVisibleMonsters();
                log.add(n > 0 ? "Agony wracks " + n + " nearby creature(s)!"
                        : "You read the scroll, but nothing is near.", MessageLog.MAGIC);
                endPlayerTurn();
            }
            case TELEPORT -> {
                consume(c, index);
                teleportPlayer();
                log.add("Reality twists and you are flung across the level!", MessageLog.MAGIC);
                endPlayerTurn();
            }
            case MAGIC_MAP -> {
                consume(c, index);
                level.revealAll();
                log.add("The layout of the level burns into your mind.", MessageLog.MAGIC);
                endPlayerTurn();
            }
            case LIGHTNING_SCROLL, FIREBALL_SCROLL -> beginScrollTargeting(c, index);
        }
    }

    private void consume(Consumable c, int index) {
        // Remove exactly the chosen stack slot.
        player.getInventory().remove(index);
    }

    private void teleportPlayer() {
        for (int i = 0; i < 200; i++) {
            int x = RNG.between(1, level.width - 2);
            int y = RNG.between(1, level.height - 2);
            if (level.isPassable(x, y)) {
                player.setPosition(x, y);
                return;
            }
        }
    }

    private int confuseVisibleMonsters(int turns) {
        int n = 0;
        for (Monster m : level.monsters()) {
            if (m.isAlive() && level.isVisible(m.getX(), m.getY())) {
                m.applyConfusion(turns);
                n++;
            }
        }
        return n;
    }

    private int tormentVisibleMonsters() {
        int n = 0;
        for (Monster m : new java.util.ArrayList<>(level.monsters())) {
            if (m.isAlive() && level.isVisible(m.getX(), m.getY())) {
                m.damage(Math.max(1, m.getHp() / 2));
                n++;
                if (!m.isAlive()) onMonsterKilled(m);
            }
        }
        return n;
    }

    // ---- spells ---------------------------------------------------------
    private void openSpellbook() {
        if (player.getSpells().isEmpty()) {
            log.add("You know no spells.", MessageLog.DEFAULT);
            return;
        }
        mode = Mode.SPELLBOOK;
    }

    private void handleSpellbookKey(int code, char lc) {
        if (code == KeyEvent.VK_ESCAPE) { mode = Mode.NORMAL; return; }
        int index = lc - 'a';
        List<Spell> spells = player.getSpells();
        if (index < 0 || index >= spells.size()) return;
        Spell spell = spells.get(index);
        if (player.getMp() < spell.mpCost) {
            log.add("Not enough mana to cast " + spell.name + ".", MessageLog.WARN);
            mode = Mode.NORMAL;
            return;
        }
        if (spell.kind == Spell.Kind.HEAL) {
            castHeal(spell);
            mode = Mode.NORMAL;
        } else if (spell.kind == Spell.Kind.BUFF) {
            castBuff(spell);
            mode = Mode.NORMAL;
        } else if (spell.kind == Spell.Kind.DEFENSE) {
            castDefense(spell);
            mode = Mode.NORMAL;
        } else {
            pendingSpell = spell;
            beginTargeting();
        }
    }

    private void castBuff(Spell spell) {
        player.spendMana(spell.mpCost);
        int amount = spell.bonus + spellPowerBonus();
        player.applyWeaponBuff(amount, spell.statusTurns);
        log.add("You invoke " + spell.name + "; holy light wreathes your weapon (+"
                + amount + " melee for " + spell.statusTurns + " turns).", MessageLog.MAGIC);
        endPlayerTurn(spellCost());
    }

    private void castDefense(Spell spell) {
        player.spendMana(spell.mpCost);
        player.applyInvulnerability(spell.statusTurns);
        log.add("You invoke " + spell.name + "; a shield of force renders you invulnerable for "
                + spell.statusTurns + " turns.", MessageLog.MAGIC);
        endPlayerTurn(spellCost());
    }

    private void castHeal(Spell spell) {
        player.spendMana(spell.mpCost);
        int amount = spell.roll() + spellPowerBonus();
        player.heal(amount);
        log.add("You cast " + spell.name + " and heal " + amount + " HP.", MessageLog.MAGIC);
        endPlayerTurn(spellCost());
    }

    /** Intelligence sharpens spellcraft: the INT modifier adds to spell power. */
    private int spellPowerBonus() {
        return Math.max(0, Player.statMod(player.effIntelligence()));
    }

    private void beginTargeting() {
        mode = Mode.TARGETING;
        Monster nearest = nearestVisibleMonster();
        if (nearest != null) {
            cursorX = nearest.getX();
            cursorY = nearest.getY();
        } else {
            cursorX = player.getX();
            cursorY = player.getY();
        }
    }

    private void beginScrollTargeting(Consumable scroll, int index) {
        pendingScroll = scroll;
        pendingScrollIndex = index;
        beginTargeting();
    }

    private int pendingScrollIndex = -1;

    private void handleTargetingKey(int code, char lc) {
        if (code == KeyEvent.VK_ESCAPE) { cancelTargeting(); return; }
        int[] d = directionFor(code, lc);
        if (d != null && !(d[0] == 0 && d[1] == 0)) {
            int nx = cursorX + d[0];
            int ny = cursorY + d[1];
            if (level.inBounds(nx, ny)) { cursorX = nx; cursorY = ny; }
            return;
        }
        if (lc == '\t') { cycleTarget(); return; }
        if (code == KeyEvent.VK_ENTER || lc == 'f' || lc == 't') {
            confirmTarget();
        }
    }

    private void cancelTargeting() {
        pendingSpell = null;
        pendingScroll = null;
        pendingScrollIndex = -1;
        pendingRanged = false;
        mode = Mode.NORMAL;
        log.add("Cancelled.", MessageLog.DEFAULT);
    }

    private void confirmTarget() {
        int range = pendingSpell != null ? pendingSpell.range
                : pendingRanged ? player.getEquipment().getWeapon().range()
                : 8;
        int dist = Math.max(Math.abs(cursorX - player.getX()), Math.abs(cursorY - player.getY()));
        if (dist > range) {
            log.add("That target is out of range.", MessageLog.WARN);
            return;
        }
        double cost;
        if (pendingSpell != null) {
            resolveSpell(pendingSpell, cursorX, cursorY);
            pendingSpell = null;
            cost = spellCost();
        } else if (pendingScroll != null) {
            resolveScroll(pendingScroll, pendingScrollIndex, cursorX, cursorY);
            pendingScroll = null;
            pendingScrollIndex = -1;
            cost = moveCost(); // reading a scroll is a general action
        } else if (pendingRanged) {
            if (!resolveRangedAttack()) return; // no valid target: keep aiming
            pendingRanged = false;
            cost = weaponCost();
        } else {
            cost = moveCost();
        }
        // Don't clobber a VICTORY (or DEAD) that resolving the effect just set.
        if (!isOver()) mode = Mode.NORMAL;
        endPlayerTurn(cost);
    }

    private void resolveSpell(Spell spell, int tx, int ty) {
        player.spendMana(spell.mpCost);
        log.add("You cast " + spell.name + "!", MessageLog.MAGIC);
        List<Monster> targets = monstersInArea(tx, ty, spell.radius);
        if (targets.isEmpty()) {
            log.add("The spell fizzles against empty air.", MessageLog.DEFAULT);
            return;
        }
        int intBonus = spellPowerBonus();
        for (Monster m : targets) {
            switch (spell.kind) {
                case DAMAGE -> {
                    int dmg = spell.roll() + intBonus;
                    m.damage(dmg);
                    log.add("The " + m.getName() + " takes " + dmg + " " + spell.damageType.label
                            + " damage.", MessageLog.MAGIC);
                }
                case DRAIN -> {
                    int dmg = spell.roll() + intBonus;
                    m.damage(dmg);
                    player.heal(dmg / 2);
                    log.add("You drain " + dmg + " life from the " + m.getName() + ".", MessageLog.MAGIC);
                }
                case POISON -> {
                    int dmg = spell.roll() + intBonus;
                    m.damage(dmg);
                    m.applyPoison(spell.statusTurns);
                    log.add("The " + m.getName() + " is wracked with poison.", MessageLog.MAGIC);
                }
                case CONFUSE -> {
                    m.applyConfusion(spell.statusTurns);
                    log.add("The " + m.getName() + " staggers, confused.", MessageLog.MAGIC);
                }
                default -> { }
            }
            if (!m.isAlive()) onMonsterKilled(m);
        }
    }

    private void resolveScroll(Consumable scroll, int index, int tx, int ty) {
        consume(scroll, index);
        int radius = scroll.getEffect() == Consumable.Effect.FIREBALL_SCROLL ? 1 : 0;
        String label = scroll.getEffect() == Consumable.Effect.FIREBALL_SCROLL ? "fire" : "lightning";
        log.add("You read the " + scroll.getName() + "!", MessageLog.MAGIC);
        List<Monster> targets = monstersInArea(tx, ty, radius);
        if (targets.isEmpty()) {
            log.add("Nothing is caught in the blast.", MessageLog.DEFAULT);
            return;
        }
        for (Monster m : targets) {
            int dmg = scroll.getMagnitude() > 0 ? RNG.roll(3, 6) + 3 : RNG.roll(3, 6);
            m.damage(dmg);
            log.add("The " + m.getName() + " takes " + dmg + " " + label + " damage.", MessageLog.MAGIC);
            if (!m.isAlive()) onMonsterKilled(m);
        }
    }

    private List<Monster> monstersInArea(int cx, int cy, int radius) {
        List<Monster> out = new java.util.ArrayList<>();
        for (Monster m : level.monsters()) {
            if (!m.isAlive()) continue;
            int dist = Math.max(Math.abs(m.getX() - cx), Math.abs(m.getY() - cy));
            if (dist <= radius) out.add(m);
        }
        return out;
    }

    private Monster nearestVisibleMonster() {
        Monster best = null;
        int bestDist = Integer.MAX_VALUE;
        for (Monster m : level.monsters()) {
            if (!m.isAlive() || !level.isVisible(m.getX(), m.getY())) continue;
            int dist = m.distanceTo(player);
            if (dist < bestDist) { bestDist = dist; best = m; }
        }
        return best;
    }

    private void cycleTarget() {
        List<Monster> visible = new java.util.ArrayList<>();
        for (Monster m : level.monsters()) {
            if (m.isAlive() && level.isVisible(m.getX(), m.getY())) visible.add(m);
        }
        if (visible.isEmpty()) return;
        // Find current index by cursor position, advance to next.
        int cur = -1;
        for (int i = 0; i < visible.size(); i++) {
            if (visible.get(i).getX() == cursorX && visible.get(i).getY() == cursorY) { cur = i; break; }
        }
        Monster next = visible.get((cur + 1) % visible.size());
        cursorX = next.getX();
        cursorY = next.getY();
    }

    // ---- turn resolution (action economy) ------------------------------
    /** Cost of a move / general action for the player (class × racial movement speed). */
    private double moveCost() { return player.moveSpeed(); }
    /** Cost of casting a spell for the player (class spell speed). */
    private double spellCost() { return player.spellSpeed(); }
    /** Cost of an attack with the equipped weapon (weapon speed; 1.0 unarmed). */
    private double weaponCost() {
        Weapon w = player.getEquipment().getWeapon();
        return w != null ? w.getSpeed() : 1.0;
    }

    /** A general player action (move, wait, pickup, quaff, read) costs move-time. */
    private void endPlayerTurn() {
        endPlayerTurn(moveCost());
    }

    /**
     * The player just spent {@code cost} action-time. Advance the player's clock,
     * then let every engaged monster act until it has caught up to the player.
     * A fast (low-cost) actor thus gets more actions than a slow (high-cost) one.
     */
    private void endPlayerTurn(double cost) {
        // If the killing blow this action ended the game, stop: the boss is
        // slain, so surviving monsters do not get to retaliate (a win stays a win).
        if (mode == Mode.VICTORY || mode == Mode.DEAD) return;
        turns++;
        playerClock += cost;
        tickPlayerStatus();
        if (!player.isAlive()) { die(); return; }
        runMonsterEconomy();
        if (!player.isAlive()) { die(); return; }
        level.removeDead();
        level.computeFov(player.getX(), player.getY(), FOV_RADIUS);
    }

    private void tickPlayerStatus() {
        int poison = player.tickStatuses();
        if (poison > 0) log.add("The poison burns (" + poison + " damage).", MessageLog.WARN);
    }

    /**
     * Run engaged monsters' actions until each has spent as much action-time as
     * the player (its clock reaches playerClock). Monsters act cheapest-clock
     * first so fast and slow monsters interleave correctly; a monster whose action
     * costs less than the player's gets extra turns.
     */
    private void runMonsterEconomy() {
        // Refresh which monsters are engaged. A monster newly waking syncs its clock
        // to "now" so it does not fire a burst of catch-up actions.
        for (Monster m : level.monsters()) {
            if (!m.isAlive()) continue;
            boolean engaged = m.distanceTo(player) <= AWARENESS;
            if (engaged && !m.isActive()) m.setActionClock(playerClock);
            m.setActive(engaged);
        }

        int guard = 0;
        int cap = level.monsters().size() * 200 + 100;
        while (guard++ < cap) {
            Monster next = null;
            for (Monster m : level.monsters()) {
                if (!m.isAlive() || !m.isActive()) continue;
                if (m.getActionClock() >= playerClock) continue;
                if (next == null || m.getActionClock() < next.getActionClock()) next = m;
            }
            if (next == null) break; // everyone has caught up to the player

            // Each of a monster's own actions advances its statuses (poison/regen).
            next.tickStatuses();
            if (!next.isAlive()) {
                log.add("The " + next.getName() + " succumbs to poison.", MessageLog.GOOD);
                onMonsterKilled(next);
                continue;
            }
            double c = monsterAct(next);
            next.addActionTime(c);
            if (!player.isAlive()) return;
        }
    }

    /** Perform one monster action; returns the action-time it cost. */
    private double monsterAct(Monster m) {
        int dist = m.distanceTo(player);

        if (m.isConfused()) {
            tryMonsterMove(m, RNG.between(-1, 1), RNG.between(-1, 1));
            return m.moveSpeed();
        }

        if (dist <= 1) {
            Combat.attack(m, player, log);
            return m.attackSpeed();
        }

        if (m.isRanged() && dist <= 5 && level.isVisible(m.getX(), m.getY())) {
            log.add("The " + m.getName() + " attacks from afar!", MessageLog.BAD);
            Combat.attack(m, player, log);
            return m.attackSpeed();
        }

        int dx = Integer.signum(player.getX() - m.getX());
        int dy = Integer.signum(player.getY() - m.getY());
        if (!tryMonsterMove(m, dx, dy)) {
            if (!tryMonsterMove(m, dx, 0)) {
                tryMonsterMove(m, 0, dy);
            }
        }
        return m.moveSpeed();
    }

    private boolean tryMonsterMove(Monster m, int dx, int dy) {
        if (dx == 0 && dy == 0) return false;
        int nx = m.getX() + dx;
        int ny = m.getY() + dy;
        if (nx == player.getX() && ny == player.getY()) {
            Combat.attack(m, player, log);
            return true;
        }
        if (level.isPassable(nx, ny)) {
            m.setPosition(nx, ny);
            return true;
        }
        return false;
    }

    private void die() {
        mode = Mode.DEAD;
        log.add("You have died on level " + depth + ". May your soul find rest.", MessageLog.BAD);
    }

    // ---- input helpers --------------------------------------------------
    private int[] directionFor(int code, char lc) {
        switch (code) {
            case KeyEvent.VK_UP: return new int[]{0, -1};
            case KeyEvent.VK_DOWN: return new int[]{0, 1};
            case KeyEvent.VK_LEFT: return new int[]{-1, 0};
            case KeyEvent.VK_RIGHT: return new int[]{1, 0};
            default: break;
        }
        return switch (lc) {
            case 'k', '8' -> new int[]{0, -1};
            case 'j', '2' -> new int[]{0, 1};
            case 'h', '4' -> new int[]{-1, 0};
            case '6' -> new int[]{1, 0};   // 'l' is reserved for the Look command
            case 'y', '7' -> new int[]{-1, -1};
            case 'u', '9' -> new int[]{1, -1};
            case 'b', '1' -> new int[]{-1, 1};
            case 'n', '3' -> new int[]{1, 1};
            case '.', '5' -> new int[]{0, 0};
            default -> null;
        };
    }
}
