package edu.project.cardgame.ui;

import java.awt.*;
import java.awt.geom.CubicCurve2D;
import java.awt.image.BufferedImage;
import javax.swing.Icon;
import javax.swing.ImageIcon;

/** A layered pixel sprite. Each neck and its crested skull form one removable piece. */
final class HydraSprite {
    private static final Color INK = new Color(0x263337);
    private static final Color SHADE = new Color(0x425457);
    private static final Color SCALE = new Color(0x71827b);
    private static final Color LIGHT = new Color(0xaeb3a0);
    private static final Color BONE = new Color(0xe0d9b6);
    private static final Color EYE = new Color(0xffb94f);
    private static final Color MOUTH = new Color(0x633f48);

    // Last entries fall first. The centre head remains on the single-headed beast.
    private record Neck(int x, int y, int bendX, int bendY, boolean right, double tilt) { }
    private static final Neck[] NECKS = {
        new Neck(77,12,96,14,false,0.05), new Neck(42,24,60,15,false,0.10),
        new Neck(111,24,95,12,true,0.15), new Neck(22,49,40,34,false,-0.25),
        new Neck(137,48,121,34,true,0.22), new Neck(54,47,72,29,false,-0.32),
        new Neck(109,53,96,34,true,0.36), new Neck(35,71,43,53,false,-0.36),
        new Neck(129,75,116,52,true,0.39)
    };
    private static final String[] SKULL = {
        "........b......b...", ".........bb..bb....", ".......l.lb.bbl..b.",
        "......ll.llbll.ll..", "...lllllsssslll....", "..lsssssLLLLlllb...",
        ".llssesssssLLss....", "llsssisssiiiiisll..", "Lssssssiiimiiis....",
        ".bbiiiibbmmms......", "...b....bmmss......", "..isssisssss.......",
        "...ssssii.........."
    };

    private HydraSprite() { }

    static Icon icon(int heads, int zoom) {
        BufferedImage sprite = new BufferedImage(160, 112, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = sprite.createGraphics();
        try {
            g.setColor(new Color(0x19232b));
            g.fillOval(27, 100, 117, 10);
            // Tail curls behind the hindquarters.
            curve(g, new CubicCurve2D.Double(91,83,132,111,155,97,148,80), 7, 4);
            curve(g, new CubicCurve2D.Double(148,80,143,65,134,84,145,84), 3, 1);
            for (int i = 0; i < heads; i++) { drawNeck(g, NECKS[i]); }
            g.setColor(SHADE);
            g.fillOval(54,72,51,23);
            limb(g,75,85,64,99);
            limb(g,99,84,108,98);
            g.setColor(SCALE);
            g.fillOval(55,70,46,18);
            for (int x = 58; x < 99; x += 5) {
                poly(g, LIGHT,x,76,x+2,71,x+5,74);
                g.setColor(SHADE);
                g.drawLine(x,81,x+2,83);
            }
            limb(g,65,83,53,101);
            limb(g,91,85,93,103);
        } finally { g.dispose(); }
        return new ImageIcon(sprite.getScaledInstance(160 * zoom,112 * zoom,Image.SCALE_REPLICATE),
                heads + "-headed Hydra");
    }

    private static void drawNeck(Graphics2D g, Neck n) {
        int root = 69 + (n.x - 76) / 7;
        CubicCurve2D spine = new CubicCurve2D.Double(root,83,root + (n.x-76)/3,69,
                n.bendX,n.bendY,n.x,n.y);
        curve(g, spine, 9, 6);
        for (int i = 2; i < 15; i++) {
            double t = i / 16.0;
            double u = 1-t;
            int x = (int)(u*u*u*spine.getX1()+3*u*u*t*spine.getCtrlX1()+3*u*t*t*spine.getCtrlX2()+t*t*t*n.x);
            int y = (int)(u*u*u*83+3*u*u*t*69+3*u*t*t*n.bendY+t*t*t*n.y);
            int side = n.right ? -1 : 1;
            poly(g,LIGHT,x,y-2,x+side*5,y-6,x+side*2,y+1);
            g.setColor(SHADE);
            g.drawLine(x-side*3,y+1,x-side,y+2);
        }
        Graphics2D head = (Graphics2D) g.create();
        head.translate(n.x,n.y);
        head.rotate(n.tilt);
        if (n.right) { head.scale(-1,1); }
        for (int y=0; y<SKULL.length; y++) {
            for (int x=0; x<SKULL[y].length(); x++) {
                char pixel=SKULL[y].charAt(x);
                if (pixel == '.') { continue; }
                head.setColor(switch (pixel) {
                    case 'b' -> BONE; case 'l' -> LIGHT; case 's' -> SCALE;
                    case 'L' -> SHADE; case 'm' -> MOUTH; case 'e' -> EYE; default -> INK;
                });
                head.fillRect(x-12,y-7,1,1);
            }
        }
        head.dispose();
    }

    private static void curve(Graphics2D g, Shape path, int width, int inner) {
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(SHADE); g.draw(path);
        g.setStroke(new BasicStroke(inner)); g.setColor(SCALE); g.draw(path);
        g.setStroke(new BasicStroke(1));
    }

    private static void limb(Graphics2D g,int x,int y,int foot,int ground) {
        poly(g,SHADE,x-5,y,x+5,y,foot+3,ground,foot-6,ground,foot-3,ground-4);
        poly(g,SCALE,x-4,y,x+1,y+1,foot,ground-3,foot-4,ground-2);
        for (int i=0;i<3;i++) {
            poly(g,BONE,foot-4+i*3,ground-1,foot-7+i*3,ground+2,foot-2+i*3,ground+1);
        }
    }

    private static void poly(Graphics2D g,Color colour,int... points) {
        Polygon polygon = new Polygon();
        for (int i=0;i<points.length;i+=2) { polygon.addPoint(points[i],points[i+1]); }
        g.setColor(colour);
        g.fillPolygon(polygon);
    }
}
