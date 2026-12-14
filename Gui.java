package gui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Arc2D;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.border.AbstractBorder;
import javax.swing.border.Border;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import activities.Activities.Activity;
import activities.Activities.ActivityIntensity;
import activities.Activities.ActivityTracker;
import activities.Activities.Cycling;
import activities.Activities.DistanceActivity;
import activities.Activities.Running;
import activities.Activities.StrengthTraining;
import activities.Activities.Swimming;
import activities.Activities.Walking;
import app.App.DataManager;
import app.App.Goal;
import app.App.WellnessReport;
import model.Model.Gender;
import model.Model.UnitSystem;
import model.Model.User;
import nutrition.Nutrition.FoodItem;
import nutrition.Nutrition.Meal;
import nutrition.Nutrition.MealType;
import nutrition.Nutrition.NutritionLog;
import nutrition.Nutrition.WaterIntake;
import wellbeing.Wellbeing.InvalidInputException;
import wellbeing.Wellbeing.Mood;
import wellbeing.Wellbeing.MoodEntry;
import wellbeing.Wellbeing.SleepRecord;

public final class Gui {
    private Gui() {
    }

    public static void main(String[] args) {
        WellnessApp.main(args);
    }

    public static class WellnessApp extends JFrame {
        private final DataManager data = DataManager.getInstance();
        private final CardLayout cards = new CardLayout();
        private final JPanel content = new JPanel(cards);
        private final Map<String, Page> pages = new LinkedHashMap<>();
        private final List<NavItem> navItems = new ArrayList<>();
        private final JLabel userName = Theme.label("", Font.BOLD, 14, Color.WHITE);
        private final JLabel userScore = Theme.label("", Font.PLAIN, 12, Theme.SIDEBAR_TEXT);
        private Toast toast;
        private Page current;

        public static void main(String[] args) {
            SwingUtilities.invokeLater(() -> {
                Theme.install();
                new WellnessApp().start();
            });
        }

        public WellnessApp() {
            super("WellnessHub");
            setDefaultCloseOperation(EXIT_ON_CLOSE);
            setMinimumSize(new Dimension(980, 680));
            setSize(1180, 780);
            setLocationRelativeTo(null);
            addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    save();
                }
            });
        }

        private void start() {
            toast = new Toast(getLayeredPane());
            showProfileForm();
            setVisible(true);
        }

        void showProfileForm() {
            setContentPane(new ProfilePage(this));
            revalidate();
            repaint();
        }

        void enter(User user) {
            data.setDataFile(DataManager.dataFileFor(user.getName()));
            boolean returning = false;
            String problem = null;
            if (data.dataFileExists()) {
                try {
                    data.load();
                    data.updateProfile(user);
                    returning = true;
                } catch (IOException e) {
                    File bad = new File(data.getDataFile() + ".bad");
                    new File(data.getDataFile()).renameTo(bad);
                    problem = "Your old data was damaged and kept as " + bad.getName();
                }
            }
            if (!returning) {
                data.createProfile(user);
            }
            save();
            showMain();
            revalidate();
            if (problem != null) {
                error(problem);
            } else {
                notice((returning ? "Welcome back, " : "Welcome, ") + user.getName() + "!");
            }
        }

        void signOut() {
            save();
            data.reset();
            pages.clear();
            navItems.clear();
            content.removeAll();
            current = null;
            showProfileForm();
            notice("You have been signed out.");
        }

        private void showMain() {
            pages.put("Dashboard", new DashboardPage(this));
            pages.put("Activity", new ActivityPage(this));
            pages.put("Food & Water", new FoodPage(this));
            pages.put("Sleep & Mood", new WellbeingPage(this));
            pages.put("Reports", new ReportPage(this));
            for (Map.Entry<String, Page> entry : pages.entrySet()) {
                content.add(entry.getValue(), entry.getKey());
            }

            JPanel root = new JPanel(new BorderLayout());
            root.add(buildSidebar(), BorderLayout.WEST);
            root.add(content, BorderLayout.CENTER);
            setContentPane(root);
            open("Dashboard");
        }

        private JComponent buildSidebar() {
            JPanel side = new JPanel(new BorderLayout());
            side.setBackground(Theme.SIDEBAR);
            side.setPreferredSize(new Dimension(230, 0));

            JPanel top = new JPanel();
            top.setOpaque(false);
            top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
            top.setBorder(Theme.padding(26, 20, 10, 16));
            JPanel logo = new JPanel(new BorderLayout(10, 0));
            logo.setOpaque(false);
            logo.add(new Logo(), BorderLayout.WEST);
            logo.add(Theme.label("WellnessHub", Font.BOLD, 19, Color.WHITE), BorderLayout.CENTER);
            logo.setAlignmentX(LEFT_ALIGNMENT);
            logo.setMaximumSize(new Dimension(220, 34));
            top.add(logo);
            top.add(javax.swing.Box.createVerticalStrut(30));
            JLabel menu = Theme.label("MENU", Font.BOLD, 11, new Color(0x6F8A8C));
            menu.setBorder(Theme.padding(0, 6, 8, 0));
            top.add(menu);
            for (String name : pages.keySet()) {
                NavItem item = new NavItem(name);
                navItems.add(item);
                top.add(item);
                top.add(javax.swing.Box.createVerticalStrut(4));
            }
            side.add(top, BorderLayout.NORTH);

            JPanel user = new JPanel(new BorderLayout(10, 0));
            user.setOpaque(false);
            user.setBorder(Theme.padding(14, 20, 22, 16));
            JPanel names = new JPanel(new BorderLayout(0, 2));
            names.setOpaque(false);
            names.add(userName, BorderLayout.NORTH);
            names.add(userScore, BorderLayout.CENTER);
            user.add(new Avatar(), BorderLayout.WEST);
            user.add(names, BorderLayout.CENTER);
            JLabel signOut = Theme.label("Sign out", Font.BOLD, 13, Theme.SIDEBAR_TEXT);
            signOut.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            signOut.setBorder(Theme.padding(0, 20, 22, 16));
            signOut.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    signOut();
                }

                @Override
                public void mouseEntered(MouseEvent e) {
                    signOut.setForeground(Color.WHITE);
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    signOut.setForeground(Theme.SIDEBAR_TEXT);
                }
            });
            user.setBorder(Theme.padding(14, 20, 12, 16));
            JPanel bottom = new JPanel(new BorderLayout());
            bottom.setOpaque(false);
            bottom.add(user, BorderLayout.CENTER);
            bottom.add(signOut, BorderLayout.SOUTH);
            side.add(bottom, BorderLayout.SOUTH);
            updateUserBox();
            return side;
        }

        private void open(String name) {
            current = pages.get(name);
            current.refresh();
            cards.show(content, name);
            for (NavItem item : navItems) {
                item.setActive(item.name.equals(name));
            }
        }

        void changed(String message) {
            save();
            if (current != null) {
                current.refresh();
            }
            updateUserBox();
            notice(message);
        }

        private void updateUserBox() {
            if (!data.hasProfile()) {
                return;
            }
            userName.setText(data.getUser().getName());
            userScore.setText(String.format("Today's score: %.0f / 100", data.getDailyScore()));
            repaint();
        }

        void notice(String message) {
            toast.show(message, false);
        }

        void error(String message) {
            toast.show(message, true);
        }

        private void save() {
            if (!data.hasProfile()) {
                return;
            }
            try {
                data.save();
            } catch (IOException e) {
                error("Could not save your data: " + e.getMessage());
            }
        }

        private class NavItem extends JPanel {
            private final String name;
            private boolean active;
            private boolean hover;

            NavItem(String name) {
                super(new BorderLayout());
                this.name = name;
                setOpaque(false);
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setAlignmentX(LEFT_ALIGNMENT);
                setMaximumSize(new Dimension(220, 42));
                setPreferredSize(new Dimension(200, 42));
                JLabel label = Theme.label(name, Font.BOLD, 14, Theme.SIDEBAR_TEXT);
                label.setBorder(Theme.padding(0, 18, 0, 0));
                add(label, BorderLayout.CENTER);
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        open(NavItem.this.name);
                    }

                    @Override
                    public void mouseEntered(MouseEvent e) {
                        hover = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        hover = false;
                        repaint();
                    }
                });
            }

            void setActive(boolean value) {
                active = value;
                ((JLabel) getComponent(0)).setForeground(active ? Color.WHITE : Theme.SIDEBAR_TEXT);
                repaint();
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.smooth(g2);
                if (active || hover) {
                    g2.setColor(active ? new Color(0x1E4A4F) : Theme.SIDEBAR_HOVER);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                }
                if (active) {
                    g2.setColor(Theme.ACCENT);
                    g2.fillRoundRect(6, 11, 4, getHeight() - 22, 4, 4);
                }
                g2.dispose();
            }
        }

        private static class Logo extends JComponent {
            Logo() {
                setPreferredSize(new Dimension(32, 32));
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.smooth(g2);
                g2.setColor(Theme.ACCENT);
                g2.fillRoundRect(0, 0, 32, 32, 10, 10);
                g2.setColor(Color.WHITE);
                g2.setStroke(new java.awt.BasicStroke(2.4f, java.awt.BasicStroke.CAP_ROUND,
                        java.awt.BasicStroke.JOIN_ROUND));
                int[] xs = {6, 11, 14, 18, 21, 26};
                int[] ys = {17, 17, 10, 24, 17, 17};
                g2.drawPolyline(xs, ys, xs.length);
                g2.dispose();
            }
        }

        private class Avatar extends JComponent {
            Avatar() {
                setPreferredSize(new Dimension(38, 38));
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.smooth(g2);
                g2.setColor(new Color(0x24575D));
                g2.fillOval(0, 0, 38, 38);
                String name = data.hasProfile() ? data.getUser().getName() : "?";
                String initial = name.substring(0, 1).toUpperCase();
                g2.setColor(Color.WHITE);
                g2.setFont(Theme.font(Font.BOLD, 16));
                java.awt.FontMetrics fm = g2.getFontMetrics();
                g2.drawString(initial, (38 - fm.stringWidth(initial)) / 2, (38 + fm.getAscent() - fm.getDescent()) / 2);
                g2.dispose();
            }
        }
    }

    public static final class Theme {
        public static final Color SIDEBAR = new Color(0x0F2A2E);
        public static final Color SIDEBAR_HOVER = new Color(0x18393E);
        public static final Color SIDEBAR_TEXT = new Color(0xA9C1C0);
        public static final Color BACKGROUND = new Color(0xF3F5F7);
        public static final Color CARD = Color.WHITE;
        public static final Color BORDER = new Color(0xE3E8EC);
        public static final Color TEXT = new Color(0x1C2B33);
        public static final Color MUTED = new Color(0x6B7C85);
        public static final Color ACCENT = new Color(0x14A37F);
        public static final Color ACCENT_DARK = new Color(0x0E8466);
        public static final Color ACCENT_SOFT = new Color(0xE3F5EF);
        public static final Color TRACK = new Color(0xE8EDF0);
        public static final Color WARNING = new Color(0xE2A03F);
        public static final Color DANGER = new Color(0xE05A4F);
        public static final Color BLUE = new Color(0x3B82F6);
        public static final Color PURPLE = new Color(0x8B5CF6);

        private static final String FAMILY = pickFamily();

        private Theme() {
        }

        private static String pickFamily() {
            List<String> installed = Arrays.asList(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
            for (String name : new String[] {"Segoe UI", "SF Pro Text", "Inter", "Roboto", "Noto Sans", "Ubuntu",
                    "Helvetica Neue", "DejaVu Sans"}) {
                if (installed.contains(name)) {
                    return name;
                }
            }
            return Font.SANS_SERIF;
        }

        public static Font font(int style, float size) {
            return new Font(FAMILY, style, Math.round(size));
        }

        public static void install() {
            Font base = font(Font.PLAIN, 14);
            for (String key : new String[] {"Label.font", "Button.font", "TextField.font", "ComboBox.font",
                    "List.font", "TextArea.font", "OptionPane.messageFont", "OptionPane.buttonFont"}) {
                UIManager.put(key, base);
            }
            UIManager.put("Panel.background", BACKGROUND);
            UIManager.put("OptionPane.background", Color.WHITE);
            UIManager.put("ComboBox.selectionBackground", ACCENT_SOFT);
            UIManager.put("ComboBox.selectionForeground", TEXT);
            UIManager.put("List.selectionBackground", ACCENT_SOFT);
            UIManager.put("List.selectionForeground", TEXT);
            UIManager.put("TextField.selectionBackground", ACCENT_SOFT);
            UIManager.put("TextArea.selectionBackground", ACCENT_SOFT);
        }

        public static void smooth(Graphics2D g) {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        }

        public static Color scoreColor(double score) {
            if (score >= 70) {
                return ACCENT;
            }
            return score >= 50 ? WARNING : DANGER;
        }

        public static JLabel label(String text, int style, float size, Color color) {
            JLabel label = new JLabel(text);
            label.setFont(font(style, size));
            label.setForeground(color);
            return label;
        }

        public static JLabel title(String text) {
            return label(text, Font.BOLD, 16, TEXT);
        }

        public static JLabel muted(String text) {
            return label(text, Font.PLAIN, 13, MUTED);
        }

        public static JButton primaryButton(String text) {
            return new FlatButton(text, ACCENT, ACCENT_DARK, Color.WHITE);
        }

        public static JButton secondaryButton(String text) {
            return new FlatButton(text, ACCENT_SOFT, new Color(0xCDEEE3), ACCENT_DARK);
        }

        public static JTextField field(String placeholder) {
            JTextField field = new JTextField() {
                @Override
                protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    paintHint(this, g, placeholder);
                }
            };
            decorate(field);
            return field;
        }

        private static void paintHint(JTextField field, Graphics g, String placeholder) {
            Object custom = field.getClientProperty("placeholder");
            String hint = custom != null ? custom.toString() : placeholder;
            if (field.getDocument().getLength() > 0 || field.isFocusOwner() || hint == null) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            smooth(g2);
            g2.setColor(new Color(0xA3B1B8));
            g2.setFont(field.getFont());
            Insets in = field.getInsets();
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(hint, in.left, (field.getHeight() + fm.getAscent() - fm.getDescent()) / 2);
            g2.dispose();
        }

        private static void decorate(JTextField field) {
            styleInput(field);
            field.setCaretColor(TEXT);
            field.addFocusListener(new java.awt.event.FocusAdapter() {
                @Override
                public void focusGained(java.awt.event.FocusEvent e) {
                    field.setBorder(new RoundBorder(ACCENT, 10, 2));
                }

                @Override
                public void focusLost(java.awt.event.FocusEvent e) {
                    field.setBorder(new RoundBorder(BORDER, 10, 1));
                }
            });
        }

        private static void styleInput(JComponent c) {
            c.setFont(font(Font.PLAIN, 14));
            c.setForeground(TEXT);
            c.setBackground(Color.WHITE);
            c.setBorder(new RoundBorder(BORDER, 10, 1));
            c.setPreferredSize(new Dimension(220, 38));
        }

        public static <T> JComboBox<T> combo(T[] items) {
            JComboBox<T> box = new JComboBox<>(items);
            styleInput(box);
            box.setUI(new FlatComboUI());
            box.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            ListCellRenderer<? super T> base = box.getRenderer();
            box.setRenderer((list, value, index, selected, focus) -> {
                Component c = base.getListCellRendererComponent(list, value, index, selected, focus);
                if (c instanceof JLabel) {
                    ((JLabel) c).setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
                    ((JLabel) c).setText(display(value));
                }
                return c;
            });
            return box;
        }

        public static String display(Object value) {
            if (value == null) {
                return "";
            }
            if (value instanceof Enum) {
                String name = ((Enum<?>) value).name().replace('_', ' ').toLowerCase();
                return Character.toUpperCase(name.charAt(0)) + name.substring(1);
            }
            return value.toString();
        }

        public static JScrollPane scroll(Component view) {
            JScrollPane pane = new JScrollPane(view);
            pane.setBorder(BorderFactory.createEmptyBorder());
            pane.getViewport().setBackground(view.getBackground());
            pane.getVerticalScrollBar().setUI(new ThinScrollBarUI());
            pane.getHorizontalScrollBar().setUI(new ThinScrollBarUI());
            pane.getVerticalScrollBar().setPreferredSize(new Dimension(10, 0));
            pane.getHorizontalScrollBar().setPreferredSize(new Dimension(0, 10));
            pane.getVerticalScrollBar().setUnitIncrement(16);
            return pane;
        }

        public static <T> JList<T> list() {
            JList<T> list = new JList<>();
            list.setFont(font(Font.PLAIN, 14));
            list.setForeground(TEXT);
            list.setBackground(Color.WHITE);
            list.setFixedCellHeight(-1);
            return list;
        }

        public static class RoundBorder extends AbstractBorder {
            private final Color color;
            private final int radius;
            private final int thickness;

            public RoundBorder(Color color, int radius, int thickness) {
                this.color = color;
                this.radius = radius;
                this.thickness = thickness;
            }

            @Override
            public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
                Graphics2D g2 = (Graphics2D) g.create();
                smooth(g2);
                g2.setColor(color);
                g2.setStroke(new BasicStroke(thickness));
                float half = thickness / 2f;
                g2.draw(new java.awt.geom.RoundRectangle2D.Float(x + half, y + half, w - thickness, h - thickness,
                        radius, radius));
                g2.dispose();
            }

            @Override
            public Insets getBorderInsets(Component c) {
                return new Insets(7, 12, 7, 12);
            }

            @Override
            public Insets getBorderInsets(Component c, Insets insets) {
                insets.set(7, 12, 7, 12);
                return insets;
            }
        }

        public static class FlatButton extends JButton {
            private final Color normal;
            private final Color hover;
            private boolean over;

            public FlatButton(String text, Color normal, Color hover, Color foreground) {
                super(text);
                this.normal = normal;
                this.hover = hover;
                setForeground(foreground);
                setFont(font(Font.BOLD, 14));
                setFocusPainted(false);
                setBorderPainted(false);
                setContentAreaFilled(false);
                setOpaque(false);
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setBorder(BorderFactory.createEmptyBorder(9, 18, 9, 18));
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        over = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        over = false;
                        repaint();
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                smooth(g2);
                g2.setColor(getModel().isPressed() || over ? hover : normal);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.dispose();
                super.paintComponent(g);
            }
        }

        private static class FlatComboUI extends BasicComboBoxUI {
            @Override
            protected JButton createArrowButton() {
                JButton arrow = new JButton() {
                    @Override
                    protected void paintComponent(Graphics g) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        smooth(g2);
                        g2.setColor(MUTED);
                        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        int cx = getWidth() / 2 - 4;
                        int cy = getHeight() / 2;
                        g2.drawLine(cx - 4, cy - 2, cx, cy + 2);
                        g2.drawLine(cx, cy + 2, cx + 4, cy - 2);
                        g2.dispose();
                    }
                };
                arrow.setBorder(BorderFactory.createEmptyBorder());
                arrow.setContentAreaFilled(false);
                arrow.setFocusPainted(false);
                arrow.setOpaque(false);
                return arrow;
            }

            @Override
            public void paintCurrentValueBackground(Graphics g, java.awt.Rectangle bounds, boolean hasFocus) {
                g.setColor(comboBox.isEnabled() ? Color.WHITE : BACKGROUND);
                g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
            }

            @SuppressWarnings("unchecked")
            @Override
            public void paintCurrentValue(Graphics g, java.awt.Rectangle bounds, boolean hasFocus) {
                ListCellRenderer<Object> renderer = (ListCellRenderer<Object>) comboBox.getRenderer();
                Component c = renderer.getListCellRendererComponent(listBox, comboBox.getSelectedItem(), -1, false, false);
                c.setFont(comboBox.getFont());
                c.setForeground(comboBox.isEnabled() ? TEXT : new Color(0xA3B1B8));
                c.setBackground(comboBox.isEnabled() ? Color.WHITE : BACKGROUND);
                if (c instanceof JComponent) {
                    ((JComponent) c).setOpaque(false);
                }
                currentValuePane.paintComponent(g, c, comboBox, bounds.x, bounds.y, bounds.width, bounds.height, false);
            }

            @Override
            protected javax.swing.plaf.basic.ComboPopup createPopup() {
                javax.swing.plaf.basic.BasicComboPopup popup = new javax.swing.plaf.basic.BasicComboPopup(comboBox);
                popup.setBorder(BorderFactory.createLineBorder(BORDER));
                return popup;
            }
        }

        private static class ThinScrollBarUI extends BasicScrollBarUI {
            @Override
            protected void configureScrollBarColors() {
                thumbColor = new Color(0xC5CED3);
                trackColor = new Color(0, 0, 0, 0);
            }

            @Override
            protected JButton createDecreaseButton(int orientation) {
                return zeroButton();
            }

            @Override
            protected JButton createIncreaseButton(int orientation) {
                return zeroButton();
            }

            private JButton zeroButton() {
                JButton b = new JButton();
                b.setPreferredSize(new Dimension(0, 0));
                return b;
            }

            @Override
            protected void paintTrack(Graphics g, JComponent c, java.awt.Rectangle r) {
            }

            @Override
            protected void paintThumb(Graphics g, JComponent c, java.awt.Rectangle r) {
                if (r.isEmpty()) {
                    return;
                }
                Graphics2D g2 = (Graphics2D) g.create();
                smooth(g2);
                g2.setColor(isDragging ? new Color(0xA7B4BA) : thumbColor);
                boolean vertical = ((JScrollBar) c).getOrientation() == JScrollBar.VERTICAL;
                if (vertical) {
                    g2.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 8, 8);
                } else {
                    g2.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 8, 8);
                }
                g2.dispose();
            }
        }

        public static Border padding(int top, int left, int bottom, int right) {
            return BorderFactory.createEmptyBorder(top, left, bottom, right);
        }
    }

    public static class Card extends JPanel {
        private static final int RADIUS = 18;
        private static final int SHADOW = 4;

        public Card(LayoutManager layout) {
            super(layout);
            setOpaque(false);
            setBorder(Theme.padding(18 + SHADOW / 2, 20 + SHADOW / 2, 18 + SHADOW, 20 + SHADOW / 2));
        }

        public Card() {
            this(new BorderLayout(0, 12));
        }

        public static Card titled(String title, JComponent content) {
            Card card = new Card();
            JLabel heading = Theme.label(title, Font.BOLD, 16, Theme.TEXT);
            card.add(heading, BorderLayout.NORTH);
            card.add(content, BorderLayout.CENTER);
            return card;
        }

        public static JPanel stack(int gap, JComponent... items) {
            JPanel panel = new JPanel();
            panel.setOpaque(false);
            panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
            for (int i = 0; i < items.length; i++) {
                items[i].setAlignmentX(LEFT_ALIGNMENT);
                panel.add(items[i]);
                if (i < items.length - 1) {
                    panel.add(javax.swing.Box.createVerticalStrut(gap));
                }
            }
            return panel;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.smooth(g2);
            int w = getWidth() - SHADOW;
            int h = getHeight() - SHADOW;
            for (int i = SHADOW; i > 0; i--) {
                g2.setColor(new Color(16, 42, 46, 6 + (SHADOW - i) * 3));
                g2.fillRoundRect(SHADOW / 2, i, w, h, RADIUS + i, RADIUS + i);
            }
            g2.setColor(Theme.CARD);
            g2.fillRoundRect(SHADOW / 2, 0, w, h, RADIUS, RADIUS);
            g2.setColor(Theme.BORDER);
            g2.drawRoundRect(SHADOW / 2, 0, w - 1, h - 1, RADIUS, RADIUS);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public abstract static class Page extends JPanel {
        protected final WellnessApp app;
        private final JLabel subtitle;
        private final JPanel body;

        protected Page(WellnessApp app, String title, String subtitleText) {
            super(new BorderLayout());
            this.app = app;
            setBackground(Theme.BACKGROUND);

            JLabel heading = Theme.label(title, Font.BOLD, 26, Theme.TEXT);
            subtitle = Theme.muted(subtitleText);
            JPanel header = new JPanel();
            header.setOpaque(false);
            header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
            header.add(heading);
            header.add(javax.swing.Box.createVerticalStrut(4));
            header.add(subtitle);
            header.setBorder(Theme.padding(26, 30, 14, 30));
            add(header, BorderLayout.NORTH);

            body = new JPanel();
            body.setOpaque(false);
            body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
            body.setBorder(Theme.padding(4, 26, 26, 26));
            JPanel holder = new WidthTracking();
            holder.setBackground(Theme.BACKGROUND);
            holder.add(body, BorderLayout.NORTH);
            JScrollPane scroll = Theme.scroll(holder);
            add(scroll, BorderLayout.CENTER);
        }

        protected void addSection(JComponent section) {
            section.setAlignmentX(LEFT_ALIGNMENT);
            if (body.getComponentCount() > 0) {
                body.add(javax.swing.Box.createVerticalStrut(14));
            }
            body.add(section);
        }

        protected void setSubtitle(String text) {
            subtitle.setText(text);
        }

        public abstract void refresh();

        private static class WidthTracking extends JPanel implements javax.swing.Scrollable {
            WidthTracking() {
                super(new BorderLayout());
            }

            @Override
            public java.awt.Dimension getPreferredScrollableViewportSize() {
                return getPreferredSize();
            }

            @Override
            public int getScrollableUnitIncrement(java.awt.Rectangle r, int orientation, int direction) {
                return 16;
            }

            @Override
            public int getScrollableBlockIncrement(java.awt.Rectangle r, int orientation, int direction) {
                return r.height - 32;
            }

            @Override
            public boolean getScrollableTracksViewportWidth() {
                return true;
            }

            @Override
            public boolean getScrollableTracksViewportHeight() {
                return false;
            }
        }
    }

    public static class Form extends JPanel {
        private final int columns;
        private int count;

        public Form(int columns) {
            super(new GridBagLayout());
            this.columns = columns;
            setOpaque(false);
        }

        public Form field(String label, JComponent input) {
            return field(label, input, 1);
        }

        public Form field(String label, JComponent input, int span) {
            int col = count % columns;
            int row = count / columns;
            JLabel text = Theme.label(label, Font.BOLD, 12, Theme.MUTED);
            GridBagConstraints c = new GridBagConstraints();
            c.gridx = col;
            c.gridy = row * 2;
            c.gridwidth = span;
            c.anchor = GridBagConstraints.WEST;
            c.fill = GridBagConstraints.HORIZONTAL;
            c.weightx = 1;
            c.insets = new Insets(0, col == 0 ? 0 : 14, 5, 0);
            add(text, c);
            c.gridy = row * 2 + 1;
            c.insets = new Insets(0, col == 0 ? 0 : 14, 12, 0);
            add(input, c);
            count += span;
            return this;
        }

        public static double number(JTextField field, String name, double min, double max) {
            try {
                double value = Double.parseDouble(field.getText().trim());
                if (value < min || value > max) {
                    throw new IllegalArgumentException(name + " must be between " + clean(min) + " and " + clean(max) + ".");
                }
                return value;
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(name + " must be a number.");
            }
        }

        public static int whole(JTextField field, String name, int min, int max) {
            try {
                int value = Integer.parseInt(field.getText().trim());
                if (value < min || value > max) {
                    throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ".");
                }
                return value;
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(name + " must be a whole number.");
            }
        }

        public static LocalDate date(JTextField field) {
            String text = field.getText().trim();
            if (text.isEmpty()) {
                return LocalDate.now();
            }
            try {
                LocalDate date = LocalDate.parse(text);
                if (date.isAfter(LocalDate.now())) {
                    throw new IllegalArgumentException("The date cannot be in the future.");
                }
                return date;
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("Write the date as yyyy-mm-dd, for example " + LocalDate.now() + ".");
            }
        }

        private static String clean(double value) {
            return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
        }
    }

    public static class Hero extends JPanel {
        public Hero() {
            super(new GridBagLayout());
            setPreferredSize(new Dimension(380, 0));
            JPanel text = Card.stack(10,
                    Theme.label("WellnessHub", Font.BOLD, 34, Color.WHITE),
                    Theme.label("Track your activity, food, water,", Font.PLAIN, 16, new Color(0xCFE8E1)),
                    Theme.label("sleep and mood in one place.", Font.PLAIN, 16, new Color(0xCFE8E1)));
            add(text);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.smooth(g2);
            g2.setPaint(new GradientPaint(0, 0, Theme.SIDEBAR, getWidth(), getHeight(), new Color(0x13715E)));
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.setColor(new Color(255, 255, 255, 18));
            g2.fillOval(-120, getHeight() - 260, 340, 340);
            g2.fillOval(getWidth() - 160, -90, 260, 260);
            g2.dispose();
        }
    }

    public static class ScoreRing extends JComponent {
        private final int size;
        private final float stroke;
        private double percent;
        private Color color = Theme.ACCENT;
        private String centerText = "";
        private String caption = "";

        public ScoreRing(int size, float stroke) {
            this.size = size;
            this.stroke = stroke;
            setPreferredSize(new Dimension(size, size));
            setMinimumSize(new Dimension(size, size));
            setMaximumSize(new Dimension(size, size));
        }

        public void setValue(double percent, Color color, String centerText, String caption) {
            this.percent = Math.max(0, Math.min(100, percent));
            this.color = color;
            this.centerText = centerText;
            this.caption = caption;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.smooth(g2);
            float pad = stroke / 2 + 1;
            float d = Math.min(getWidth(), getHeight()) - 2 * pad;
            float x = (getWidth() - d) / 2;
            float y = (getHeight() - d) / 2;

            g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(Theme.TRACK);
            g2.draw(new Arc2D.Float(x, y, d, d, 0, 360, Arc2D.OPEN));
            if (percent > 0) {
                g2.setColor(color);
                g2.draw(new Arc2D.Float(x, y, d, d, 90, (float) (-360 * percent / 100), Arc2D.OPEN));
            }

            g2.setColor(Theme.TEXT);
            g2.setFont(Theme.font(Font.BOLD, size * 0.24f));
            FontMetrics big = g2.getFontMetrics();
            int textY = getHeight() / 2 + (caption.isEmpty() ? big.getAscent() / 3 : 0);
            g2.drawString(centerText, (getWidth() - big.stringWidth(centerText)) / 2, textY);
            if (!caption.isEmpty()) {
                g2.setFont(Theme.font(Font.PLAIN, Math.max(11, size * 0.085f)));
                g2.setColor(Theme.MUTED);
                FontMetrics small = g2.getFontMetrics();
                g2.drawString(caption, (getWidth() - small.stringWidth(caption)) / 2, textY + small.getHeight() + 2);
            }
            g2.dispose();
        }
    }

    public static class ProgressLine extends JComponent {
        private double percent;
        private Color color = Theme.ACCENT;

        public ProgressLine() {
            setPreferredSize(new Dimension(200, 10));
            setMinimumSize(new Dimension(60, 10));
        }

        public void setValue(double percent, Color color) {
            this.percent = Math.max(0, Math.min(100, percent));
            this.color = color;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.smooth(g2);
            int h = Math.min(getHeight(), 10);
            int y = (getHeight() - h) / 2;
            g2.setColor(Theme.TRACK);
            g2.fillRoundRect(0, y, getWidth(), h, h, h);
            int filled = (int) Math.round(getWidth() * percent / 100);
            if (filled > 0) {
                g2.setColor(color);
                g2.fillRoundRect(0, y, Math.max(filled, h), h, h, h);
            }
            g2.dispose();
        }
    }

    public static class RowRenderer<T> extends JPanel implements ListCellRenderer<T> {
        private final Function<T, String[]> texts;
        private final Function<T, Color> dotColor;
        private final JLabel title = Theme.label("", Font.BOLD, 14, Theme.TEXT);
        private final JLabel detail = Theme.muted("");
        private final JLabel right = Theme.label("", Font.BOLD, 14, Theme.TEXT);
        private Color dot;
        private boolean selected;

        public RowRenderer(Function<T, String[]> texts, Function<T, Color> dotColor) {
            super(new BorderLayout(12, 2));
            this.texts = texts;
            this.dotColor = dotColor;
            JPanel middle = new JPanel(new BorderLayout(0, 2));
            middle.setOpaque(false);
            middle.add(title, BorderLayout.NORTH);
            middle.add(detail, BorderLayout.CENTER);
            add(middle, BorderLayout.CENTER);
            add(right, BorderLayout.EAST);
            setBorder(Theme.padding(10, 34, 10, 14));
            setOpaque(false);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends T> list, T value, int index,
                                                      boolean isSelected, boolean focus) {
            String[] t = texts.apply(value);
            title.setText(t[0]);
            detail.setText(t.length > 1 ? t[1] : "");
            right.setText(t.length > 2 ? t[2] : "");
            dot = dotColor == null ? null : dotColor.apply(value);
            selected = isSelected;
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.smooth(g2);
            if (selected) {
                g2.setColor(Theme.ACCENT_SOFT);
                g2.fillRoundRect(0, 2, getWidth(), getHeight() - 4, 12, 12);
            }
            g2.setColor(Theme.BORDER);
            g2.drawLine(12, getHeight() - 1, getWidth() - 12, getHeight() - 1);
            if (dot != null) {
                g2.setColor(dot);
                g2.fillOval(14, getHeight() / 2 - 5, 10, 10);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static class Toast extends JComponent {
        private final JLayeredPane layer;
        private final Timer hideTimer;
        private String message = "";
        private Color color = Theme.ACCENT;

        public Toast(JLayeredPane layer) {
            this.layer = layer;
            setVisible(false);
            layer.add(this, JLayeredPane.POPUP_LAYER);
            hideTimer = new Timer(2800, e -> setVisible(false));
            hideTimer.setRepeats(false);
        }

        public void show(String text, boolean error) {
            message = text;
            color = error ? Theme.DANGER : Theme.TEXT;
            FontMetrics fm = getFontMetrics(Theme.font(Font.BOLD, 14));
            int width = Math.min(fm.stringWidth(message) + 56, layer.getWidth() - 40);
            int height = 46;
            setBounds(layer.getWidth() - width - 24, layer.getHeight() - height - 24, width, height);
            setPreferredSize(new Dimension(width, height));
            setVisible(true);
            repaint();
            hideTimer.restart();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.smooth(g2);
            g2.setColor(color);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
            g2.setColor(color == Theme.DANGER ? Color.WHITE : Theme.ACCENT);
            g2.fillOval(16, getHeight() / 2 - 5, 10, 10);
            g2.setColor(Color.WHITE);
            g2.setFont(Theme.font(Font.BOLD, 14));
            FontMetrics fm = g2.getFontMetrics();
            String text = message;
            while (fm.stringWidth(text) > getWidth() - 50 && text.length() > 4) {
                text = text.substring(0, text.length() - 4) + "...";
            }
            g2.drawString(text, 36, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
            g2.dispose();
        }
    }

    public static class ProfilePage extends JPanel {
        private final JTextField name = Theme.field("Your name");
        private final JTextField age = Theme.field("e.g. 21");
        private final JComboBox<Gender> gender = Theme.combo(Gender.values());
        private final JComboBox<UnitSystem> units = Theme.combo(UnitSystem.values());
        private final JTextField weight = Theme.field("kg");
        private final JTextField height = Theme.field("cm");
        private final JTextField goal = Theme.field("e.g. Stay healthy");

        public ProfilePage(WellnessApp app) {
            super(new BorderLayout());
            add(new Hero(), BorderLayout.WEST);

            units.setRenderer(new javax.swing.DefaultListCellRenderer() {
                @Override
                public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value,
                        int index, boolean selected, boolean focus) {
                    JLabel c = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focus);
                    c.setBorder(Theme.padding(6, 10, 6, 10));
                    c.setText(value == UnitSystem.METRIC ? "Metric (kg, cm)" : "Imperial (lb, in)");
                    return c;
                }
            });
            units.addActionListener(e -> {
                UnitSystem u = (UnitSystem) units.getSelectedItem();
                weight.setText("");
                height.setText("");
                putPlaceholder(weight, u.getWeightUnit());
                putPlaceholder(height, u.getHeightUnit());
                weight.repaint();
                height.repaint();
            });

            Form form = new Form(2)
                    .field("NAME", name)
                    .field("AGE", age)
                    .field("GENDER", gender)
                    .field("UNITS", units)
                    .field("WEIGHT", weight)
                    .field("HEIGHT", height)
                    .field("YOUR GOAL", goal, 2);

            JButton create = Theme.primaryButton("Continue");
            create.addActionListener(e -> {
                try {
                    if (name.getText().isBlank()) {
                        throw new IllegalArgumentException("Please enter your name.");
                    }
                    String goalText = goal.getText().isBlank() ? "Stay healthy" : goal.getText().trim();
                    User user = new User(name.getText().trim(), Form.whole(age, "Age", 1, 120),
                            (Gender) gender.getSelectedItem(), (UnitSystem) units.getSelectedItem(),
                            Form.number(weight, "Weight", 1, 1000), Form.number(height, "Height", 1, 300), goalText);
                    app.enter(user);
                } catch (IllegalArgumentException ex) {
                    app.error(ex.getMessage());
                }
            });

            JPanel buttonRow = new JPanel(new BorderLayout());
            buttonRow.setOpaque(false);
            buttonRow.add(create, BorderLayout.WEST);

            Card card = new Card(new BorderLayout(0, 16));
            JPanel head = Card.stack(6,
                    Theme.label("Tell us about you", Font.BOLD, 24, Theme.TEXT),
                    Theme.muted("Enter your details to start. Your saved history is matched by your name."));
            card.add(head, BorderLayout.NORTH);
            card.add(form, BorderLayout.CENTER);
            card.add(buttonRow, BorderLayout.SOUTH);
            card.setPreferredSize(new java.awt.Dimension(540, 540));

            JPanel right = new JPanel(new GridBagLayout());
            right.setBackground(Theme.BACKGROUND);
            right.add(card);
            add(right, BorderLayout.CENTER);
            useAsDefaultButton(create);
        }

        private void useAsDefaultButton(JButton button) {
            addHierarchyListener(e -> {
                if (getRootPane() != null) {
                    getRootPane().setDefaultButton(button);
                }
            });
        }

        private static void putPlaceholder(JTextField field, String text) {
            field.putClientProperty("placeholder", text);
        }
    }

    public static class DashboardPage extends Page {
        private final DataManager data = DataManager.getInstance();
        private final ScoreRing todayRing = new ScoreRing(116, 11);
        private final ScoreRing weekRing = new ScoreRing(116, 11);
        private final JLabel todayRating = Theme.label("", Font.BOLD, 15, Theme.TEXT);
        private final JLabel weekRating = Theme.label("", Font.BOLD, 15, Theme.TEXT);
        private final JLabel bmiValue = Theme.label("", Font.BOLD, 30, Theme.TEXT);
        private final Chip bmiChip = new Chip();
        private final JLabel profileLine = Theme.muted("");
        private final JLabel goalLine = Theme.muted("");
        private final JLabel[] stats = new JLabel[4];
        private final JPanel goalRows = new JPanel(new GridBagLayout());
        private final JPanel reminderRows = new JPanel();

        public DashboardPage(WellnessApp app) {
            super(app, "Dashboard", "");

            JPanel top = new JPanel(new GridLayout(1, 3, 14, 0));
            top.setOpaque(false);
            top.add(scoreCard("Today's score", todayRing, todayRating, "Sleep, mood, food and water today"));
            top.add(scoreCard("This week", weekRing, weekRating, "Sleep and mood this week, plus your goals"));
            top.add(profileCard());
            top.setPreferredSize(new Dimension(0, 230));
            addSection(top);

            JPanel statRow = new JPanel(new GridLayout(1, 4, 14, 0));
            statRow.setOpaque(false);
            String[] names = {"Active this week", "Burned this week", "Eaten today", "Water today"};
            Color[] colors = {Theme.ACCENT, Theme.WARNING, Theme.PURPLE, Theme.BLUE};
            for (int i = 0; i < 4; i++) {
                stats[i] = Theme.label("", Font.BOLD, 22, Theme.TEXT);
                statRow.add(statCard(names[i], stats[i], colors[i]));
            }
            addSection(statRow);

            goalRows.setOpaque(false);
            reminderRows.setOpaque(false);
            reminderRows.setLayout(new javax.swing.BoxLayout(reminderRows, javax.swing.BoxLayout.Y_AXIS));
            JPanel bottom = new JPanel(new GridBagLayout());
            bottom.setOpaque(false);
            GridBagConstraints c = new GridBagConstraints();
            c.fill = GridBagConstraints.BOTH;
            c.weighty = 1;
            c.weightx = 0.62;
            bottom.add(Card.titled("Goals", goalRows), c);
            c.weightx = 0.38;
            c.insets = new Insets(0, 14, 0, 0);
            bottom.add(Card.titled("Reminders", reminderRows), c);
            addSection(bottom);
        }

        private Card scoreCard(String title, ScoreRing ring, JLabel rating, String hint) {
            Card card = new Card(new BorderLayout(16, 0));
            JLabel hintLabel = Theme.muted("<html>" + hint + "</html>");
            JPanel text = Card.stack(8, Theme.title(title), rating, hintLabel);
            JPanel wrap = new JPanel(new GridBagLayout());
            wrap.setOpaque(false);
            wrap.add(text);
            card.add(ring, BorderLayout.WEST);
            card.add(wrap, BorderLayout.CENTER);
            return card;
        }

        private Card profileCard() {
            Card card = new Card(new BorderLayout(0, 10));
            JPanel bmiRow = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
            bmiRow.setOpaque(false);
            bmiRow.add(bmiValue);
            bmiRow.add(javax.swing.Box.createHorizontalStrut(10));
            bmiRow.add(bmiChip);
            card.add(Theme.title("Body mass index"), BorderLayout.NORTH);
            card.add(Card.stack(8, bmiRow, profileLine, goalLine), BorderLayout.CENTER);
            return card;
        }

        private Card statCard(String name, JLabel value, Color color) {
            Card card = new Card(new BorderLayout(12, 0));
            card.add(new Dot(color), BorderLayout.WEST);
            card.add(Card.stack(2, Theme.muted(name), value), BorderLayout.CENTER);
            return card;
        }

        @Override
        public void refresh() {
            User user = data.getUser();
            int hour = LocalTime.now().getHour();
            String greeting = hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
            setSubtitle(greeting + ", " + user.getName() + "  ·  "
                    + LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")));

            double today = data.getDailyScore();
            double week = data.getWeeklyScore();
            todayRing.setValue(today, Theme.scoreColor(today), String.format("%.0f", today), "out of 100");
            weekRing.setValue(week, Theme.scoreColor(week), String.format("%.0f", week), "out of 100");
            todayRating.setText(capital(WellnessReport.rating(today)));
            todayRating.setForeground(Theme.scoreColor(today));
            weekRating.setText(capital(WellnessReport.rating(week)));
            weekRating.setForeground(Theme.scoreColor(week));

            bmiValue.setText(String.format("%.1f", user.getBMI()));
            bmiChip.set(Theme.display(user.getBMICategory()), bmiColor(user.getBMICategory().name()));
            profileLine.setText(String.format("%s, %d  ·  %.1f %s  ·  %.1f %s", user.getName(), user.getAge(),
                    user.getWeight(), user.getUnits().getWeightUnit(), user.getHeight(), user.getUnits().getHeightUnit()));
            goalLine.setText("Goal: " + user.getGoal());

            stats[0].setText(data.getActivityTracker().getMinutesThisWeek() + " min");
            stats[1].setText(String.format("%.0f kcal", data.getCaloriesBurnedThisWeek()));
            stats[2].setText(String.format("%.0f kcal", data.getNutritionLog().getTotalCalories()));
            stats[3].setText(data.getWaterIntake().getGlasses() + " / " + data.getWaterIntake().getTargetGlasses());

            fillGoals();
            fillReminders();
            revalidate();
            repaint();
        }

        private void fillGoals() {
            goalRows.removeAll();
            int row = 0;
            for (Goal goal : data.getGoals()) {
                GridBagConstraints c = new GridBagConstraints();
                c.gridy = row++;
                c.anchor = GridBagConstraints.WEST;
                c.insets = new Insets(8, 0, 8, 12);

                JPanel name = Card.stack(3, Theme.label(goal.getType().getDisplayName(), Font.BOLD, 14, Theme.TEXT),
                        Theme.muted(String.format("%.1f of %.1f %s%s", goal.getCurrent(), goal.getTarget(),
                                goal.getType().getUnit(), goal.isAchieved() ? "  ·  achieved!" : "")));
                name.setPreferredSize(new Dimension(200, 42));
                name.setMinimumSize(new Dimension(170, 42));
                c.gridx = 0;
                goalRows.add(name, c);

                ProgressLine bar = new ProgressLine();
                bar.setValue(goal.getProgressPercent(), goal.isAchieved() ? Theme.ACCENT : Theme.BLUE);
                c.gridx = 1;
                c.weightx = 1;
                c.fill = GridBagConstraints.HORIZONTAL;
                goalRows.add(bar, c);

                JLabel percent = Theme.label(String.format("%.0f%%", goal.getProgressPercent()), Font.BOLD, 14, Theme.TEXT);
                percent.setPreferredSize(new Dimension(46, 20));
                percent.setMinimumSize(new Dimension(46, 20));
                c.gridx = 2;
                c.weightx = 0;
                c.fill = GridBagConstraints.NONE;
                goalRows.add(percent, c);

                JTextField target = Theme.field("target");
                target.setPreferredSize(new Dimension(84, 36));
                target.setMinimumSize(new Dimension(84, 36));
                c.gridx = 3;
                goalRows.add(target, c);

                JButton set = Theme.secondaryButton("Set");
                set.addActionListener(e -> {
                    try {
                        data.setGoalTarget(goal.getType(), Form.number(target, "Target", 1, 100000));
                        app.changed(goal.getType().getDisplayName() + " target updated");
                    } catch (IllegalArgumentException ex) {
                        app.error(ex.getMessage());
                    }
                });
                c.gridx = 4;
                c.insets = new Insets(8, 0, 8, 0);
                goalRows.add(set, c);
            }
        }

        private void fillReminders() {
            reminderRows.removeAll();
            List<String> messages = data.getReminderMessages();
            if (messages.isEmpty()) {
                reminderRows.add(Theme.muted("Nothing to fix today - keep it up!"));
            }
            for (String message : messages) {
                JPanel row = new JPanel(new BorderLayout(10, 0));
                row.setOpaque(false);
                row.add(new Dot(Theme.WARNING), BorderLayout.WEST);
                JLabel text = Theme.label("<html>" + message + "</html>", Font.PLAIN, 14, Theme.TEXT);
                text.setVerticalAlignment(JLabel.TOP);
                row.add(text, BorderLayout.CENTER);
                row.setBorder(Theme.padding(6, 0, 6, 0));
                row.setAlignmentX(LEFT_ALIGNMENT);
                reminderRows.add(row);
            }
        }

        private static Color bmiColor(String category) {
            switch (category) {
                case "NORMAL":
                    return Theme.ACCENT;
                case "OVERWEIGHT":
                    return Theme.WARNING;
                default:
                    return Theme.DANGER;
            }
        }

        private static String capital(String text) {
            return Character.toUpperCase(text.charAt(0)) + text.substring(1);
        }

        private static class Dot extends JComponent {
            private final Color color;

            Dot(Color color) {
                this.color = color;
                setPreferredSize(new Dimension(12, 12));
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.smooth(g2);
                g2.setColor(color);
                g2.fillOval(0, 4, 12, 12);
                g2.dispose();
            }
        }

        static class Chip extends JLabel {
            private Color color = Theme.ACCENT;

            Chip() {
                setFont(Theme.font(Font.BOLD, 12));
                setBorder(Theme.padding(4, 10, 4, 10));
            }

            void set(String text, Color color) {
                this.color = color;
                setText(text);
                setForeground(color.darker());
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.smooth(g2);
                g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 38));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        }
    }

    public static class ActivityPage extends Page {
        private static final String[] TYPES = {"Running", "Walking", "Cycling", "Swimming", "Strength Training"};

        private final DataManager data = DataManager.getInstance();
        private final JComboBox<String> type = Theme.combo(TYPES);
        private final JTextField minutes = Theme.field("e.g. 30");
        private final JTextField date = Theme.field("yyyy-mm-dd");
        private final JTextField distance = Theme.field("e.g. 5");
        private final JComboBox<ActivityIntensity> intensity = Theme.combo(ActivityIntensity.values());
        private final ScoreRing weekRing = new ScoreRing(150, 13);
        private final JLabel weekText = Theme.label("", Font.BOLD, 15, Theme.TEXT);
        private final JLabel kcalText = Theme.muted("");
        private final JList<Activity> list = Theme.list();

        public ActivityPage(WellnessApp app) {
            super(app, "Activity", "Log your workouts and see how close you are to this week's goal.");
            date.setText(LocalDate.now().toString());
            intensity.setSelectedItem(ActivityIntensity.MODERATE);
            type.addActionListener(e -> updateFields());
            updateFields();

            Form form = new Form(2)
                    .field("ACTIVITY", type)
                    .field("DATE", date)
                    .field("DURATION (MINUTES)", minutes)
                    .field("DISTANCE (KM)", distance)
                    .field("INTENSITY", intensity);
            JButton add = Theme.primaryButton("Add activity");
            add.addActionListener(e -> addActivity());
            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            buttons.setOpaque(false);
            buttons.add(add);
            Card formCard = new Card(new BorderLayout(0, 14));
            formCard.add(Theme.title("Log an activity"), BorderLayout.NORTH);
            formCard.add(form, BorderLayout.CENTER);
            formCard.add(buttons, BorderLayout.SOUTH);

            Card weekCard = new Card(new BorderLayout(0, 14));
            weekCard.add(Theme.title("This week"), BorderLayout.NORTH);
            JPanel ringWrap = new JPanel(new GridBagLayout());
            ringWrap.setOpaque(false);
            ringWrap.add(weekRing);
            weekCard.add(ringWrap, BorderLayout.CENTER);
            weekCard.add(Card.stack(4, weekText, kcalText), BorderLayout.SOUTH);

            JPanel top = new JPanel(new GridBagLayout());
            top.setOpaque(false);
            GridBagConstraints c = new GridBagConstraints();
            c.fill = GridBagConstraints.BOTH;
            c.weighty = 1;
            c.weightx = 0.65;
            top.add(formCard, c);
            c.weightx = 0.35;
            c.insets = new Insets(0, 14, 0, 0);
            top.add(weekCard, c);
            addSection(top);

            list.setCellRenderer(new RowRenderer<>(this::describe, this::colorOf));
            JButton remove = Theme.secondaryButton("Remove selected");
            remove.addActionListener(e -> {
                Activity selected = list.getSelectedValue();
                if (selected == null) {
                    app.error("Select an activity in the list first.");
                    return;
                }
                data.getActivityTracker().removeActivity(selected.getActivityId());
                app.changed(selected.getName() + " removed");
            });
            JPanel listHead = new JPanel(new BorderLayout());
            listHead.setOpaque(false);
            listHead.add(Theme.title("All activities"), BorderLayout.WEST);
            listHead.add(remove, BorderLayout.EAST);
            Card listCard = new Card(new BorderLayout(0, 10));
            listCard.add(listHead, BorderLayout.NORTH);
            listCard.add(list, BorderLayout.CENTER);
            addSection(listCard);
        }

        private void updateFields() {
            boolean byDistance = type.getSelectedIndex() <= 2;
            distance.setEnabled(byDistance);
            distance.setBackground(byDistance ? Color.WHITE : Theme.BACKGROUND);
            intensity.setEnabled(!byDistance);
            intensity.setBackground(byDistance ? Theme.BACKGROUND : Color.WHITE);
        }

        private void addActivity() {
            try {
                int mins = Form.whole(minutes, "Duration", 1, 1440);
                LocalDate day = Form.date(date);
                Activity activity;
                switch (type.getSelectedIndex()) {
                    case 0:
                        activity = new Running(mins, Form.number(distance, "Distance", 0.01, 1000), day);
                        break;
                    case 1:
                        activity = new Walking(mins, Form.number(distance, "Distance", 0.01, 1000), day);
                        break;
                    case 2:
                        activity = new Cycling(mins, Form.number(distance, "Distance", 0.01, 1000), day);
                        break;
                    case 3:
                        activity = new Swimming(mins, (ActivityIntensity) intensity.getSelectedItem(), day);
                        break;
                    default:
                        activity = new StrengthTraining(mins, (ActivityIntensity) intensity.getSelectedItem(), day);
                        break;
                }
                data.addActivity(activity);
                minutes.setText("");
                distance.setText("");
                date.setText(LocalDate.now().toString());
                app.changed(String.format("%s added - %.0f kcal burned", activity.getName(),
                        activity.calculateCalories(data.getUser())));
            } catch (IllegalArgumentException e) {
                app.error(e.getMessage());
            }
        }

        private String[] describe(Activity a) {
            String extra;
            if (a instanceof DistanceActivity) {
                DistanceActivity d = (DistanceActivity) a;
                extra = String.format("%.2f km  ·  %.1f km/h", d.getDistanceKm(), d.getAverageSpeedKmh());
            } else if (a instanceof Swimming) {
                extra = Theme.display(((Swimming) a).getIntensity()) + " intensity";
            } else {
                extra = Theme.display(((StrengthTraining) a).getIntensity()) + " intensity";
            }
            return new String[] {a.getName(),
                    a.getDate() + "  ·  " + a.getDurationMinutes() + " min  ·  " + extra,
                    String.format("%.0f kcal", a.calculateCalories(data.getUser()))};
        }

        private Color colorOf(Activity a) {
            switch (a.getName()) {
                case "Running":
                    return Theme.DANGER;
                case "Walking":
                    return Theme.ACCENT;
                case "Cycling":
                    return Theme.WARNING;
                case "Swimming":
                    return Theme.BLUE;
                default:
                    return Theme.PURPLE;
            }
        }

        @Override
        public void refresh() {
            ActivityTracker tracker = data.getActivityTracker();
            List<Activity> all = tracker.getAllActivities();
            all.sort((a, b) -> b.getDate().compareTo(a.getDate()));
            list.setListData(all.toArray(new Activity[0]));
            list.setVisibleRowCount(Math.max(3, all.size()));

            int done = tracker.getMinutesThisWeek();
            int goal = tracker.getWeeklyGoalMinutes();
            double percent = 100.0 * done / goal;
            weekRing.setValue(percent, percent >= 100 ? Theme.ACCENT : Theme.BLUE, done + "", "of " + goal + " min");
            weekText.setText(done >= goal ? "Weekly goal reached!" : (goal - done) + " min left this week");
            kcalText.setText(String.format("%.0f kcal burned in the last 7 days", data.getCaloriesBurnedThisWeek()));
            if (all.isEmpty()) {
                list.setListData(new Activity[0]);
            }
            list.setPreferredSize(null);
            list.setMinimumSize(new Dimension(0, 60));
        }
    }

    public static class FoodPage extends Page {
        private final DataManager data = DataManager.getInstance();
        private final JComboBox<MealType> mealType = Theme.combo(MealType.values());
        private final JTextField food = Theme.field("e.g. Eggs");
        private final JTextField calories = Theme.field("kcal");
        private final JTextField protein = Theme.field("grams (optional)");
        private final DefaultListModel<FoodItem> draft = new DefaultListModel<>();
        private final JList<FoodItem> draftList = Theme.list();
        private final JLabel draftTotal = Theme.muted("No foods added yet");
        private final ScoreRing waterRing = new ScoreRing(150, 13);
        private final JLabel waterText = Theme.label("", Font.BOLD, 15, Theme.TEXT);
        private final ScoreRing kcalRing = new ScoreRing(110, 10);
        private final JLabel kcalText = Theme.label("", Font.BOLD, 15, Theme.TEXT);
        private final JLabel proteinText = Theme.muted("");
        private final JLabel warnings = Theme.label("", Font.BOLD, 13, Theme.DANGER);
        private final JList<Meal> meals = Theme.list();

        public FoodPage(WellnessApp app) {
            super(app, "Food & Water", "Build a meal food by food, then save it. Tap a button for each glass of water.");

            draftList.setModel(draft);
            draftList.setCellRenderer(new RowRenderer<>(f -> new String[] {f.getName(),
                    String.format("%.0f g protein", f.getProteinGrams()), String.format("%.0f kcal", f.getCalories())},
                    f -> Theme.PURPLE));
            draftList.setVisibleRowCount(3);

            Form form = new Form(2)
                    .field("MEAL", mealType)
                    .field("FOOD", food)
                    .field("CALORIES", calories)
                    .field("PROTEIN", protein);
            JButton addFood = Theme.secondaryButton("+ Add food");
            addFood.addActionListener(e -> addFood());
            JButton saveMeal = Theme.primaryButton("Save meal");
            saveMeal.addActionListener(e -> saveMeal());
            JButton clear = Theme.secondaryButton("Clear");
            clear.addActionListener(e -> {
                draft.clear();
                updateDraftTotal();
            });
            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            buttons.setOpaque(false);
            buttons.add(addFood);
            buttons.add(saveMeal);
            buttons.add(clear);

            Card mealCard = new Card(new BorderLayout(0, 12));
            mealCard.add(Theme.title("Add a meal"), BorderLayout.NORTH);
            JPanel center = new JPanel(new BorderLayout(0, 10));
            center.setOpaque(false);
            center.add(form, BorderLayout.NORTH);
            center.add(buttons, BorderLayout.CENTER);
            mealCard.add(center, BorderLayout.CENTER);
            mealCard.add(Card.stack(6, draftTotal, draftList), BorderLayout.SOUTH);

            JButton one = Theme.primaryButton("+1 glass");
            one.addActionListener(e -> addWater(1));
            JButton two = Theme.secondaryButton("+2");
            two.addActionListener(e -> addWater(2));
            JPanel waterButtons = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
            waterButtons.setOpaque(false);
            waterButtons.add(one);
            waterButtons.add(two);
            Card waterCard = new Card(new BorderLayout(0, 12));
            waterCard.add(Theme.title("Water today"), BorderLayout.NORTH);
            JPanel ringWrap = new JPanel(new GridBagLayout());
            ringWrap.setOpaque(false);
            ringWrap.add(ringWithText(waterRing, waterText));
            waterCard.add(ringWrap, BorderLayout.CENTER);
            waterCard.add(waterButtons, BorderLayout.SOUTH);

            JPanel top = new JPanel(new GridBagLayout());
            top.setOpaque(false);
            GridBagConstraints c = new GridBagConstraints();
            c.fill = GridBagConstraints.BOTH;
            c.weighty = 1;
            c.weightx = 0.65;
            top.add(mealCard, c);
            c.weightx = 0.35;
            c.insets = new Insets(0, 14, 0, 0);
            top.add(waterCard, c);
            addSection(top);

            meals.setCellRenderer(new RowRenderer<>(m -> new String[] {m.getType().getDisplayName(),
                    m.getItems().stream().map(FoodItem::getName).collect(Collectors.joining(", ")),
                    String.format("%.0f kcal", m.getTotalCalories())}, m -> mealColor(m.getType())));
            JPanel summary = new JPanel(new BorderLayout(18, 0));
            summary.setOpaque(false);
            summary.add(kcalRing, BorderLayout.WEST);
            summary.add(Card.stack(6, kcalText, proteinText, warnings), BorderLayout.CENTER);
            Card todayCard = new Card(new BorderLayout(0, 12));
            todayCard.add(Theme.title("Today's food"), BorderLayout.NORTH);
            todayCard.add(summary, BorderLayout.CENTER);
            todayCard.add(meals, BorderLayout.SOUTH);
            addSection(todayCard);
        }

        private JPanel ringWithText(ScoreRing ring, JLabel text) {
            JPanel panel = new JPanel(new BorderLayout(0, 10));
            panel.setOpaque(false);
            panel.add(ring, BorderLayout.CENTER);
            text.setHorizontalAlignment(JLabel.CENTER);
            panel.add(text, BorderLayout.SOUTH);
            return panel;
        }

        private void addFood() {
            try {
                String name = food.getText().trim();
                if (name.isEmpty()) {
                    throw new IllegalArgumentException("Please enter the food name.");
                }
                double kcal = Form.number(calories, "Calories", 0, 10000);
                double grams = protein.getText().isBlank() ? 0 : Form.number(protein, "Protein", 0, 1000);
                draft.addElement(new FoodItem(name, kcal, grams));
                food.setText("");
                calories.setText("");
                protein.setText("");
                food.requestFocusInWindow();
                updateDraftTotal();
            } catch (IllegalArgumentException e) {
                app.error(e.getMessage());
            }
        }

        private void updateDraftTotal() {
            double total = 0;
            for (int i = 0; i < draft.size(); i++) {
                total += draft.get(i).getCalories();
            }
            draftTotal.setText(draft.isEmpty() ? "No foods added yet"
                    : String.format("In this meal: %d food(s), %.0f kcal", draft.size(), total));
            revalidate();
        }

        private void saveMeal() {
            if (draft.isEmpty()) {
                app.error("Add at least one food to the meal first.");
                return;
            }
            MealType type = (MealType) mealType.getSelectedItem();
            Meal meal = new Meal(type);
            for (int i = 0; i < draft.size(); i++) {
                meal.addItem(draft.get(i));
            }
            data.addMeal(meal);
            draft.clear();
            updateDraftTotal();
            app.changed(String.format("%s saved - %.0f kcal", type.getDisplayName(), meal.getTotalCalories()));
        }

        private void addWater(int glasses) {
            data.addWater(glasses);
            WaterIntake water = data.getWaterIntake();
            app.changed(water.getRemainingGlasses() == 0 ? "Water goal reached, well done!"
                    : glasses + (glasses == 1 ? " glass" : " glasses") + " added");
        }

        private static Color mealColor(MealType type) {
            switch (type) {
                case BREAKFAST:
                    return Theme.WARNING;
                case LUNCH:
                    return Theme.ACCENT;
                case DINNER:
                    return Theme.BLUE;
                default:
                    return Theme.PURPLE;
            }
        }

        @Override
        public void refresh() {
            WaterIntake water = data.getWaterIntake();
            waterRing.setValue(water.getScore(), water.getRemainingGlasses() == 0 ? Theme.ACCENT : Theme.BLUE,
                    water.getGlasses() + "", "of " + water.getTargetGlasses() + " glasses");
            waterText.setText(water.getRemainingGlasses() == 0 ? "Goal reached!"
                    : water.getRemainingGlasses() + " more to go");

            NutritionLog log = data.getNutritionLog();
            double percent = 100 * log.getTotalCalories() / log.getCalorieTarget();
            kcalRing.setValue(percent, percent > 110 ? Theme.DANGER : Theme.PURPLE, String.format("%.0f%%", percent), "");
            kcalText.setText(String.format("%.0f of %.0f kcal eaten", log.getTotalCalories(), log.getCalorieTarget()));
            proteinText.setText(String.format("Protein %.0f g  ·  nutrition score %.0f / 100",
                    log.getTotalProtein(), log.getScore()));
            warnings.setText(log.getShareWarnings().isEmpty() ? "" : "<html>" + String.join("<br>", log.getShareWarnings()) + "</html>");

            List<Meal> all = new ArrayList<>();
            for (MealType type : MealType.values()) {
                all.addAll(log.getMealsByType(type));
            }
            meals.setListData(all.toArray(new Meal[0]));
            meals.setVisibleRowCount(Math.max(1, all.size()));
            meals.setVisible(!all.isEmpty());
            revalidate();
            repaint();
        }
    }

    public static class WellbeingPage extends Page {
        private static final Color[] MOOD_COLORS = {
            new Color(0xE05A4F), new Color(0xE2A03F), new Color(0x9AA5AB), new Color(0x3B82F6), new Color(0x14A37F)
        };

        private final DataManager data = DataManager.getInstance();
        private final JTextField hours = Theme.field("e.g. 7.5");
        private final JComboBox<Integer> quality = Theme.combo(new Integer[] {1, 2, 3, 4, 5});
        private final JTextField sleepDate = Theme.field("yyyy-mm-dd");
        private final JTextField note = Theme.field("How was your day? (optional)");
        private final List<MoodChip> chips = new ArrayList<>();
        private final JLabel tip = Theme.label("", Font.ITALIC, 14, Theme.ACCENT_DARK);
        private final JList<Object> history = Theme.list();
        private Mood selectedMood = Mood.NEUTRAL;

        public WellbeingPage(WellnessApp app) {
            super(app, "Sleep & Mood", "Log last night's sleep and how you feel today.");
            quality.setSelectedItem(3);
            sleepDate.setText(LocalDate.now().toString());

            Form sleepForm = new Form(1)
                    .field("HOURS SLEPT", hours)
                    .field("QUALITY (1 = POOR, 5 = GREAT)", quality)
                    .field("NIGHT OF", sleepDate);
            JButton logSleep = Theme.primaryButton("Log sleep");
            logSleep.addActionListener(e -> addSleep());
            Card sleepCard = new Card(new BorderLayout(0, 12));
            sleepCard.add(Theme.title("Sleep"), BorderLayout.NORTH);
            sleepCard.add(sleepForm, BorderLayout.CENTER);
            sleepCard.add(left(logSleep), BorderLayout.SOUTH);

            JPanel chipRow = new JPanel(new GridLayout(1, 5, 8, 0));
            chipRow.setOpaque(false);
            for (Mood mood : Mood.values()) {
                MoodChip chip = new MoodChip(mood);
                chips.add(chip);
                chipRow.add(chip);
            }
            JButton logMood = Theme.primaryButton("Log mood");
            logMood.addActionListener(e -> addMood());
            Form moodForm = new Form(1).field("NOTE", note);
            Card moodCard = new Card(new BorderLayout(0, 12));
            moodCard.add(Theme.title("How do you feel today?"), BorderLayout.NORTH);
            moodCard.add(Card.stack(16, chipRow, moodForm), BorderLayout.CENTER);
            moodCard.add(left(logMood), BorderLayout.SOUTH);

            JPanel top = new JPanel(new GridLayout(1, 2, 14, 0));
            top.setOpaque(false);
            top.add(sleepCard);
            top.add(moodCard);
            addSection(top);

            tip.setText(" ");
            history.setCellRenderer(new RowRenderer<>(this::describe, this::colorOf));
            Card historyCard = new Card(new BorderLayout(0, 10));
            historyCard.add(Card.stack(6, Theme.title("Last 7 days"), tip), BorderLayout.NORTH);
            historyCard.add(history, BorderLayout.CENTER);
            addSection(historyCard);
            selectMood(Mood.NEUTRAL);
        }

        private static JPanel left(JComponent c) {
            JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            p.setOpaque(false);
            p.add(c);
            return p;
        }

        private void selectMood(Mood mood) {
            selectedMood = mood;
            for (MoodChip chip : chips) {
                chip.repaint();
            }
        }

        private void addSleep() {
            try {
                double h = Form.number(hours, "Hours slept", 0, 24);
                LocalDate day = Form.date(sleepDate);
                SleepRecord record = new SleepRecord(day, h, (Integer) quality.getSelectedItem());
                data.addSleep(record);
                hours.setText("");
                sleepDate.setText(LocalDate.now().toString());
                tip.setText("Tip: " + record.getTip());
                app.changed(String.format("Sleep logged - score %.0f", record.getScore()));
            } catch (InvalidInputException | IllegalArgumentException e) {
                app.error(e.getMessage());
            }
        }

        private void addMood() {
            try {
                MoodEntry entry = new MoodEntry(LocalDate.now(), selectedMood, note.getText());
                data.addMood(entry);
                note.setText("");
                tip.setText("Tip: " + selectedMood.getTip());
                app.changed("Mood logged: " + Theme.display(selectedMood));
            } catch (InvalidInputException e) {
                app.error(e.getMessage());
            }
        }

        private String[] describe(Object item) {
            if (item instanceof SleepRecord) {
                SleepRecord s = (SleepRecord) item;
                return new String[] {"Sleep  ·  " + s.getDate(),
                        String.format("%.1f hours, quality %d/5", s.getHours(), s.getQuality()),
                        String.format("%.0f", s.getScore())};
            }
            MoodEntry m = (MoodEntry) item;
            return new String[] {"Mood  ·  " + m.getDate(),
                    Theme.display(m.getMood()) + (m.getNote().isEmpty() ? "" : "  ·  \"" + m.getNote() + "\""),
                    String.format("%.0f", m.getScore())};
        }

        private Color colorOf(Object item) {
            if (item instanceof SleepRecord) {
                return Theme.PURPLE;
            }
            return MOOD_COLORS[((MoodEntry) item).getMood().getValue() - 1];
        }

        private static LocalDate dateOf(Object item) {
            return item instanceof SleepRecord ? ((SleepRecord) item).getDate() : ((MoodEntry) item).getDate();
        }

        @Override
        public void refresh() {
            List<Object> items = new ArrayList<>();
            items.addAll(data.getSleepThisWeek());
            items.addAll(data.getMoodsThisWeek());
            items.sort(Comparator.comparing(WellbeingPage::dateOf).reversed());
            history.setListData(items.toArray());
            history.setVisibleRowCount(Math.max(1, items.size()));
            history.setVisible(!items.isEmpty());
            revalidate();
        }

        private class MoodChip extends JComponent {
            private final Mood mood;
            private boolean hover;

            MoodChip(Mood mood) {
                this.mood = mood;
                setPreferredSize(new Dimension(80, 74));
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setToolTipText(mood.getTip());
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        selectMood(mood);
                    }

                    @Override
                    public void mouseEntered(MouseEvent e) {
                        hover = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        hover = false;
                        repaint();
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.smooth(g2);
                Color color = MOOD_COLORS[mood.getValue() - 1];
                boolean selected = mood == selectedMood;
                g2.setColor(selected ? new Color(color.getRed(), color.getGreen(), color.getBlue(), 40)
                        : hover ? Theme.BACKGROUND : Color.WHITE);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                g2.setColor(selected ? color : Theme.BORDER);
                g2.setStroke(new java.awt.BasicStroke(selected ? 2f : 1f));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 14, 14);

                int cx = getWidth() / 2;
                g2.setColor(color);
                g2.fillOval(cx - 13, 10, 26, 26);
                g2.setColor(Color.WHITE);
                g2.fillOval(cx - 6, 18, 4, 4);
                g2.fillOval(cx + 2, 18, 4, 4);
                g2.setStroke(new java.awt.BasicStroke(2f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
                int curve = (mood.getValue() - 3) * 3;
                g2.drawArc(cx - 6, 25 - Math.max(curve, 0) - (curve < 0 ? 2 : 0), 12, Math.max(2, Math.abs(curve) * 2),
                        curve >= 0 ? 180 : 0, 180);

                String name = Theme.display(mood);
                g2.setFont(Theme.font(Font.BOLD, 12));
                g2.setColor(selected ? Theme.TEXT : Theme.MUTED);
                java.awt.FontMetrics fm = g2.getFontMetrics();
                g2.drawString(name, cx - fm.stringWidth(name) / 2, getHeight() - 12);
                g2.dispose();
            }
        }
    }

    public static class ReportPage extends Page {
        private final JTextArea text = new JTextArea();
        private final Toggle toggle = new Toggle();
        private boolean daily = true;

        public ReportPage(WellnessApp app) {
            super(app, "Reports", "Your daily and weekly summaries. Save a copy as a text file.");
            text.setEditable(false);
            text.setLineWrap(true);
            text.setWrapStyleWord(true);
            text.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
            text.setForeground(Theme.TEXT);
            text.setBackground(new Color(0xFAFBFC));
            text.setBorder(Theme.padding(14, 16, 14, 16));

            JButton save = Theme.primaryButton("Save to file");
            save.addActionListener(e -> saveReport());
            JPanel head = new JPanel(new BorderLayout());
            head.setOpaque(false);
            head.add(toggle, BorderLayout.WEST);
            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
            right.setOpaque(false);
            right.add(save);
            head.add(right, BorderLayout.EAST);

            Card card = new Card(new BorderLayout(0, 14));
            card.add(head, BorderLayout.NORTH);
            JPanel textBox = new JPanel(new BorderLayout());
            textBox.setBorder(new Theme.RoundBorder(Theme.BORDER, 12, 1));
            textBox.setBackground(text.getBackground());
            textBox.add(text, BorderLayout.CENTER);
            card.add(textBox, BorderLayout.CENTER);
            addSection(card);
        }

        private void saveReport() {
            WellnessReport report = new WellnessReport();
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Save report");
            chooser.setSelectedFile(new File(report.fileNameFor(daily ? "daily" : "weekly")));
            if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            File file = chooser.getSelectedFile();
            try {
                WellnessReport.saveTo(file.getPath(), text.getText());
                app.notice("Report saved to " + file.getName());
            } catch (IOException e) {
                app.error("Could not save the report: " + e.getMessage());
            }
        }

        @Override
        public void refresh() {
            WellnessReport report = new WellnessReport();
            text.setText(daily ? report.dailyReport() : report.weeklyReport());
            text.setCaretPosition(0);
            toggle.repaint();
        }

        private class Toggle extends JComponent {
            private final String[] labels = {"Daily", "Weekly"};

            Toggle() {
                setPreferredSize(new Dimension(220, 40));
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        daily = e.getX() < getWidth() / 2;
                        refresh();
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.smooth(g2);
                g2.setColor(Theme.TRACK);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                int half = getWidth() / 2;
                int x = daily ? 4 : half;
                g2.setColor(Color.WHITE);
                g2.fillRoundRect(x, 4, half - 4, getHeight() - 8, 11, 11);
                g2.setFont(Theme.font(Font.BOLD, 14));
                java.awt.FontMetrics fm = g2.getFontMetrics();
                for (int i = 0; i < 2; i++) {
                    boolean on = (i == 0) == daily;
                    g2.setColor(on ? Theme.TEXT : Theme.MUTED);
                    int cx = i * half + half / 2;
                    g2.drawString(labels[i], cx - fm.stringWidth(labels[i]) / 2,
                            (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                }
                g2.dispose();
            }
        }
    }
}
