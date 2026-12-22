//Glyph.java

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

/** Line drawings for parts that have no brand logo, drawn on a 24 by 24 grid. */
enum Glyph {
    CPU, GPU, MEMORY, STORAGE, NETWORK, DISPLAY, BATTERY, BOARD, DEVICE;

    void paint(Graphics2D g, double x, double y, double size, Color color) {
        AffineTransform before = g.getTransform();
        Stroke stroke = g.getStroke();
        g.translate(x, y);
        g.scale(size / 24, size / 24);
        g.setColor(color);
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (this) {
            case CPU -> {
                box(g, 6, 6, 12, 12, 2);
                box(g, 9.5, 9.5, 5, 5, 1);
                for (double at : new double[]{9, 12, 15}) {
                    line(g, at, 3, at, 6);
                    line(g, at, 18, at, 21);
                    line(g, 3, at, 6, at);
                    line(g, 18, at, 21, at);
                }
            }
            case GPU -> {
                box(g, 4, 6, 17, 10, 2);
                circle(g, 9.3, 11, 2.7);
                circle(g, 16, 11, 2.7);
                line(g, 4, 4, 4, 19);
                line(g, 8, 16, 8, 18.5);
                line(g, 14, 16, 14, 18.5);
                line(g, 8, 18.5, 14, 18.5);
            }
            case MEMORY -> {
                box(g, 2.5, 7, 19, 9, 1.5);
                for (double at : new double[]{5.5, 10.4, 15.3}) {
                    box(g, at, 9.5, 3.2, 4, 0.5);
                }
                for (double at = 5; at < 20; at += 2.8) {
                    line(g, at, 16, at, 18);
                }
            }
            case STORAGE -> {
                box(g, 4, 3.5, 16, 17, 2.5);
                line(g, 4, 15, 20, 15);
                line(g, 7.5, 17.8, 12, 17.8);
                circle(g, 16.5, 17.8, 0.5);
            }
            case NETWORK -> {
                circle(g, 12, 12, 8.5);
                g.draw(new Ellipse2D.Double(8, 3.5, 8, 17));
                line(g, 3.5, 12, 20.5, 12);
            }
            case DISPLAY -> {
                box(g, 3, 4.5, 18, 12, 1.8);
                line(g, 12, 16.5, 12, 20);
                line(g, 8.5, 20, 15.5, 20);
            }
            case BATTERY -> {
                box(g, 3, 7.5, 16, 9, 2);
                line(g, 21.3, 10.5, 21.3, 13.5);
                g.fill(new Rectangle2D.Double(5.6, 10, 7.5, 4));
            }
            case BOARD -> {
                box(g, 3.5, 3.5, 17, 17, 2);
                box(g, 7, 7, 6, 6, 1);
                line(g, 16.5, 7, 16.5, 13);
                line(g, 7, 16.8, 17, 16.8);
            }
            case DEVICE -> {
                Path2D plug = new Path2D.Double();
                plug.moveTo(7, 9);
                plug.lineTo(17, 9);
                plug.lineTo(17, 13);
                plug.curveTo(17, 19, 7, 19, 7, 13);
                plug.closePath();
                g.draw(plug);
                line(g, 9.5, 5, 9.5, 9);
                line(g, 14.5, 5, 14.5, 9);
                line(g, 12, 17.5, 12, 21);
            }
        }
        g.setStroke(stroke);
        g.setTransform(before);
    }

    private static void box(Graphics2D g, double x, double y, double w, double h, double corner) {
        g.draw(new RoundRectangle2D.Double(x, y, w, h, corner * 2, corner * 2));
    }

    private static void circle(Graphics2D g, double x, double y, double r) {
        g.draw(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
    }

    private static void line(Graphics2D g, double x1, double y1, double x2, double y2) {
        g.draw(new java.awt.geom.Line2D.Double(x1, y1, x2, y2));
    }
}
