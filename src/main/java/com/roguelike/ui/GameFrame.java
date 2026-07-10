package com.roguelike.ui;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

/** The top-level application window. */
public class GameFrame extends JFrame {

    public GameFrame() {
        super("ASCII Roguelike — A Dungeon of Ten Depths");
        GamePanel panel = new GamePanel();
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setResizable(false);
        add(panel);
        pack();
        setLocationRelativeTo(null);
        SwingUtilities.invokeLater(panel::requestFocusInWindow);
    }
}
