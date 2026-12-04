package edu.project.cardgame.ui;

import edu.project.cardgame.audio.AudioManager;
import edu.project.cardgame.card.*;
import edu.project.cardgame.character.*;
import edu.project.cardgame.combat.BattleResult;
import edu.project.cardgame.history.RunHistory;
import edu.project.cardgame.history.RunSummary;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayDeque;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

/** The controller waits on its game thread. Swing listeners complete only their own prompt. */
public final class SwingView implements GameView {
    private static final Color NIGHT = new Color(0x121925);
    private static final Color PANEL = new Color(0x263344);
    private static final Color PANEL_BORDER = new Color(0x586675);
    private static final Color LIGHT = new Color(0xf3edd9);
    private static final Color GOLD = new Color(0xe8ba75);
    private static final Color MINT = new Color(0xa9d3b5);

    private static final Color ATTACK_BG = new Color(0x4b242d);
    private static final Color ATTACK_BORDER = new Color(0xd96b6b);
    private static final Color DEFENSE_BG = new Color(0x1e3b4e);
    private static final Color DEFENSE_BORDER = new Color(0x5ca9d6);
    private static final Color HEAL_BG = new Color(0x1e4437);
    private static final Color HEAL_BORDER = new Color(0x5ec496);
    private static final Color SKILL_BG = new Color(0x34294a);
    private static final Color SKILL_BORDER = new Color(0x9e84d6);
    private static final Color DISABLED_BG = new Color(0x474c54);
    private static final Color DISABLED_BORDER = new Color(0x686f78);
    private static final Color TARGET_BG = new Color(0x3d222b);
    private static final Color ENEMY_ATTACK_GLOW = new Color(0xff5a5a);
    private static final Color HURT_FLASH = new Color(0xff3b3b);
    private static final Color BLOCK_FLASH = new Color(0x4fc3f7);

    // This mouse-driven game has no text entry and does not need a native IME context.
    private final JFrame frame = new JFrame("JavaDungeon") {
        private static final long serialVersionUID = 1L;
        @Override public java.awt.im.InputContext getInputContext() { return null; }
    };
    private final JPanel root = new JPanel(new BorderLayout(0, 8));
    private CompletableFuture<Integer> pending;
    private CompletableFuture<Void> activeAnimation;
    private Timer activeTimer;
    private volatile boolean closed;
    private final RunHistory history;

    // Game-thread state. The EDT reads it only while the controller waits for input or animation.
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
        // Use the same readable baseline for native Swing controls and dialogs.
        for (String key : List.of("Label.font", "Button.font", "Table.font", "TableHeader.font",
                "TextArea.font", "ComboBox.font", "ProgressBar.font", "ToolTip.font")) {
            Font font = UIManager.getFont(key);
            if (font != null && font.getSize() < 14) {
                UIManager.put(key, new javax.swing.plaf.FontUIResource(font.deriveFont(14f)));
            }
        }
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) {
                AudioManager.stopMusic();
                closed = true;
                if (activeTimer != null) { activeTimer.stop(); activeTimer = null; }
                if (activeAnimation != null) { activeAnimation.complete(null); }
                if (pending != null) { pending.complete(QUIT); }
            }
        });
        root.setBackground(NIGHT);
        root.setBorder(new EmptyBorder(10, 14, 10, 14));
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
            clearShortcuts();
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

    private void clearShortcuts() {
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).clear();
        root.getActionMap().clear();
    }

    private void bindShortcut(int keyCode, String actionKey, Runnable action) {
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(keyCode, 0), actionKey);
        root.getActionMap().put(actionKey, new AbstractAction() {
            private static final long serialVersionUID = 1L;
            @Override public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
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
            JLabel subtitle = label("A Card-Based Dungeon Adventure", 16, LIGHT);

            JLabel hero = label("", 16, LIGHT);
            attachIcon(hero, PixelArt.HERO, 8);

            JButton start = button("Start Game", null, 1, () -> done.accept(0));
            start.setName("start-game");
            styleButton(start, new Color(0x287D46), new Color(0x65C785), 2, 10, 18);

            JButton exit = button("Exit Game", null, 1, () -> done.accept(QUIT));
            exit.setName("exit-game");

            title.setAlignmentX(Component.CENTER_ALIGNMENT);
            subtitle.setAlignmentX(Component.CENTER_ALIGNMENT);
            hero.setAlignmentX(Component.CENTER_ALIGNMENT);
            start.setAlignmentX(Component.CENTER_ALIGNMENT);
            exit.setAlignmentX(Component.CENTER_ALIGNMENT);

            Dimension buttonSize = new Dimension(300, 46);
            start.setPreferredSize(buttonSize);
            start.setMaximumSize(buttonSize);
            exit.setPreferredSize(buttonSize);
            exit.setMaximumSize(buttonSize);

            menu.add(title);
            menu.add(Box.createVerticalStrut(8));
            menu.add(subtitle);
            menu.add(Box.createVerticalStrut(20));
            menu.add(hero);
            menu.add(Box.createVerticalStrut(24));
            menu.add(start);
            menu.add(Box.createVerticalStrut(12));

            if (history != null) {
                JButton historyButton = button("History", null, 1, this::showHistory);
                historyButton.setName("title-history");
                historyButton.setAlignmentX(Component.CENTER_ALIGNMENT);
                historyButton.setPreferredSize(buttonSize);
                historyButton.setMaximumSize(buttonSize);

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
        room = "Room " + number + "  /  " + name;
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

    @Override public void onPlayerAttack() {
        AudioManager.playAttack();
    }

    @Override public void onPlayerHurt() {
        // Sound is played in sync with the impact frame inside showEnemyAction.
    }

    /** Animate each enemy's action one by one; blocks the game thread until finished. */
    @Override public boolean showEnemyAction(Player current, List<Enemy> encounter, Enemy actor, String intent,
                                             int hpLost, int blockLost, boolean attacked) {
        CompletableFuture<Void> done = new CompletableFuture<>();
        int postHp = current.getHp();
        int maxHp = current.getMaxHp();
        int preHp = Math.min(maxHp, postHp + hpLost);
        int postBlock = current.getBlock();
        int preBlock = postBlock + blockLost;
        int mp = current.getMp();
        int maxMp = current.getMaxMp();
        List<Enemy> snapshot = List.copyOf(encounter);

        SwingUtilities.invokeLater(() -> {
            if (closed) { done.complete(null); return; }
            player = current;
            enemies = snapshot;
            pending = null;
            activeAnimation = done;
            clearShortcuts();

            AnimatedHero heroPanel = new AnimatedHero();
            JPanel stage = sceneWithHero("Enemy turn — " + actor.getName() + ": " + intent, heroPanel, false);

            JPanel row = transparent(new GridLayout(1, 0, 12, 0));
            AnimatedEnemyTile[] actorHolder = new AnimatedEnemyTile[1];
            for (Enemy enemy : snapshot) {
                if (!enemy.isAlive()) { continue; }
                boolean isActor = enemy == actor;
                JPanel tile = enemyTile(enemy, -1, null, isActor, isActor && attacked);
                AnimatedEnemyTile wrapper = new AnimatedEnemyTile(tile);
                if (isActor) { actorHolder[0] = wrapper; }
                row.add(wrapper);
            }
            stage.add(row, BorderLayout.CENTER);

            // Disable all cards and end-turn button in gray so the player waits until the animation finishes.
            JPanel lockedCards = buildLockedCards();
            JButton waiting = button("Enemy turn...", null, 1, () -> { });
            waiting.setName("enemy-turn");
            waiting.setEnabled(false);
            waiting.setPreferredSize(new Dimension(112, 120));
            styleDisabledButton(waiting, 8, 10);

            JLabel hpStat = stat(PixelArt.HEART, "HP " + preHp + "/" + maxHp);
            JLabel mpStat = stat(PixelArt.GEM, "MP " + mp + "/" + maxMp);
            JLabel blockStat = stat(PixelArt.SHIELD, "Block " + preBlock);
            footerWithStats(hpStat, mpStat, blockStat, lockedCards, waiting);

            root.revalidate();
            root.repaint();

            String callout;
            Color calloutColor;
            if (attacked) {
                if (hpLost > 0 && blockLost > 0) {
                    callout = "-" + hpLost + " HP  (Blocked " + blockLost + ")";
                    calloutColor = HURT_FLASH;
                } else if (hpLost > 0) {
                    callout = "-" + hpLost + " HP!";
                    calloutColor = HURT_FLASH;
                } else if (blockLost > 0) {
                    callout = "BLOCKED (-" + blockLost + ")";
                    calloutColor = BLOCK_FLASH;
                } else {
                    callout = "ATTACKED!";
                    calloutColor = GOLD;
                }
            } else {
                callout = actor.getName() + ": " + intent;
                calloutColor = GOLD;
            }

            final int totalFrames = 24; // 24 * 25ms = 600ms per enemy
            final int impactFrame = 8;
            int[] frameIndex = {0};
            Timer timer = new Timer(25, null);
            activeTimer = timer;
            timer.addActionListener(e -> {
                if (closed) {
                    timer.stop();
                    activeTimer = null;
                    done.complete(null);
                    return;
                }
                int f = frameIndex[0]++;
                if (actorHolder[0] != null) {
                    int lunge = f < impactFrame
                            ? (int) Math.round(28.0 * (f + 1) / impactFrame)
                            : f < 16
                            ? (int) Math.round(28.0 * (16 - f) / (16.0 - impactFrame))
                            : 0;
                    actorHolder[0].setOffsetY(attacked ? lunge : -(lunge / 3));
                }

                if (f == impactFrame) {
                    if (attacked) {
                        AudioManager.playHurt();
                        Color flashColor = hpLost > 0 ? HURT_FLASH : BLOCK_FLASH;
                        heroPanel.triggerHit(callout, calloutColor, flashColor);
                    } else {
                        heroPanel.showNotice(callout, calloutColor);
                    }
                    hpStat.setText("HP " + postHp + "/" + maxHp);
                    blockStat.setText("Block " + postBlock);
                } else if (f > impactFrame && f <= 16 && attacked) {
                    int step = f - impactFrame;
                    int amplitude = Math.max(0, 11 - step * 2);
                    int shake = (step % 2 == 0 ? 1 : -1) * amplitude;
                    float alpha = Math.max(0f, 0.72f * (1.0f - step / 8.0f));
                    heroPanel.updateHit(shake, alpha);
                } else if (f > 16 && attacked) {
                    heroPanel.updateHit(0, 0f);
                }

                if (f >= totalFrames) {
                    timer.stop();
                    activeTimer = null;
                    activeAnimation = null;
                    done.complete(null);
                }
            });
            timer.setInitialDelay(0);
            timer.start();
        });
        done.join();
        return !closed; // A window closed during the animation cancels the whole battle.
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
        String headerTitle = aiming
                ? "Choose a target for " + hand.get(selectedCard).getName()
                : "Your turn";
        JPanel stage = scene(headerTitle);
        JPanel row = transparent(new GridLayout(1, 0, 12, 0));
        for (Enemy enemy : enemies) {
            if (!enemy.isAlive()) { continue; }
            int target = targets.indexOf(enemy);
            JPanel tile = enemyTile(enemy, target, done, false, false);
            JPanel slot = transparent(new GridBagLayout());
            slot.add(tile);
            row.add(slot);
        }
        stage.add(row, BorderLayout.CENTER);

        JPanel cards = transparent(new GridLayout(1, 0, 8, 0));
        boolean anyPlayable = false;
        for (int i = 0; i < hand.size(); i++) {
            int index = i;
            Card card = hand.get(i);
            boolean enoughMp = card.getCost() <= player.getMp();
            if (enoughMp) { anyPlayable = true; }
            boolean selected = aiming && i == selectedCard;
            boolean inactive = aiming && !selected;
            boolean disabled = inactive || !enoughMp;

            JButton play = buildCardButton(card, disabled, selected, () -> done.accept(index));
            play.setName("card-" + i);
            play.setEnabled(!aiming && enoughMp);
            cards.add(play);
        }

        JButton action = button(aiming ? "Cancel" : "End turn", null, 1, () -> done.accept(END_TURN));
        action.setName(aiming ? "cancel" : "end-turn");
        action.setPreferredSize(new Dimension(112, 120));

        if (aiming) {
            styleButton(action, new Color(0x4A3326), GOLD, 2, 8, 10);
            bindShortcut(KeyEvent.VK_ESCAPE, "cancel-target", () -> done.accept(END_TURN));
        } else if (!anyPlayable) {
            styleButton(action, new Color(0x287D46), new Color(0x65C785), 2, 8, 10);
            action.setForeground(Color.WHITE);
        }

        footer(cards, action);
    }

    private JPanel buildLockedCards() {
        JPanel cards = transparent(new GridLayout(1, 0, 8, 0));
        if (hand.isEmpty()) {
            return cards;
        }
        for (int i = 0; i < hand.size(); i++) {
            JButton locked = buildCardButton(hand.get(i), true, false, () -> { });
            locked.setName("locked-card-" + i);
            locked.setEnabled(false);
            cards.add(locked);
        }
        return cards;
    }

    private JButton buildCardButton(Card card, boolean disabled, boolean selected, Runnable action) {
        boolean isDefense = card instanceof BlockCard;
        boolean isAttack = card instanceof AttackCard || card instanceof AreaAttackCard || card instanceof WeakAttackCard;
        boolean isHeal = card instanceof HealCard;
        PixelArt art = isDefense ? PixelArt.SHIELD : isAttack ? PixelArt.SWORD
                : isHeal ? PixelArt.HEART : PixelArt.MAGIC;
        String roleTag = isDefense ? "DEFENSE"
                : card instanceof AreaAttackCard ? "AOE ATTACK"
                : isAttack ? "ATTACK"
                : isHeal ? "HEAL" : "SKILL";

        String roleColor = disabled ? "#9AA1AA"
                : isDefense ? "#7FD0FA"
                : isAttack ? "#FF9494"
                : isHeal ? "#7FE3B2" : "#C9B3FF";
        String mpColor = disabled ? "#9AA1AA" : "#E8BA75";
        String textColor = disabled ? "#B2B8C2" : "#F3EDD9";
        String descColor = disabled ? "#9299A3" : "#D8E1EC";

        JButton play = button(
                "<html><center>"
                + "<span style='font-size:14pt; color:" + roleColor + "'>" + roleTag + "</span><br>"
                + "<b style='font-size:18pt; color:" + textColor + "'>" + escape(card.getName()) + "</b><br>"
                + "<b style='font-size:14pt; color:" + mpColor + "'>" + card.getCost() + " MP</b><br>"
                + "<div style='width:120pt; text-align:center; font-size:14pt; font-weight:normal; color:" + descColor + "'>"
                + escape(card.getDescription())
                + "</div></center></html>",
                art, 2, action);

        play.setToolTipText(card.getName() + " (" + card.getCost() + " MP) - " + card.getDescription());
        play.getAccessibleContext().setAccessibleDescription(card.getDescription());

        Color baseBg = isDefense ? DEFENSE_BG : isAttack ? ATTACK_BG : isHeal ? HEAL_BG : SKILL_BG;
        Color baseBorder = isDefense ? DEFENSE_BORDER : isAttack ? ATTACK_BORDER : isHeal ? HEAL_BORDER : SKILL_BORDER;

        if (selected) {
            styleButton(play, baseBg, GOLD, 3, 6, 6);
        } else if (disabled) {
            styleDisabledButton(play, 6, 6);
        } else {
            styleButton(play, baseBg, baseBorder, 2, 6, 6);
        }
        return play;
    }

    private JPanel enemyTile(Enemy enemy, int targetIndex, IntConsumer done, boolean acting, boolean attacking) {
        JPanel tile = transparent(new BorderLayout(0, 3));
        Color intentColor = acting && attacking ? ENEMY_ATTACK_GLOW : GOLD;
        JLabel intent = label("<html><center>" + escape(enemy.getIntent()) + "</center></html>", 13, intentColor);
        tile.add(intent, BorderLayout.NORTH);

        PixelArt sprite = enemy instanceof Hydra ? PixelArt.HYDRA : enemy instanceof Slime ? PixelArt.SLIME
                : enemy instanceof Guard ? PixelArt.GUARD : PixelArt.GOBLIN;
        int scale = enemy instanceof Slime && enemy.getMaxHp() == 10 ? 4 : 5;
        JComponent portrait;
        if (targetIndex >= 0 && done != null) {
            String targetLabel = "<html><center><font color='#F3EDD9'>"
                    + escape(enemy.getName())
                    + "</font><br><span style='color:#E8BA75; font-size:14pt'>CLICK TO ATTACK</span></center></html>";
            JButton pick = button(targetLabel, sprite, scale, () -> done.accept(targetIndex));
            pick.setName("target-" + targetIndex);
            int padV = enemy instanceof Hydra ? 2 : 5;
            int padH = enemy instanceof Hydra ? 8 : 12;
            styleButton(pick, TARGET_BG, GOLD, 2, padV, padH);
            portrait = pick;
        } else {
            JLabel idle = label(enemy.getName(), 15, acting ? GOLD : LIGHT);
            attachIcon(idle, sprite, scale);
            if (acting) {
                Color glow = attacking ? ENEMY_ATTACK_GLOW : DEFENSE_BORDER;
                idle.setOpaque(true);
                idle.setBackground(attacking ? new Color(0x4d1f26) : new Color(0x1f3647));
                idle.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(glow, 3),
                        new EmptyBorder(4, 10, 4, 10)));
            }
            portrait = idle;
        }
        if (enemy instanceof Hydra hydra) {
            Icon boss = HydraSprite.icon(hydra.getHeadCount(), 1);
            if (portrait instanceof JButton pick) { pick.setIcon(boss); }
            else { ((JLabel) portrait).setIcon(boss); }
        }
        tile.add(portrait, BorderLayout.CENTER);
        String effects = String.join(" / ", enemy.getStatusDescriptions());
        JPanel vitals = transparent(new BorderLayout(8, 3));
        JProgressBar hp = new JProgressBar(0, enemy.getMaxHp());
        hp.setValue(enemy.getHp());
        hp.setStringPainted(true);
        hp.setString("HP " + enemy.getHp() + "/" + enemy.getMaxHp());
        hp.setForeground(new Color(0x83b493));
        hp.setBackground(PANEL);
        hp.setBorderPainted(false);
        vitals.add(hp, BorderLayout.CENTER);
        vitals.add(label("Block " + enemy.getBlock(), 12, enemy.getBlock() > 0 ? GOLD : MINT), BorderLayout.EAST);
        if (!effects.isEmpty()) {
            vitals.add(label("<html><center>" + escape(effects) + "</center></html>", 11, GOLD), BorderLayout.SOUTH);
        }
        tile.add(vitals, BorderLayout.SOUTH);
        return tile;
    }

    @Override public int chooseOption(String title, List<String> options) {
        return prompt(done -> {
            boolean route = title.startsWith("NEXT ROOM");
            JPanel stage = scene(route ? "Choose your route" : title);
            JPanel choices = transparent(new GridLayout(1, 0, 14, 0));
            int textWidthPt = options.size() >= 4 ? 140 : 180;
            int cardHeight = route ? 200 : 210;

            for (int i = 0; i < options.size(); i++) {
                int index = i;
                String option = options.get(i);
                OptionStyle style = optionStyle(title, option);
                String formatted = formatOptionHtml(option, style.tagColor, style.tag, textWidthPt);
                JButton pick = button(formatted, style.icon, route ? 5 : 4, () -> done.accept(index));
                pick.setName("option-" + i);
                styleButton(pick, style.bg, style.border, 2, 12, 10);
                Dimension naturalSize = pick.getPreferredSize();
                pick.setPreferredSize(new Dimension(naturalSize.width, Math.max(cardHeight, naturalSize.height)));
                choices.add(pick);
            }
            JPanel centered = transparent(new GridBagLayout());
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.weightx = 1.0;
            int sideMargin = options.size() <= 2 ? 120 : 12;
            gbc.insets = new Insets(0, sideMargin, 0, sideMargin);
            centered.add(choices, gbc);
            stage.add(centered, BorderLayout.CENTER);
            footer(null, null);
        });
    }

    private record OptionStyle(PixelArt icon, Color bg, Color border, String tag, String tagColor) { }

    private static OptionStyle optionStyle(String title, String option) {
        String lower = option.toLowerCase();
        if (option.equals("Normal enemy")) {
            return new OptionStyle(PixelArt.GOBLIN, ATTACK_BG, ATTACK_BORDER, "BATTLE", "#FF9494");
        }
        if (option.equals("Chest room")) {
            return new OptionStyle(PixelArt.CHEST, new Color(0x3D3422), GOLD, "TREASURE", "#E8BA75");
        }
        if (option.equals("Rest room")) {
            return new OptionStyle(PixelArt.FIRE, HEAL_BG, HEAL_BORDER, "RECOVER", "#7FE3B2");
        }
        if (option.equals("Boss room")) {
            return new OptionStyle(PixelArt.HYDRA, new Color(0x4A1D28), new Color(0xF06A6A), "BOSS", "#FF8585");
        }
        if (option.equals("Not choose")) {
            return new OptionStyle(PixelArt.MAGIC, DISABLED_BG, DISABLED_BORDER, "SKIP", "#C4CBD4");
        }
        if (lower.contains("block")) {
            return new OptionStyle(PixelArt.SHIELD, DEFENSE_BG, DEFENSE_BORDER, "DEFENSE", "#7FD0FA");
        }
        if (lower.contains("restore") || lower.contains("hp/mp") || lower.contains("maximum hp")) {
            return new OptionStyle(PixelArt.HEART, HEAL_BG, HEAL_BORDER, "UPGRADE / HEAL", "#7FE3B2");
        }
        if (lower.contains("maximum mp")) {
            return new OptionStyle(PixelArt.GEM, DEFENSE_BG, DEFENSE_BORDER, "UPGRADE", "#7FD0FA");
        }
        if (lower.contains("damage") || lower.contains("attack")) {
            return new OptionStyle(PixelArt.SWORD, ATTACK_BG, ATTACK_BORDER, "ATTACK", "#FF9494");
        }
        if (title.startsWith("CHEST")) {
            return new OptionStyle(PixelArt.CHEST, new Color(0x3B3224), GOLD, "REWARD", "#E8BA75");
        }
        return new OptionStyle(PixelArt.MAGIC, SKILL_BG, SKILL_BORDER, "SKILL", "#C9B3FF");
    }

    private static String formatOptionHtml(String option, String tagColor, String tag, int widthPt) {
        int split = option.indexOf(": ");
        String badge = "<span style='font-size:14pt; color:" + tagColor + "'>" + tag + "</span><br>";
        if (split > 0) {
            String head = option.substring(0, split);
            String desc = option.substring(split + 2);
            return "<html><div style='width:" + widthPt + "pt; text-align:center'>" + badge
                    + "<b style='font-size:18pt; color:#FFFFFF'>" + escape(head) + "</b><br><br>"
                    + "<span style='font-size:14pt; font-weight:normal; color:#DCE6F2'>"
                    + escape(desc) + "</span></div></html>";
        }
        return "<html><div style='width:" + widthPt + "pt; text-align:center'>" + badge
                + "<b style='font-size:18pt; color:#FFFFFF'>"
                + escape(option) + "</b></div></html>";
    }

    @Override public boolean showRest(Player current, int healed) {
        return prompt(done -> {
            JPanel stage = scene("Rest room");
            JLabel fire = label("Recovered " + healed + " HP", 18, GOLD);
            attachIcon(fire, PixelArt.FIRE, 7);
            stage.add(fire, BorderLayout.CENTER);
            footer(null, button("Continue", null, 1, () -> done.accept(0)));
        }) != QUIT;
    }

    /** Returns true when the player requests a fresh adventure in this window. */
    public boolean finish(BattleResult result) {
        // Stop background music when the adventure ends.
        AudioManager.stopMusic();
        if (result == BattleResult.PLAYER_QUIT) {
            SwingUtilities.invokeLater(frame::dispose);
            return false;
        }
        int choice = prompt(done -> {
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
            JButton replay = button("Play again", null, 1, () -> done.accept(0));
            replay.setName("play-again");
            JPanel actions = transparent(new FlowLayout(FlowLayout.RIGHT, 12, 0));
            actions.add(replay);
            actions.add(button("Close", null, 1, () -> done.accept(QUIT)));
            stage.add(actions, BorderLayout.SOUTH);
            footer(null, null);
        });
        if (choice == 0) {
            enemies = List.of();
            hand = List.of();
            selectedCard = 0;
            messages.clear();
            return true;
        }
        SwingUtilities.invokeLater(frame::dispose);
        return false;
    }

    private JPanel scene(String title) {
        JLabel hero = label("Adventurer", 13, LIGHT);
        attachIcon(hero, PixelArt.HERO, 4);
        return sceneWithHero(title, hero, true);
    }

    private JPanel sceneWithHero(String title, JComponent heroComponent, boolean toolsEnabled) {
        root.removeAll();
        JPanel header = transparent(new BorderLayout(12, 0));
        int titleSize = title.length() > 38 ? 16 : 19;
        JLabel titleLabel = label(title, titleSize, toolsEnabled ? LIGHT : GOLD);
        titleLabel.setHorizontalAlignment(SwingConstants.LEFT);
        header.add(titleLabel, BorderLayout.CENTER);
        JPanel tools = transparent(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        tools.add(label(room, 13, GOLD));
        if (history != null) {
            JButton historyButton = button("History", null, 1, this::showHistory);
            historyButton.setName("history");
            historyButton.setMnemonic('H');
            historyButton.setEnabled(toolsEnabled);
            historyButton.getAccessibleContext().setAccessibleDescription("View completed runs; return to the same game prompt.");
            tools.add(historyButton);
        }
        JButton deck = button("View deck", null, 1, () -> {
            if (pending != null && !pending.isDone()) {
                DeckDialog.show(frame, () -> new DeckOverview(player.getDeck().getOwnedCards()));
            }
        });
        deck.setName("view-deck");
        deck.setEnabled(toolsEnabled && player != null);
        tools.add(deck);
        header.add(tools, BorderLayout.SOUTH);
        root.add(header, BorderLayout.NORTH);
        JPanel stage = new DungeonBackdrop();
        stage.setBorder(new EmptyBorder(10, 16, 6, 16));
        stage.add(heroComponent, BorderLayout.SOUTH);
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
        footerWithStats(
                stat(PixelArt.HEART, "HP " + player.getHp() + "/" + player.getMaxHp()),
                stat(PixelArt.GEM, "MP " + player.getMp() + "/" + player.getMaxMp()),
                stat(PixelArt.SHIELD, "Block " + player.getBlock()),
                cards, action);
    }

    private void footerWithStats(JLabel hpStat, JLabel mpStat, JLabel blockStat, JPanel cards, JButton action) {
        JPanel footer = transparent(new BorderLayout(10, 6));
        JPanel stats = transparent(new GridLayout(3, 1, 0, 2));
        stats.add(hpStat);
        stats.add(mpStat);
        stats.add(blockStat);
        footer.add(stats, BorderLayout.WEST);
        if (cards != null) {
            // Keep text at its natural size; scroll instead of squeezing narrow hands.
            JScrollPane handScroll = new JScrollPane(cards,
                    ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
                    ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
            handScroll.setBorder(null);
            handScroll.setOpaque(false);
            handScroll.getViewport().setOpaque(false);
            handScroll.getHorizontalScrollBar().setUnitIncrement(32);
            footer.add(handScroll, BorderLayout.CENTER);
        }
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
        JLabel label = label(text, 14, MINT);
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
        label.setFont(new Font(Font.SANS_SERIF, Font.BOLD, Math.max(14, size)));
        label.setForeground(colour);
        label.setBorder(new EmptyBorder(0, 2, 0, 4));
        return label;
    }

    private static void attachIcon(JLabel label, PixelArt art, int scale) {
        label.setIcon(art.icon(scale));
        label.setHorizontalTextPosition(SwingConstants.CENTER);
        label.setVerticalTextPosition(SwingConstants.BOTTOM);
    }

    private static void styleDisabledButton(JButton button, int padV, int padH) {
        styleButton(button, DISABLED_BG, DISABLED_BORDER, 1, padV, padH);
        button.setForeground(new Color(0xa6adb8));
        button.setCursor(Cursor.getDefaultCursor());
    }

    private static void styleButton(JButton button, Color bg, Color borderColor, int thickness, int padV, int padH) {
        button.setBackground(bg);
        Border normal = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderColor, thickness),
                new EmptyBorder(padV, padH, padV, padH));
        Border hover = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(GOLD, thickness),
                new EmptyBorder(padV, padH, padV, padH));
        button.setBorder(normal);
        button.putClientProperty("baseBg", bg);
        button.putClientProperty("hoverBg", brighten(bg));
        button.putClientProperty("normalBorder", normal);
        button.putClientProperty("hoverBorder", hover);
    }

    private static Color brighten(Color c) {
        return new Color(
                Math.min(255, c.getRed() + 24),
                Math.min(255, c.getGreen() + 24),
                Math.min(255, c.getBlue() + 24));
    }

    private static JButton button(String title, PixelArt art, int scale, Runnable action) {
        JButton button = new JButton(title);
        button.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        button.setForeground(LIGHT);
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setContentAreaFilled(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        styleButton(button, PANEL, PANEL_BORDER, 2, 8, 10);
        if (art != null) {
            button.setIcon(art.icon(scale));
            button.setHorizontalTextPosition(SwingConstants.CENTER);
            button.setVerticalTextPosition(SwingConstants.BOTTOM);
        }
        button.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) {
                if (!button.isEnabled()) { return; }
                Color hoverBg = (Color) button.getClientProperty("hoverBg");
                Border hoverBorder = (Border) button.getClientProperty("hoverBorder");
                if (hoverBg != null) { button.setBackground(hoverBg); }
                if (hoverBorder != null) { button.setBorder(hoverBorder); }
            }
            @Override public void mouseExited(MouseEvent e) {
                Color baseBg = (Color) button.getClientProperty("baseBg");
                Border normalBorder = (Border) button.getClientProperty("normalBorder");
                if (baseBg != null) { button.setBackground(baseBg); }
                if (normalBorder != null) { button.setBorder(normalBorder); }
            }
        });
        button.addActionListener(event -> action.run());
        return button;
    }

    /** Centers an enemy tile while allowing smooth vertical lunge animation without shifting siblings. */
    private static final class AnimatedEnemyTile extends JPanel {
        private static final long serialVersionUID = 1L;
        private int offsetY;

        AnimatedEnemyTile(JPanel tile) {
            super(new GridBagLayout());
            setOpaque(false);
            add(tile);
        }

        void setOffsetY(int y) {
            offsetY = y;
            repaint();
        }

        @Override protected void paintChildren(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.translate(0, offsetY);
            super.paintChildren(g2);
            g2.dispose();
        }
    }

    /** Displays the Adventurer with impact shake, hit flash, and floating damage/block callout. */
    private static final class AnimatedHero extends JPanel {
        private static final long serialVersionUID = 1L;
        private final JLabel callout = label(" ", 15, HURT_FLASH);
        private int shakeX;
        private float flashAlpha;
        private Color flashColor = HURT_FLASH;

        AnimatedHero() {
            super(new BorderLayout(0, 2));
            setOpaque(false);
            add(callout, BorderLayout.NORTH);
            JLabel hero = label("Adventurer", 13, LIGHT);
            attachIcon(hero, PixelArt.HERO, 4);
            add(hero, BorderLayout.CENTER);
        }

        void triggerHit(String text, Color textColor, Color flash) {
            callout.setText(text);
            callout.setForeground(textColor);
            flashColor = flash;
            flashAlpha = 0.72f;
            shakeX = 12;
            repaint();
        }

        void showNotice(String text, Color textColor) {
            callout.setText(text);
            callout.setForeground(textColor);
            repaint();
        }

        void updateHit(int shake, float alpha) {
            shakeX = shake;
            flashAlpha = alpha;
            repaint();
        }

        @Override protected void paintChildren(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.translate(shakeX, 0);
            super.paintChildren(g2);
            if (flashAlpha > 0.01f) {
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, flashAlpha));
                g2.setColor(flashColor);
                int w = 96;
                int h = Math.max(40, getHeight() - 18);
                g2.fillRoundRect((getWidth() - w) / 2, 18, w, h, 16, 16);
            }
            g2.dispose();
        }
    }

    private static final class DungeonBackdrop extends JPanel {
        private static final long serialVersionUID = 1L;
        DungeonBackdrop() { super(new BorderLayout(0, 8)); }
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
