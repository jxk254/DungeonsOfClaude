package com.roguelike.ui;

import com.roguelike.entity.CharClass;
import com.roguelike.entity.Monster;
import com.roguelike.entity.Player;
import com.roguelike.entity.Race;
import com.roguelike.game.Game;
import com.roguelike.game.MessageLog;
import com.roguelike.item.Armor;
import com.roguelike.item.Item;
import com.roguelike.item.Tome;
import com.roguelike.item.Trinket;
import com.roguelike.item.Weapon;
import com.roguelike.magic.Spell;
import com.roguelike.map.Level;
import com.roguelike.map.TileType;

import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.List;

/** Renders every screen (title, character creation, play, end) as coloured ASCII and routes input. */
public class GamePanel extends JPanel {

    private enum Screen { TITLE, RACE_SELECT, CLASS_SELECT, PLAYING }

    private static final int COLS = 96;
    private static final int ROWS = 46;
    private static final int CELL_W = 11;
    private static final int CELL_H = 19;

    private static final int SIDEBAR_COL = Game.MAP_WIDTH + 1;   // 73
    private static final int LOG_ROW = Game.MAP_HEIGHT + 1;      // 35

    private static final Color BG = new Color(0x0C0D10);
    private static final Color PANEL = new Color(0x14161B);
    private static final Color FRAME = new Color(0x2A2E38);
    private static final Color TEXT = new Color(0xCFCFCF);
    private static final Color DIM = new Color(0x53575F);
    private static final Color HILITE = new Color(0xE8D24A);

    private Screen screen = Screen.TITLE;
    private int raceIndex = 0;
    private int classIndex = 0;

    private Game game;

    /** Drives animated travel (autoexplore / go-to-stairs): one step per tick. */
    private static final int TRAVEL_DELAY_MS = 40;
    private Timer travelTimer;

    private final Font glyphFont;
    private final Font uiFont;
    private final Font titleFont;

    public GamePanel() {
        setPreferredSize(new Dimension(COLS * CELL_W, ROWS * CELL_H));
        setBackground(BG);
        setFocusable(true);
        setFocusTraversalKeysEnabled(false); // capture Tab
        glyphFont = new Font(Font.MONOSPACED, Font.BOLD, CELL_H - 4);
        uiFont = new Font(Font.MONOSPACED, Font.PLAIN, CELL_H - 5);
        titleFont = new Font(Font.MONOSPACED, Font.BOLD, CELL_H + 6);
        addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) { onKey(e); }
        });
    }

    // ---- input ----------------------------------------------------------
    private void onKey(KeyEvent e) {
        switch (screen) {
            case TITLE -> {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) screen = Screen.RACE_SELECT;
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) System.exit(0);
            }
            case RACE_SELECT -> handleSelect(e, Race.count(), true);
            case CLASS_SELECT -> handleSelect(e, CharClass.count(), false);
            case PLAYING -> handlePlayKey(e);
        }
        repaint();
    }

    private void handleSelect(KeyEvent e, int count, boolean isRace) {
        int code = e.getKeyCode();
        int index = isRace ? raceIndex : classIndex;
        if (code == KeyEvent.VK_UP) index = (index - 1 + count) % count;
        else if (code == KeyEvent.VK_DOWN) index = (index + 1) % count;
        else if (code == KeyEvent.VK_ESCAPE) { if (!isRace) screen = Screen.RACE_SELECT; return; }
        else {
            char c = Character.toLowerCase(e.getKeyChar());
            if (c >= 'a' && c < 'a' + count) index = c - 'a';
        }
        if (isRace) raceIndex = index; else classIndex = index;

        if (code == KeyEvent.VK_ENTER || (e.getKeyChar() >= 'a' && e.getKeyChar() < 'a' + count)) {
            if (isRace) screen = Screen.CLASS_SELECT;
            else startGame();
        }
    }

    private void startGame() {
        Player player = new Player("Adventurer",
                Race.all().get(raceIndex), CharClass.all().get(classIndex));
        game = new Game(player);
        screen = Screen.PLAYING;
    }

    private void handlePlayKey(KeyEvent e) {
        if (game.isOver()) {
            if (e.getKeyChar() == 'r' || e.getKeyChar() == 'R') {
                game = null;
                screen = Screen.RACE_SELECT;
            } else if (e.getKeyCode() == KeyEvent.VK_ENTER || e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                System.exit(0);
            }
            return;
        }
        // Any key interrupts an in-progress travel instead of acting.
        if (travelTimer != null && travelTimer.isRunning()) {
            stopTravel();
            return;
        }
        char ch = e.getKeyChar();
        if (e.getKeyCode() == KeyEvent.VK_TAB) ch = '\t';
        game.handleKey(e.getKeyCode(), ch);
        if (game.isTraveling()) startTravel();
    }

    // ---- animated travel -------------------------------------------------
    private void startTravel() {
        if (travelTimer == null) {
            travelTimer = new Timer(TRAVEL_DELAY_MS, ev -> {
                if (game == null || !game.travelStep()) travelTimer.stop();
                repaint();
            });
            travelTimer.setRepeats(true);
        }
        travelTimer.start();
    }

    private void stopTravel() {
        if (travelTimer != null) travelTimer.stop();
        if (game != null) game.cancelTravel();
    }

    // ---- rendering ------------------------------------------------------
    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(BG);
        g.fillRect(0, 0, getWidth(), getHeight());

        switch (screen) {
            case TITLE -> drawTitle(g);
            case RACE_SELECT -> drawRaceSelect(g);
            case CLASS_SELECT -> drawClassSelect(g);
            case PLAYING -> drawPlaying(g);
        }
    }

    // ---- low-level drawing ---------------------------------------------
    private void glyph(Graphics2D g, int col, int row, char ch, Color color) {
        g.setFont(glyphFont);
        FontMetrics fm = g.getFontMetrics();
        int px = col * CELL_W;
        int py = row * CELL_H;
        int w = fm.charWidth(ch);
        int x = px + (CELL_W - w) / 2;
        int y = py + fm.getAscent() + (CELL_H - fm.getHeight()) / 2;
        g.setColor(color);
        g.drawString(String.valueOf(ch), x, y);
    }

    private void cellBg(Graphics2D g, int col, int row, Color color) {
        g.setColor(color);
        g.fillRect(col * CELL_W, row * CELL_H, CELL_W, CELL_H);
    }

    private void text(Graphics2D g, int px, int py, String s, Color color) {
        g.setFont(uiFont);
        g.setColor(color);
        g.drawString(s, px, py);
    }

    private void textCol(Graphics2D g, int col, int row, String s, Color color) {
        text(g, col * CELL_W, row * CELL_H + g.getFontMetrics(uiFont).getAscent() + 1, s, color);
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(v, hi));
    }

    private static Color dim(Color c, double factor) {
        return new Color(
                (int) (c.getRed() * factor),
                (int) (c.getGreen() * factor),
                (int) (c.getBlue() * factor));
    }

    // ---- title ----------------------------------------------------------
    private void drawTitle(Graphics2D g) {
        String[] art = {
                " ____                                         ",
                "|  _ \\ _   _ _ __   __ _  ___  ___  _ __  ___ ",
                "| | | | | | | '_ \\ / _` |/ _ \\/ _ \\| '_ \\/ __|",
                "| |_| | |_| | | | | (_| |  __/ (_) | | | \\__ \\",
                "|____/ \\__,_|_| |_|\\__, |\\___|\\___/|_| |_|___/",
                "                   |___/                      ",
                "        __    ____ _                 _        ",
                "  ___  / _|  / ___| | __ _ _   _  __| | ___   ",
                " / _ \\| |_  | |   | |/ _` | | | |/ _` |/ _ \\  ",
                "| (_) |  _| | |___| | (_| | |_| | (_| |  __/  ",
                " \\___/|_|    \\____|_|\\__,_|\\__,_|\\__,_|\\___|  "
        };
        int startY = 6 * CELL_H;
        for (int i = 0; i < art.length; i++) {
            centerString(g, art[i], startY + i * (CELL_H + 4), titleFont, HILITE);
        }
        centerString(g, "A roguelike descent through ten themed depths", startY + art.length * (CELL_H + 4) + 20, uiFont, TEXT);
        centerString(g, "5 Races  -  15 Classes  -  50+ Monsters  -  Spells & Steel",
                startY + art.length * (CELL_H + 4) + 44, uiFont, DIM);

        centerString(g, "Press ENTER to descend", startY + art.length * (CELL_H + 4) + 100, uiFont, MessageLog.GOOD);
        centerString(g, "Press ESC to quit", startY + art.length * (CELL_H + 4) + 124, uiFont, DIM);
    }

    private void centerString(Graphics2D g, String s, int y, Font font, Color color) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int x = (getWidth() - fm.stringWidth(s)) / 2;
        g.setColor(color);
        g.drawString(s, x, y);
    }

    // ---- character creation --------------------------------------------
    private void drawRaceSelect(Graphics2D g) {
        centerString(g, "Choose your RACE", 3 * CELL_H, titleFont, HILITE);
        centerString(g, "(Up/Down to move, a-e or Enter to choose)", 4 * CELL_H, uiFont, DIM);
        List<Race> races = Race.all();
        int top = 6;
        for (int i = 0; i < races.size(); i++) {
            Race r = races.get(i);
            boolean sel = i == raceIndex;
            String line = (char) ('a' + i) + ") " + r.displayName;
            Color c = sel ? HILITE : TEXT;
            if (sel) { g.setColor(new Color(0x22252E)); g.fillRect(6 * CELL_W, (top + i * 2) * CELL_H - 2, 30 * CELL_W, CELL_H + 4); }
            textCol(g, 7, top + i * 2, (sel ? "> " : "  ") + line, c);
        }
        Race r = races.get(raceIndex);
        int dtop = top + races.size() * 2 + 2;
        textCol(g, 7, dtop, r.description, TEXT);
        textCol(g, 7, dtop + 2, String.format("STR %+d   DEX %+d   INT %+d   CON %+d",
                r.strMod, r.dexMod, r.intMod, r.conMod), MessageLog.SYSTEM);
    }

    private void drawClassSelect(Graphics2D g) {
        centerString(g, "Choose your CLASS", 2 * CELL_H, titleFont, HILITE);
        centerString(g, "(Up/Down to move, a-o or Enter to choose, Esc to go back)", 3 * CELL_H, uiFont, DIM);
        List<CharClass> classes = CharClass.all();
        int top = 5;
        for (int i = 0; i < classes.size(); i++) {
            CharClass cc = classes.get(i);
            boolean sel = i == classIndex;
            String line = (char) ('a' + i) + ") " + cc.displayName + (cc.isSpellcaster() ? " *" : "");
            Color c = sel ? HILITE : TEXT;
            if (sel) { g.setColor(new Color(0x22252E)); g.fillRect(4 * CELL_W, (top + i) * CELL_H - 2, 26 * CELL_W, CELL_H + 2); }
            textCol(g, 5, top + i, (sel ? "> " : "  ") + line, c);
        }
        CharClass cc = classes.get(classIndex);
        int rx = 34;
        textCol(g, rx, top, cc.displayName, HILITE);
        textCol(g, rx, top + 2, cc.description, TEXT);
        textCol(g, rx, top + 4, String.format("STR %+d  DEX %+d  INT %+d  CON %+d",
                cc.strBonus, cc.dexBonus, cc.intBonus, cc.conBonus), MessageLog.SYSTEM);
        textCol(g, rx, top + 6, "HP base " + cc.hpBase + " (+" + cc.hpPerLevel + "/lvl)", MessageLog.GOOD);
        String mpLine = cc.isSpellcaster()
                ? "MP base " + cc.mpBase + " (+" + cc.mpPerLevel + "/lvl)"
                : cc.mpBase > 0
                    ? "Minor MP " + cc.mpBase + " (+" + cc.mpPerLevel + "/lvl) - learn tomes"
                    : "No spellcasting";
        textCol(g, rx, top + 7, mpLine, MessageLog.MAGIC);
        textCol(g, rx, top + 9, "Weapon: " + cc.startingWeapon, TEXT);
        textCol(g, rx, top + 10, "Armour: " + cc.startingArmor, TEXT);
        if (!cc.startingSpells.isEmpty()) {
            textCol(g, rx, top + 11, "Spells: " + String.join(", ", cc.startingSpells), MessageLog.MAGIC);
        }
        textCol(g, rx, top + 13, "* = spellcaster", DIM);
    }

    // ---- playing --------------------------------------------------------
    private void drawPlaying(Graphics2D g) {
        Level level = game.getLevel();
        Player player = game.getPlayer();

        // Map
        for (int y = 0; y < level.height; y++) {
            for (int x = 0; x < level.width; x++) {
                if (!level.isExplored(x, y)) continue;
                boolean vis = level.isVisible(x, y);
                drawMapCell(g, level, x, y, vis);
            }
        }

        // Items (only when visible)
        for (int y = 0; y < level.height; y++) {
            for (int x = 0; x < level.width; x++) {
                if (!level.isVisible(x, y)) continue;
                Item it = level.itemAt(x, y);
                if (it != null) glyph(g, x, y, it.getGlyph(), it.getColor());
            }
        }

        // Monsters (only when visible)
        for (Monster m : level.monsters()) {
            if (m.isAlive() && level.isVisible(m.getX(), m.getY())) {
                glyph(g, m.getX(), m.getY(), m.getGlyph(), m.getColor());
            }
        }

        // Player
        glyph(g, player.getX(), player.getY(), player.getGlyph(), player.getColor());

        // Targeting overlay
        if (game.getMode() == Game.Mode.TARGETING) {
            cellBg(g, game.getCursorX(), game.getCursorY(), new Color(0x60, 0x50, 0x10));
            Monster tgt = level.monsterAt(game.getCursorX(), game.getCursorY());
            if (tgt != null && level.isVisible(tgt.getX(), tgt.getY())) {
                glyph(g, tgt.getX(), tgt.getY(), tgt.getGlyph(), tgt.getColor());
            }
            glyph(g, game.getCursorX(), game.getCursorY(), '*', HILITE);
        }

        drawSidebar(g, player);
        drawLog(g);
        drawSeparators(g);

        if (game.getMode() == Game.Mode.INVENTORY) drawInventory(g, player);
        else if (game.getMode() == Game.Mode.DROP) drawDropMenu(g, player);
        else if (game.getMode() == Game.Mode.PICKUP) drawPickupMenu(g);
        else if (game.getMode() == Game.Mode.SPELLBOOK) drawSpellbook(g, player);
        else if (game.getMode() == Game.Mode.LOOK) {
            drawLookBox(g);
            drawLookCursor(g, level); // draw the cursor last so it is always on top
        }
        else if (game.getMode() == Game.Mode.HELP) drawHelpBox(g);

        if (game.getMode() == Game.Mode.DEAD) drawEndBox(g, "YOU HAVE DIED", MessageLog.BAD);
        else if (game.getMode() == Game.Mode.VICTORY) drawEndBox(g, "VICTORY! THE ANCIENT DRAGON FALLS", MessageLog.GOOD);
    }

    private void drawMapCell(Graphics2D g, Level level, int x, int y, boolean vis) {
        TileType t = level.tileAt(x, y);
        char ch;
        Color color;
        switch (t) {
            case WALL -> { ch = level.theme.wallGlyph; color = level.theme.wallColor; }
            case FLOOR -> { ch = level.theme.floorGlyph; color = level.theme.floorColor; }
            case DECOR_FLOOR -> { ch = level.theme.decorFloorGlyph; color = level.theme.decorFloorColor; }
            case DECOR_BLOCK -> { ch = level.theme.decorBlockGlyph; color = level.theme.decorBlockColor; }
            case STAIRS_DOWN -> { ch = '>'; color = level.theme.stairsColor; }
            case STAIRS_UP -> { ch = '<'; color = level.theme.stairsColor; }
            default -> { ch = ' '; color = TEXT; }
        }
        glyph(g, x, y, ch, vis ? color : dim(color, 0.4));
    }

    private void drawSidebar(Graphics2D g, Player player) {
        int col = SIDEBAR_COL + 1;
        int row = 1;
        textCol(g, col, row++, player.getName(), HILITE);
        textCol(g, col, row++, player.getRace().displayName + " " + player.getCharClass().displayName, TEXT);
        textCol(g, col, row++, "Level " + player.getLevel() + "   XP " + player.getXp() + "/" + player.xpToNext(), MessageLog.SYSTEM);
        row++;
        textCol(g, col, row++, "Depth " + game.getDepth() + "/10", HILITE);
        textCol(g, col, row++, game.getLevel().theme.name, DIM);
        row++;

        drawBar(g, col, row++, "HP", player.getHp(), player.getMaxHp(), new Color(0xC03A3A));
        if (player.getMaxMp() > 0) {
            drawBar(g, col, row++, "MP", player.getMp(), player.getMaxMp(), new Color(0x3A6AC0));
        }
        row++;

        textCol(g, col, row++, String.format("STR %2d   DEX %2d", player.effStrength(), player.effDexterity()), TEXT);
        textCol(g, col, row++, String.format("INT %2d   CON %2d", player.effIntelligence(), player.effConstitution()), TEXT);
        textCol(g, col, row++, "Attack  +" + player.attackPower() + "   Def " + player.defensePower(), TEXT);
        CharClass pcc = player.getCharClass();
        Weapon pw = player.getEquipment().getWeapon();
        String spd = String.format("Spd: mv %.2f  atk %.2f", player.moveSpeed(), pw != null ? pw.getSpeed() : 1.0);
        if (player.getMaxMp() > 0) spd += String.format("  cast %.2f", pcc.spellSpeed);
        textCol(g, col, row++, spd, DIM);
        row++;

        var eq = player.getEquipment();
        Weapon w = eq.getWeapon();
        textCol(g, col, row++, "Weapon: " + (w != null ? w.getName() : "none"), MessageLog.SYSTEM);
        textCol(g, col, row++, "  " + (w != null ? w.damageString() : "1d2 physical"), DIM);
        textCol(g, col, row++, "Armour: " + (eq.getBody() != null ? eq.getBody().getName() : "none"), MessageLog.SYSTEM);
        if (eq.getShield() != null) textCol(g, col, row++, "Shield: " + eq.getShield().getName(), MessageLog.SYSTEM);
        if (eq.getHelmet() != null) textCol(g, col, row++, "Head:   " + eq.getHelmet().getName(), MessageLog.SYSTEM);
        if (eq.getGloves() != null) textCol(g, col, row++, "Hands:  " + eq.getGloves().getName(), MessageLog.SYSTEM);
        if (eq.getBoots() != null) textCol(g, col, row++, "Feet:   " + eq.getBoots().getName(), MessageLog.SYSTEM);
        if (eq.getCloak() != null) textCol(g, col, row++, "Cloak:  " + eq.getCloak().getName(), MessageLog.SYSTEM);
        if (eq.getAmulet() != null) textCol(g, col, row++, "Amulet: " + eq.getAmulet().getName(), MessageLog.MAGIC);
        if (eq.getRing1() != null) textCol(g, col, row++, "Ring:   " + eq.getRing1().getName(), MessageLog.MAGIC);
        if (eq.getRing2() != null) textCol(g, col, row++, "Ring:   " + eq.getRing2().getName(), MessageLog.MAGIC);
        row++;
        textCol(g, col, row++, "Gold: " + player.getGold(), HILITE);
        textCol(g, col, row++, "Slain: " + game.getMonstersSlain() + "   Turn " + game.getTurns(), DIM);

        StringBuilder status = new StringBuilder();
        if (player.isPoisoned()) status.append("Poisoned ");
        if (player.isConfused()) status.append("Confused ");
        if (status.length() > 0) textCol(g, col, row++, status.toString().trim(), MessageLog.WARN);

        // controls
        row = 40;
        textCol(g, col, row++, "Move: arrows/hjk/6 yubn", DIM);
        textCol(g, col, row++, "g pick  d drop  i pack  c cast  z auto", DIM);
        textCol(g, col, row++, "f fire  l look  > descend", DIM);
        textCol(g, col, row++, "x wait  ? commands  Esc cancel", DIM);
    }

    private void drawBar(Graphics2D g, int col, int row, String label, int cur, int max, Color color) {
        int px = col * CELL_W;
        int py = row * CELL_H;
        int barCols = 18;
        int filled = max <= 0 ? 0 : (int) Math.round((double) cur / max * barCols);
        g.setColor(dim(color, 0.35));
        g.fillRect(px, py + 2, barCols * CELL_W, CELL_H - 4);
        g.setColor(color);
        g.fillRect(px, py + 2, filled * CELL_W, CELL_H - 4);
        text(g, px + 4, py + g.getFontMetrics(uiFont).getAscent() + 1,
                label + " " + cur + "/" + max, Color.WHITE);
    }

    private void drawLog(Graphics2D g) {
        List<MessageLog.Entry> entries = game.getLog().latest(ROWS - LOG_ROW - 1);
        int row = LOG_ROW + 1;
        for (MessageLog.Entry e : entries) {
            textCol(g, 1, row++, e.text(), e.color());
        }
    }

    private void drawSeparators(Graphics2D g) {
        g.setColor(FRAME);
        // vertical between map and sidebar
        g.drawLine(SIDEBAR_COL * CELL_W, 0, SIDEBAR_COL * CELL_W, LOG_ROW * CELL_H);
        // horizontal above the log
        g.drawLine(0, LOG_ROW * CELL_H, COLS * CELL_W, LOG_ROW * CELL_H);
    }

    // ---- look mode ------------------------------------------------------
    private void drawLookCursor(Graphics2D g, Level level) {
        int cx = game.getCursorX(), cy = game.getCursorY();
        g.setColor(new Color(0xE8, 0xD2, 0x4A, 55));
        g.fillRect(cx * CELL_W, cy * CELL_H, CELL_W, CELL_H);
        g.setColor(HILITE);
        g.drawRect(cx * CELL_W, cy * CELL_H, CELL_W - 1, CELL_H - 1);
    }

    private void drawLookBox(Graphics2D g) {
        List<String> raw = game.lookAt(game.getCursorX(), game.getCursorY());
        g.setFont(uiFont);
        FontMetrics fm = g.getFontMetrics();

        int pad = 8;
        int boxCols = 38;
        int boxW = boxCols * CELL_W;
        int contentW = boxW - pad * 2;

        // Wrap each source line; the first source line is the heading.
        List<String> text = new java.util.ArrayList<>();
        List<Boolean> heading = new java.util.ArrayList<>();
        for (int i = 0; i < raw.size(); i++) {
            for (String w : wrap(fm, raw.get(i), contentW)) {
                text.add(w);
                heading.add(i == 0);
            }
        }

        int lineH = fm.getHeight() + 1;
        int boxH = text.size() * lineH + pad * 2;

        int mapW = Game.MAP_WIDTH * CELL_W;
        int mapH = Game.MAP_HEIGHT * CELL_H;
        int cxPx = game.getCursorX() * CELL_W;
        int cyPx = game.getCursorY() * CELL_H;

        // Place the box so it never covers the cursor cell.
        int bx, by;
        if (cxPx + CELL_W + 2 + boxW <= mapW) {
            bx = cxPx + CELL_W + 2;
            by = clamp(cyPx - CELL_H, 2, mapH - boxH - 2);
        } else if (cxPx - boxW - 2 >= 0) {
            bx = cxPx - boxW - 2;
            by = clamp(cyPx - CELL_H, 2, mapH - boxH - 2);
        } else {
            bx = clamp(cxPx - boxW / 2, 2, mapW - boxW - 2);
            by = (cyPx < mapH / 2)
                    ? Math.min(cyPx + 2 * CELL_H, mapH - boxH - 2)
                    : Math.max(2, cyPx - boxH - CELL_H);
        }

        g.setColor(new Color(0x10, 0x12, 0x18, 246));
        g.fillRect(bx, by, boxW, boxH);
        g.setColor(HILITE);
        g.drawRect(bx, by, boxW, boxH);

        int ty = by + pad + fm.getAscent();
        for (int i = 0; i < text.size(); i++) {
            g.setColor(heading.get(i) ? HILITE : TEXT);
            g.drawString(text.get(i), bx + pad, ty);
            ty += lineH;
        }
    }

    private List<String> wrap(FontMetrics fm, String s, int maxPx) {
        List<String> out = new java.util.ArrayList<>();
        if (s == null || s.isEmpty()) { out.add(""); return out; }
        StringBuilder cur = new StringBuilder();
        for (String word : s.split(" ")) {
            String trial = cur.length() == 0 ? word : cur + " " + word;
            if (fm.stringWidth(trial) > maxPx && cur.length() > 0) {
                out.add(cur.toString());
                cur = new StringBuilder(word);
            } else {
                cur = new StringBuilder(trial);
            }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    // ---- help -----------------------------------------------------------
    private void drawHelpBox(Graphics2D g) {
        String[][] rows = {
                {"~", "MOVEMENT"},
                {"Arrows / h j k / 6", "Move (6 = east)"},
                {"y  u  b  n", "Move diagonally"},
                {"x  .  Num5", "Wait one turn (1.0 action)"},
                {"", ""},
                {"~", "ACTIONS"},
                {"g", "Pick up an item (asks which if several are piled here)"},
                {"d", "Drop an item from your pack onto the floor"},
                {"i", "Inventory: use/equip pack items, or unequip worn gear"},
                {"c", "Open spellbook (letter to cast)"},
                {"z", "Auto-explore (stops at any enemy or item)"},
                {"f", "Fire equipped ranged weapon (bow, etc.)"},
                {"l", "Look around - inspect any tile"},
                {">", "Descend (on >), else travel to the found stairs"},
                {"", ""},
                {"~", "TARGETING & MENUS"},
                {"f  or  Enter", "Confirm a spell/scroll target"},
                {"Tab", "Cycle between visible targets"},
                {"Esc", "Cancel targeting / close a menu"},
                {"", ""},
                {"~", "OTHER"},
                {"?", "Show this command list"},
                {"R", "Restart (on the death/victory screen)"},
        };
        int wCols = 52;
        int hRows = rows.length + 4;
        int col = (COLS - wCols) / 2;
        int row = (ROWS - hRows) / 2;
        panelBox(g, col, row, wCols, hRows, "KEY COMMANDS  (press any key to close)");
        int r = row + 2;
        for (String[] entry : rows) {
            if (entry[0].equals("~")) {
                textCol(g, col + 2, r, entry[1], MessageLog.SYSTEM);
            } else if (entry[0].isEmpty()) {
                // spacer
            } else {
                textCol(g, col + 3, r, entry[0], HILITE);
                textCol(g, col + 22, r, entry[1], TEXT);
            }
            r++;
        }
    }

    private void drawInventory(Graphics2D g, Player player) {
        List<Item> pack = player.getInventory().items();
        List<Game.EquippedEntry> equipped = game.equippedEntries();
        int cx = 2, cy = 1, wCols = 94;   // full-width so the sidebar is cleanly covered
        int nameCol = cx + 3;
        int statCol = cx + 36;   // stats align in a second column
        int contentRows = 1 + Math.max(1, pack.size()) + 2 + Math.max(1, equipped.size());
        int hRows = Math.min(contentRows + 3, ROWS - 4);
        panelBox(g, cx, cy, wCols, hRows, "INVENTORY  (letter: use/equip or unequip, Esc to close)");

        int row = cy + 2;
        textCol(g, cx + 2, row++, "PACK", MessageLog.SYSTEM);
        if (pack.isEmpty()) {
            textCol(g, nameCol, row++, "(empty)", DIM);
        } else {
            for (int i = 0; i < pack.size(); i++) {
                Item it = pack.get(i);
                textCol(g, nameCol, row, (char) ('a' + i) + ") " + it.getName(), it.getColor());
                textCol(g, statCol, row++, game.itemStats(it), DIM);
            }
        }
        row++;
        textCol(g, cx + 2, row++, "EQUIPPED  (select to unequip)", MessageLog.SYSTEM);
        if (equipped.isEmpty()) {
            textCol(g, nameCol, row++, "(nothing equipped)", DIM);
        } else {
            for (int i = 0; i < equipped.size(); i++) {
                Game.EquippedEntry en = equipped.get(i);
                char letter = (char) ('a' + pack.size() + i);
                textCol(g, nameCol, row,
                        letter + ") " + padRight(en.slot() + ":", 8) + en.item().getName(),
                        en.item().getColor());
                textCol(g, statCol, row++, game.itemStats(en.item()), DIM);
            }
        }
    }

    private static String itemKind(Item it) {
        return it instanceof Weapon ? "[weapon]"
                : it instanceof Armor ? "[armour]"
                : it instanceof Trinket ? "[jewel]"
                : it instanceof Tome ? "[tome]"
                : "[use]";
    }

    private static String padRight(String s, int n) {
        return s.length() >= n ? s : s + " ".repeat(n - s.length());
    }

    private void drawDropMenu(Graphics2D g, Player player) {
        drawItemMenu(g, "DROP which item?  (letter to drop, Esc to cancel)",
                player.getInventory().items(), "(empty)");
    }

    private void drawPickupMenu(Graphics2D g) {
        Player p = game.getPlayer();
        drawItemMenu(g, "PICK UP which?  (letter to take, Esc to cancel)",
                game.getLevel().itemsAt(p.getX(), p.getY()), "(nothing here)");
    }

    private void drawItemMenu(Graphics2D g, String title, List<Item> items, String emptyMsg) {
        int w = 44, h = 24;
        int cx = 8, cy = 4;
        panelBox(g, cx, cy, w, h, title);
        int row = cy + 2;
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            textCol(g, cx + 2, row++, (char) ('a' + i) + ") " + it.getName() + "  " + itemKind(it), it.getColor());
        }
        if (items.isEmpty()) textCol(g, cx + 2, row, emptyMsg, DIM);
    }

    private void drawSpellbook(Graphics2D g, Player player) {
        int w = 44, h = 22;
        int cx = 8, cy = 4;
        panelBox(g, cx, cy, w, h, "SPELLBOOK  (letter to cast, Esc to close)");
        List<Spell> spells = player.getSpells();
        int row = cy + 2;
        for (int i = 0; i < spells.size(); i++) {
            Spell sp = spells.get(i);
            boolean can = player.getMp() >= sp.mpCost;
            String line = (char) ('a' + i) + ") " + sp.name + "  (" + sp.mpCost + " MP)  "
                    + spellDesc(sp);
            textCol(g, cx + 2, row++, line, can ? MessageLog.MAGIC : DIM);
        }
        if (spells.isEmpty()) textCol(g, cx + 2, row, "(no spells known)", DIM);
    }

    private String spellDesc(Spell sp) {
        return switch (sp.kind) {
            case HEAL -> "heal " + sp.diceCount + "d" + sp.diceSides;
            case DAMAGE -> sp.diceCount + "d" + sp.diceSides + " " + sp.damageType.label
                    + (sp.isAreaEffect() ? " (area)" : "");
            case DRAIN -> "drain " + sp.diceCount + "d" + sp.diceSides;
            case POISON -> "poison cloud";
            case CONFUSE -> "confuse foe";
            case BUFF -> "+melee " + sp.statusTurns + "t";
            case DEFENSE -> "invuln " + sp.statusTurns + "t";
        };
    }

    private void panelBox(Graphics2D g, int col, int row, int wCols, int hRows, String title) {
        int px = col * CELL_W, py = row * CELL_H;
        int pw = wCols * CELL_W, ph = hRows * CELL_H;
        g.setColor(PANEL);
        g.fillRect(px, py, pw, ph);
        g.setColor(FRAME);
        g.drawRect(px, py, pw, ph);
        textCol(g, col + 1, row, title, HILITE);
        g.setColor(FRAME);
        g.drawLine(px, py + CELL_H + 2, px + pw, py + CELL_H + 2);
    }

    private void drawEndBox(Graphics2D g, String title, Color color) {
        int wCols = 46, hRows = 12;
        int col = (COLS - wCols) / 2, row = 14;
        int px = col * CELL_W, py = row * CELL_H;
        g.setColor(new Color(0, 0, 0, 220));
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setColor(PANEL);
        g.fillRect(px, py, wCols * CELL_W, hRows * CELL_H);
        g.setColor(color);
        g.drawRect(px, py, wCols * CELL_W, hRows * CELL_H);

        Player p = game.getPlayer();
        centerString(g, title, py + CELL_H * 2, titleFont, color);
        centerString(g, p.getName() + " the " + p.getRace().displayName + " " + p.getCharClass().displayName,
                py + CELL_H * 4, uiFont, TEXT);
        centerString(g, "Reached depth " + game.getDepth() + " of 10", py + CELL_H * 5, uiFont, TEXT);
        centerString(g, "Character level " + p.getLevel() + "  -  " + game.getMonstersSlain()
                + " monsters slain", py + CELL_H * 6, uiFont, TEXT);
        centerString(g, "Gold gathered: " + p.getGold() + "  -  " + game.getTurns() + " turns",
                py + CELL_H * 7, uiFont, TEXT);
        centerString(g, "Press R to play again", py + CELL_H * 9, uiFont, MessageLog.GOOD);
        centerString(g, "Press ENTER to quit", py + CELL_H * 10, uiFont, DIM);
    }
}
