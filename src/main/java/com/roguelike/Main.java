package com.roguelike;

import com.roguelike.ui.GameFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Entry point. Launches the Swing UI on the event dispatch thread. */
public final class Main {

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Default look-and-feel is fine.
        }
        SwingUtilities.invokeLater(() -> new GameFrame().setVisible(true));
    }
}
