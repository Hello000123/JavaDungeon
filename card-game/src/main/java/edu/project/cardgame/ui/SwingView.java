package edu.project.cardgame.ui;

import edu.project.cardgame.card.*;
import edu.project.cardgame.character.*;
import edu.project.cardgame.combat.BattleResult;
import edu.project.cardgame.history.RunHistory;
import edu.project.cardgame.history.RunSummary;
import edu.project.cardgame.audio.AudioManager;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayDeque;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

/** The controller waits on its game thread. Swing listeners complete only their own prompt. */
public final class SwingView implements GameView {
    private static final Color NIGHT = new Color(0x121925);
    private static final Color PANEL = new Color(0x263344);
    private static final Color LIGHT = new Color(0xf3edd9);
    private static final Color GOLD = new Color(0xe8ba75);
    private static final Color MINT = new Color(0xa9d3b5);

    // This mouse-driven game has no text entry and does not need a native IME context.
    private final JFrame frame = new JFrame("JavaDungeon") {
        private static final long serialVersionUID = 1L;
        @Override public java.awt.im.InputContext getInputContext() { return null; }
    };
    private final JPanel root = new JPanel(new BorderLayout(0, 12));
    private CompletableFuture<Integer> pending;
    private boolean closed;
    private final RunHistory history;

    // Game-thread state. The EDT reads it only while the controller waits for input.
    private Player player;
    private List<Enemy> enemies = List.of();
    private List<Card> hand = List.of();
    private int selectedCard;
    private String room = "";
    private final ArrayDeque<String> messages = new ArrayDeque<>();

    public SwingView() {
        this(null);
    }

    public SwingView(RunHistory history) {
        this.history = history;
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) {
                AudioManager.stopMusic();
                closed = true;
                if (pending != null) { pending.complete(QUIT); }
            }
        });
        root.setBackground(NIGHT);
        root.setBorder(new EmptyBorder(16, 20, 16, 20));
        frame.setContentPane(root);
        frame.setMinimumSize(new Dimension(840, 600));
        frame.setSize(1080, 750);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private int prompt(Consumer<IntConsumer> draw) {
        CompletableFuture<Integer> answer = new CompletableFuture<>();
        SwingUtilities.invokeLater(() -> {
            if (closed) { answer.complete(QUIT); return; }
            pending = answer;
            try {
                draw.accept(answer::complete);
                root.revalidate();
                root.repaint();
            } catch (RuntimeException ex) {
                answer.completeExceptionally(ex);
            }
        });
        return answer.join();
    }

    // Display the title screen before starting the game.
    public boolean showTitleScreen() {
        // Play the title screen background music.
        AudioManager.playTitle();
        
        return prompt(done -> {
            root.removeAll();
    
            JPanel titleScreen = new DungeonBackdrop();
            titleScreen.setBorder(new EmptyBorder(20, 40, 20, 40));
    
            JPanel content = transparent(new GridBagLayout());
            JPanel menu = new JPanel();
            menu.setOpaque(false);
            menu.setLayout(new BoxLayout(menu, BoxLayout.Y_AXIS));
    
            JLabel title = label("JavaDungeon", 48, GOLD);
            JLabel subtitle = label(
                    "A Card-Based Dungeon Adventure", 16, LIGHT);
    
            JLabel hero = label("", 16, LIGHT);
            attachIcon(hero, PixelArt.HERO, 8);
    
            JButton start = button("Start Game", null, 1,
                    () -> done.accept(0));
    
            start.setName("start-game");
            start.setBackground(new Color(0x287D46));
            start.setOpaque(true);
            start.setContentAreaFilled(true);
    
            JButton exit = button("Exit Game", null, 1,
                    () -> done.accept(QUIT));
    
            exit.setName("exit-game");
    
            title.setAlignmentX(Component.CENTER_ALIGNMENT);
            subtitle.setAlignmentX(Component.CENTER_ALIGNMENT);
            hero.setAlignmentX(Component.CENTER_ALIGNMENT);
            
            start.setAlignmentX(Component.CENTER_ALIGNMENT);
            exit.setAlignmentX(Component.CENTER_ALIGNMENT);
            
            start.setMaximumSize(new Dimension(320, 50));
            exit.setMaximumSize(new Dimension(320, 50));
            
            menu.add(title);
            menu.add(Box.createVerticalStrut(8));
            menu.add(subtitle);
            menu.add(Box.createVerticalStrut(20));
            menu.add(hero);
            menu.add(Box.createVerticalStrut(24));
            menu.add(start);
            menu.add(Box.createVerticalStrut(12));
            
            if (history != null) {
                JButton historyButton = button(
                        "History", null, 1, this::showHistory);
            
                historyButton.setName("title-history");
                historyButton.setAlignmentX(Component.CENTER_ALIGNMENT);
                historyButton.setMaximumSize(new Dimension(320, 50));
            
                menu.add(historyButton);
                menu.add(Box.createVerticalStrut(12));
            }
            
            menu.add(exit);
            content.add(menu);
            titleScreen.add(content, BorderLayout.CENTER);
            root.add(titleScreen, BorderLayout.CENTER);
    
        }) != QUIT;
    }
    
    @Override public void beginRoom(Player current, int number, String name) {
        player = current;
        room = "Room " + number + "   /   " + name;
        messages.clear();
    }

    @Override public void showMessage(String text) {
        if (messages.size() == 3) { messages.removeFirst(); }
        messages.addLast(text.strip().replace("===", "").strip());
    }

    @Override public void showBattle(Player current, List<Enemy> encounter) {
        player = current;
        enemies = List.copyOf(encounter);
    
        // Switch music according to the enemy type.
        boolean bossBattle = encounter.stream()
                .anyMatch(enemy -> enemy instanceof Hydra);
    
        if (bossBattle) {
            AudioManager.playBoss();
        } else {
            AudioManager.playBattle();
        }
    }

    @Override public int chooseCard(List<Card> cards) {
        hand = List.copyOf(cards);
        selectedCard = prompt(done -> battle(List.of(), done));
        return selectedCard;
    }

    @Override public Enemy chooseTarget(List<Enemy> targets) {
        int index = prompt(done -> battle(targets, done));
        return index < 0 ? null : targets.get(index);
    }

    private void battle(List<Enemy> targets, IntConsumer done) {
        boolean aiming = !targets.isEmpty();
        JPanel stage = scene(aiming ? "Choose a target for " + hand.get(selectedCard).getName() : "Your turn");
        JPanel row = transparent(new GridLayout(1, 0, 10, 0));
        for (Enemy enemy : enemies) {
            if (!enemy.isAlive()) { continue; }
            JPanel tile = transparent(new BorderLayout(0, 3));
            JLabel intent = label("<html><center>" + escape(enemy.getIntent()) + "</center></html>", 14, GOLD);
            tile.add(intent, BorderLayout.NORTH);
            int target = targets.indexOf(enemy);
            PixelArt sprite = enemy instanceof Hydra ? PixelArt.HYDRA : enemy instanceof Slime ? PixelArt.SLIME
                    : enemy instanceof Guard ? PixelArt.GUARD : PixelArt.GOBLIN;
            int scale = enemy instanceof Slime && enemy.getMaxHp() == 10 ? 4 : 6;
            JComponent portrait;
            if (target >= 0) {
                JButton pick = button(enemy.getName(), sprite, scale, () -> done.accept(target));
                pick.setName("target-" + target);
                portrait = pick;
            } else {
                JLabel idle = label(enemy.getName(), 16, LIGHT);
                attachIcon(idle, sprite, scale);
                portrait = idle;
            }
            if (enemy instanceof Hydra hydra) {
                Icon boss = HydraSprite.icon(hydra.getHeadCount(), 1);
                if (portrait instanceof JButton pick) { pick.setIcon(boss); }
                else { ((JLabel) portrait).setIcon(boss); }
            }
            tile.add(portrait, BorderLayout.CENTER);
            String effects = String.join(" / ", enemy.getStatusDescriptions());
            JPanel vitals = transparent(new BorderLayout(0, 4));
            JProgressBar hp = new JProgressBar(0, enemy.getMaxHp());
            hp.setValue(enemy.getHp());
            hp.setStringPainted(true);
            hp.setString("HP " + enemy.getHp() + "/" + enemy.getMaxHp());
            hp.setForeground(new Color(0x83b493));
            hp.setBackground(PANEL);
            vitals.add(hp, BorderLayout.CENTER);
            vitals.add(label("Block " + enemy.getBlock(), 13, MINT), BorderLayout.EAST);
            if (!effects.isEmpty()) {
                vitals.add(label("<html><center>" + escape(effects) + "</center></html>", 12, GOLD), BorderLayout.SOUTH);
            }
            tile.add(vitals, BorderLayout.SOUTH);
            JPanel slot = transparent(new GridBagLayout());
            slot.add(tile);
            row.add(slot);
        }
        stage.add(row, BorderLayout.CENTER);

        JPanel cards = transparent(new GridLayout(1, 0, 6, 0));
        for (int i = 0; i < hand.size(); i++) {
            int index = i;
            Card card = hand.get(i);
            PixelArt art = card instanceof BlockCard ? PixelArt.SHIELD
                    : card instanceof AttackCard || card instanceof AreaAttackCard || card instanceof WeakAttackCard
                    ? PixelArt.SWORD : PixelArt.MAGIC;
            // Card button states:
            // Available: normal dark blue background.
            // Insufficient MP: dark red background and disabled.
            // Selected: normal background with a gold border.
            // Unselected during targeting: grey background and disabled.
            boolean enoughMp = card.getCost() <= player.getMp();
            boolean selected = aiming && i == selectedCard;
            boolean inactive = aiming && !selected;
            
            JButton play = button(
                    "<html><center>"
                    + "<font color='#F3EDD9'>"
                    + escape(card.getName()) + "</font><br>"
                    + card.getCost() + " MP<br>"
                    + "<div style='width:72pt; text-align:center; "
                    + "font-size:9pt; font-weight:normal; color:#F3EDD9'>"
                    + escape(card.getDescription())
                    + "</div></center></html>",
                    art, 2, () -> done.accept(index));
            
            play.setName("card-" + i);
            play.setToolTipText(card.getDescription());
            play.getAccessibleContext().setAccessibleDescription(
                    card.getDescription());

            play.setEnabled(!aiming && enoughMp);
            
            // Highlight the selected card and grey out other cards.
            play.setOpaque(true);
            play.setContentAreaFilled(true);
            
            if (selected) {
                play.setBackground(PANEL);
                play.setBorder(BorderFactory.createLineBorder(GOLD, 3));
            } else if (inactive) {
                play.setBackground(new Color(0x606060));
            } else if (!enoughMp) {
                play.setBackground(new Color(0x702828));
            } else {
                play.setBackground(PANEL);
            }
            
            cards.add(play);
        }
        JButton action = button(aiming ? "Cancel" : "End turn",
        null, 1, () -> done.accept(END_TURN));

        action.setName(aiming ? "cancel" : "end-turn");
        
        // Highlight the End turn button when no MP remains.
        if (!aiming && player.getMp() == 0) {
            action.setBackground(new Color(0x287D46));
            action.setForeground(Color.WHITE);
            action.setOpaque(true);
            action.setContentAreaFilled(true);
            action.setBorder(BorderFactory.createLineBorder(
                    new Color(0x65C785), 2));
        }
        
        footer(cards, action);
    }

    @Override public int chooseOption(String title, List<String> options) {
        return prompt(done -> {
            boolean route = title.startsWith("NEXT ROOM");
            JPanel stage = scene(route ? "Choose your route" : title);
            JPanel choices = transparent(new GridLayout(1, 0, 18, 0));
            for (int i = 0; i < options.size(); i++) {
                int index = i;
                String option = options.get(i);
                PixelArt icon = switch (option) {
                    case "Normal enemy" -> PixelArt.GOBLIN;
                    case "Chest room" -> PixelArt.CHEST;
                    case "Rest room" -> PixelArt.FIRE;
                    case "Boss room" -> PixelArt.HYDRA;
                    default -> title.startsWith("CHEST") ? PixelArt.CHEST : PixelArt.MAGIC;
                };
                JButton pick = button("<html><center>" + escape(option) + "</center></html>", icon, route ? 6 : 4,
                        () -> done.accept(index));
                pick.setName("option-" + i);
                choices.add(pick);
            }
            stage.add(choices, BorderLayout.CENTER);
            footer(null, null);
        });
    }

    @Override public boolean showRest(Player current, int healed) {
        return prompt(done -> {
            JPanel stage = scene("Rest room");
            JLabel fire = label("Recovered " + healed + " HP", 18, GOLD);
            attachIcon(fire, PixelArt.FIRE, 8);
            stage.add(fire, BorderLayout.CENTER);
            footer(null, button("Continue", null, 1, () -> done.accept(0)));
        }) != QUIT;
    }

    public void finish(BattleResult result) {
        // Stop background music when the adventure ends.
        AudioManager.stopMusic();
        if (result == BattleResult.PLAYER_QUIT) {
            SwingUtilities.invokeLater(frame::dispose);
            return;
        }
        prompt(done -> {
            JPanel stage = scene(result == BattleResult.PLAYER_WON ? "Victory" : "Defeat");
            stage.add(label(result == BattleResult.PLAYER_WON ? "The Hydra has fallen." : "Your adventure has ended.",
                    24, GOLD), BorderLayout.CENTER);
            if (history != null) {
                JLabel saveStatus = label("Saving run history...", 12, LIGHT);
                stage.add(saveStatus, BorderLayout.NORTH);
                history.snapshot().thenAccept(snapshot -> SwingUtilities.invokeLater(() -> {
                    saveStatus.setText("<html>" + escape(snapshot.status().isEmpty()
                            ? "Run saved. Open History to view completed runs." : snapshot.status()) + "</html>");
                }));
            }
            footer(null, button("Close", null, 1, () -> done.accept(0)));
        });
        SwingUtilities.invokeLater(frame::dispose);
    }

    private JPanel scene(String title) {
        root.removeAll();
        JPanel header = transparent(new BorderLayout());
        header.add(label(title, 21, LIGHT), BorderLayout.WEST);
        JPanel tools = transparent(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        tools.add(label(room, 14, GOLD));
        if (history != null) {
            JButton historyButton = button("History", null, 1, this::showHistory);
            historyButton.setName("history");
            historyButton.setMnemonic('H');
            historyButton.getAccessibleContext().setAccessibleDescription("View completed runs; return to the same game prompt.");
            tools.add(historyButton);
        }
        JButton deck = button("View deck", null, 1, () -> {
            if (pending != null && !pending.isDone()) {
                DeckDialog.show(frame, () -> new DeckOverview(player.getDeck().getOwnedCards()));
            }
        });
        deck.setName("view-deck");
        deck.setEnabled(player != null);
        tools.add(deck);
        header.add(tools, BorderLayout.EAST);
        root.add(header, BorderLayout.NORTH);
        JPanel stage = new DungeonBackdrop();
        stage.setBorder(new EmptyBorder(18, 24, 8, 24));
        JLabel hero = label("Adventurer", 14, LIGHT);
        attachIcon(hero, PixelArt.HERO, 5);
        stage.add(hero, BorderLayout.SOUTH);
        root.add(stage, BorderLayout.CENTER);
        return stage;
    }

    /** Modal navigation leaves the controller's pending game prompt untouched. */
    private void showHistory() {
        JDialog dialog = new JDialog(frame, "Run history", true);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel content = new JPanel(new BorderLayout(8, 12));
        content.setBorder(new EmptyBorder(12, 12, 12, 12));
        JLabel status = new JLabel("Loading history...");
        status.setName("history-status");
        content.add(status, BorderLayout.NORTH);
        DefaultTableModel model = new DefaultTableModel(new Object[] {
                "Completed (local time)", "Outcome", "Rooms cleared", "HP remaining", "Owned cards"}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable table = new JTable(model);
        table.setName("history-table");
        table.getAccessibleContext().setAccessibleName("Completed runs, newest first");
        table.setRowHeight(26);
        table.getColumnModel().getColumn(0).setPreferredWidth(240);
        content.add(new JScrollPane(table), BorderLayout.CENTER);
        JButton back = new JButton("Back to game");
        back.setName("history-back");
        back.addActionListener(event -> dialog.dispose());
        content.add(back, BorderLayout.SOUTH);
        dialog.setContentPane(content);
        dialog.getRootPane().setDefaultButton(back);
        dialog.getRootPane().registerKeyboardAction(event -> dialog.dispose(),
                KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.setSize(820, 440);
        dialog.setLocationRelativeTo(frame);
        history.snapshot().thenAccept(snapshot -> SwingUtilities.invokeLater(() -> {
            if (!dialog.isDisplayable()) { return; }
            var format = java.time.format.DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss z")
                    .withZone(java.time.ZoneId.systemDefault());
            for (RunSummary run : snapshot.runs()) {
                String completed;
                try { completed = format.format(run.completedAt()); }
                catch (java.time.DateTimeException outsideLocalRange) { completed = run.completedAt().toString(); }
                model.addRow(new Object[] {completed, run.outcome(),
                        run.roomsCleared(), run.remainingHp(), run.deckSize()});
            }
            String text = snapshot.status().isEmpty()
                    ? (snapshot.runs().isEmpty() ? "No completed runs yet." : "Completed runs, newest first.")
                    : snapshot.status();
            status.setText("<html>" + escape(text) + "</html>");
        }));
        dialog.setVisible(true);
    }

    private void footer(JPanel cards, JButton action) {
        JPanel footer = transparent(new BorderLayout(12, 8));
        JPanel stats = transparent(new GridLayout(3, 1, 0, 2));
        stats.add(stat(PixelArt.HEART, "HP " + player.getHp() + "/" + player.getMaxHp()));
        stats.add(stat(PixelArt.GEM, "MP " + player.getMp() + "/" + player.getMaxMp()));
        stats.add(stat(PixelArt.SHIELD, "Block " + player.getBlock()));
        footer.add(stats, BorderLayout.WEST);
        if (cards != null) { footer.add(cards, BorderLayout.CENTER); }
        if (action != null) { footer.add(action, BorderLayout.EAST); }
        String status = String.join(" / ", player.getStatusDescriptions());
        String recent = String.join("   •   ", messages);
        JLabel log = label("<html>" + (status.isEmpty() ? "" : escape(status) + "<br>")
                + escape(recent) + "</html>", 12, LIGHT);
        log.setHorizontalAlignment(SwingConstants.LEFT);
        footer.add(log, BorderLayout.SOUTH);
        root.add(footer, BorderLayout.SOUTH);
    }

    private static JLabel stat(PixelArt icon, String text) {
        JLabel label = label(text, 15, MINT);
        label.setIcon(icon.icon(2));
        label.setHorizontalAlignment(SwingConstants.LEFT);
        return label;
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static JPanel transparent(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    private static JLabel label(String text, int size, Color colour) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(new Font(Font.MONOSPACED, Font.BOLD, size));
        label.setForeground(colour);
        return label;
    }

    private static void attachIcon(JLabel label, PixelArt art, int scale) {
        label.setIcon(art.icon(scale));
        label.setHorizontalTextPosition(SwingConstants.CENTER);
        label.setVerticalTextPosition(SwingConstants.BOTTOM);
    }

    private static JButton button(String title, PixelArt art, int scale, Runnable action) {
        JButton button = new JButton(title);
        button.setFont(new Font(Font.MONOSPACED, Font.BOLD, 14));
        button.setBackground(PANEL);
        button.setForeground(LIGHT);
        button.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0x586675), 2),
                new EmptyBorder(8, 8, 8, 8)));
        if (art != null) {
            button.setIcon(art.icon(scale));
            button.setHorizontalTextPosition(SwingConstants.CENTER);
            button.setVerticalTextPosition(SwingConstants.BOTTOM);
        }
        button.addActionListener(event -> action.run());
        return button;
    }

    private static final class DungeonBackdrop extends JPanel {
        private static final long serialVersionUID = 1L;
        DungeonBackdrop() { super(new BorderLayout(0, 12)); }
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int floor = getHeight() * 3 / 4;
            g.setColor(new Color(0x1c2938));
            g.fillRect(0, 0, getWidth(), floor);
            g.setColor(new Color(0x243140));
            for (int y = 0; y < floor; y += 26) {
                for (int x = -((y / 26) % 2) * 38; x < getWidth(); x += 76) {
                    g.drawRect(x, y, 74, 24);
                }
            }
            g.setColor(new Color(0x34404a));
            g.fillRect(0, floor, getWidth(), getHeight() - floor);
            g.setColor(new Color(0x536068));
            g.fillRect(0, floor, getWidth(), 3);
        }
    }
}
