package edu.project.cardgame.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import javax.swing.Icon;

/** Small indexed-colour sprites, drawn at integer scale without interpolation. */
enum PixelArt {
    HERO("....bbbb....","...bcccbb...","...bccccc...","...beee.e...","....eeee....","....aaaa..c.","..aaaagga.c.","..eaagga..c.","...aaaag.gg.","...bbbbb..g.","...bb.bb....","..bbb.bbb..."),
    GOBLIN("............",".h......h...",".hhiihhih...","..hhiiiih...","...h.e.eh...","...hiiiih...","....hwwh....","...bbgbb....","..ibbgbbi...","...bbbbb....","...hh.hh....","..hhh.hhh..."),
    GUARD("....bbbb....","...bccccc...","..bcccccc...","..bbeeebb...","...ccccc....",".gg.cccc..c.","ggaagccb..c.","gaaaagbb..c.","ggaagbbb.gg.","..ggbbbb..g.","...bb.bb....","..bbb.bbb..."),
    SLIME("............","............","............",".....hhh....","...hhiiihh..","..hijjiiiih.",".hijiiiiiiih",".hiii.b.ibih","hhiiiiiiiiih","hiiiiihhiiih",".hhhhhhhhhh.","............"),
    CHEST("............","............","..gggggggg..",".gddddddddg.",".gdgddddgdg.",".gdgddddgdg.",".gggggggggg.",".dddgwwgddd.",".dgdggggdgd.",".dgddddddgd.",".gggggggggg.","............"),
    FIRE(".....r......",".....rr.....","....rrr.....","...rrgr.r...","..rrggrrr...","..rggggrr...","...ggwggr...","....gwwg....","..dd.g..dd..","...didddd...","..ddddddd...",".ddd....ddd."),
    SWORD(".........cc.","........cwc.",".......cwc..","......cwc...",".....cwc....","....cwc.....","..gccc......","...gg.......","...dgg......","..dd..g.....",".dd.........","............"),
    SHIELD("............","..gggggggg..","..gaccaaag..","..gaccaaag..","..gacccaag..","..gaaccaag..","...gaccag...","...gaaaag...","....gaag....",".....gg....."),
    MAGIC(".....c......","....cac.....","...caaac....","..caaawac...","...caaac....","....cac.....",".....c......",".....d......",".....d......",".....d......"),
    HYDRA();

    private final String[] rows;
    PixelArt(String... rows) { this.rows = rows; }

    Icon icon(int scale) {
        return new Icon() {
            public int getIconWidth() { return (PixelArt.this == HYDRA ? 38 : 12) * scale; }
            public int getIconHeight() { return 12 * scale; }
            public void paintIcon(Component c, Graphics g, int x, int y) {
                if (PixelArt.this == HYDRA) {
                    for (int n = 0; n < 9; n++) {
                        int head = x + (n * 4 + 1) * scale;
                        int top = y + (n % 3) * scale;
                        g.setColor(colour('h'));
                        g.fillRect(head, top, 3 * scale, 3 * scale);
                        g.fillRect(head + scale, top, scale, y + 9 * scale - top);
                        g.setColor(colour('g'));
                        g.fillRect(head + 2 * scale, top + scale, scale, scale);
                    }
                    g.setColor(colour('h'));
                    g.fillRect(x + 2 * scale, y + 8 * scale, 33 * scale, 3 * scale);
                    return;
                }
                for (int r = 0; r < rows.length; r++) {
                    for (int col = 0; col < rows[r].length(); col++) {
                        char ink = rows[r].charAt(col);
                        if (ink == '.') { continue; }
                        g.setColor(colour(ink));
                        g.fillRect(x + col * scale, y + r * scale, scale, scale);
                    }
                }
            }
        };
    }

    private static Color colour(char ink) {
        return switch (ink) {
            case 'a' -> new Color(0x528aac);
            case 'b' -> new Color(0x34445a);
            case 'c' -> new Color(0xaccbce);
            case 'd' -> new Color(0x935e43);
            case 'e' -> new Color(0xeabe92);
            case 'g' -> new Color(0xe5ad5c);
            case 'h' -> new Color(0x477461);
            case 'i' -> new Color(0x87bd80);
            case 'j' -> new Color(0xc4df9a);
            case 'r' -> new Color(0xda6948);
            default -> new Color(0xffefbe);
        };
    }
}
