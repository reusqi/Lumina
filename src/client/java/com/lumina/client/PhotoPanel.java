package com.lumina.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

final class PhotoPanel {
    private static final int GOLD = 0xfff2cc88, PAPER = 0xfffffaf0, MUTED = 0xffbec0c8;
    private static final int INK = 0xff151721, EDGE = 0xff575765;
    private static final String[] TABS = {"Cam", "Lens", "Look", "Light", "Scene"};
    private static final int[][] ICONS = {
            {0x038,0x044,0x1ff,0x111,0x129,0x129,0x111,0x1ff,0},
            {0x038,0x054,0x092,0x1f1,0x129,0x11f,0x092,0x054,0x038},
            {0x010,0x038,0x054,0x092,0x111,0x092,0x054,0x038,0x010},
            {0x010,0x092,0x038,0x044,0x145,0x044,0x038,0x092,0x010},
            {0x1ff,0x101,0x141,0x111,0x129,0x155,0x183,0x101,0x1ff}
    };
    private static final int[][] PALETTES = {
            {0xff92c5e6,0xfffff6d2,0xff478169,0xff194838},
            {0xffec8359,0xffffdb83,0xffab5938,0xff502637},
            {0xff7568ac,0xffc6c0ff,0xff3b4784,0xff16234a},
            {0xff8cc7af,0xffefffbc,0xff32806a,0xff0d403a},
            {0xffdfb59f,0xffffefd1,0xffac8980,0xff665568},
            {0xffb9bcc1,0xffffffff,0xff686d78,0xff292c33}
    };

    private record Area(int x, int y, int width, int height, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + width && my >= y && my < y + height;
        }
    }

    private final ArrayList<Area> areas = new ArrayList<>();
    private Font font;
    private int left, top, width, step, header, bottom, row;
    private Consumer<Float> drag;
    int preview = -1;

    private boolean hot(GuiGraphicsExtractor g, int x, int y, int w, int h, Runnable action) {
        var area = new Area(x, y, w, h, action);
        areas.add(area);
        return area.contains(g.mouseX(), g.mouseY());
    }

    private void center(GuiGraphicsExtractor g, String s, int x, int y, int color) {
        g.text(font, s, x-font.width(s)/2, y, color, false);
    }

    private void icon(GuiGraphicsExtractor g, int index, int x, int y, int color) {
        for (int j = 0; j < 9; j++) {
            int bits = ICONS[index][j];
            for (int i = 0; i < 9; i++) {
                if ((bits & (1 << i)) != 0) g.fill(x+i, y+j, x+i+1, y+j+1, color);
            }
        }
    }

    void begin(GuiGraphicsExtractor g, Font font, int screenWidth, int screenHeight, int tab, IntConsumer change) {
        this.font = font;
        areas.clear();
        row = 0;
        preview = -1;
        width = screenWidth < 440 ? 144 : screenWidth < 560 ? 152 : 184;
        left = screenWidth - width - (screenWidth < 560 ? 12 : 22);
        header = screenHeight < 224 ? 33 : 46;
        step = Math.clamp((screenHeight - header - 24)/7, 15, screenWidth < 560 ? 24 : 30);
        top = (screenHeight - header - step*7)/2;
        bottom = top+header+7*step;
        g.fill(left-8, top-5, left+width+10, bottom+10, 0x48000000);
        g.fill(left-8, top-7, left+width+8, bottom+7, 0xe810121d);
        g.fill(left-8, top-7, left+width+8, top-6, GOLD);
        icon(g, 2, left, top, GOLD);
        g.text(font, "L U M I N A", left+15, top+1, GOLD, false);
        String mode = "PHOTO";
        g.text(font, mode, left+width-font.width(mode), top+1, MUTED, false);
        for (int i = 0; i < TABS.length; i++) {
            int index = i, w = width/TABS.length, x = left+i*w, y = top+14;
            boolean hover = hot(g, x, y, w, header-15, () -> change.accept(index));
            int color = tab == i ? GOLD : hover ? PAPER : MUTED;
            if (tab == i || hover) g.fill(x, y, x+w-1, top+header-3, tab == i ? 0x32f1c882 : 0x20ffffff);
            if (header > 33) icon(g, i, x+w/2-5, y+3, color);
            center(g, TABS[i], x+w/2, top+header-14, color);
            g.fill(x, top+header-3, x+w, top+header-2, tab == i ? GOLD : EDGE);
        }
    }

    private int next() {
        return top + header + step * row++;
    }

    void action(GuiGraphicsExtractor g, String label, Runnable run) {
        int y = next();
        boolean hover = hot(g, left, y, width, step, run);
        g.fill(left, y+1, left+width, y+step-1, hover ? 0x40e8c078 : 0x10ffffff);
        int baseline = y + (step-8)/2;
        boolean toggle = label.endsWith("   On") || label.endsWith("   Off");
        boolean link = label.endsWith(">");
        String title = toggle ? label.substring(0, label.lastIndexOf("   ")) :
                link ? label.substring(0, label.length()-1).strip() : label;
        g.text(font, title, left+6, baseline, hover ? GOLD : PAPER, false);
        if (toggle) {
            boolean on = label.endsWith("On");
            int x = left+width-25;
            g.fill(x, baseline, x+18, baseline+8, on ? GOLD : EDGE);
            int knob = x + (on ? 11 : 1);
            g.fill(knob, baseline+1, knob+6, baseline+7, on ? INK : PAPER);
        } else if (link) g.text(font, ">", left+width-12, baseline, GOLD, false);
    }

    private void arrows(GuiGraphicsExtractor g, int y, Runnable decrease, Runnable increase) {
        int right = left+width;
        for (int i=0; i<2; i++) {
            int x = right-32+16*i;
            if (hot(g, x, y, 16, step, i == 0 ? decrease : increase)) {
                g.fill(x, y+1, x+15, y+step-1, 0x40efc877);
            }
            center(g, i == 0 ? "<" : ">", x+8, y+(step-8)/2, GOLD);
        }
    }

    void choice(GuiGraphicsExtractor g, String label, String value, Runnable decrease, Runnable increase) {
        int y = next();
        g.fill(left, y+1, left+width, y+step-1, 0x16ffffff);
        g.text(font, label, left+6, y+(step-8)/2, PAPER, false);
        g.text(font, value, left+width-37-font.width(value), y+(step-8)/2, GOLD, false);
        arrows(g, y, decrease, increase);
    }

    void readout(GuiGraphicsExtractor g, String text) {
        int y = next();
        center(g, text, left+width/2, y+(step-8)/2, MUTED);
    }

    void swatch(GuiGraphicsExtractor g, int color) {
        int y = top+header+step/2-4;
        g.fill(left+39, y, left+48, y+8, color);
    }

    void slider(GuiGraphicsExtractor g, String label, float value, float min, float max, float increment,
                Consumer<Float> set) {
        slider(g, label, value, min, max, increment, set, String.format(Locale.ROOT, "%.2f", value));
    }

    void slider(GuiGraphicsExtractor g, String label, float value, float min, float max, float increment,
                Consumer<Float> set, String number) {
        int y = next(), x = left+5, end = left+width-40;
        boolean fineNear = min > 0 && max/min > 100;
        boolean hover = hot(g, left, y, width-32, step, () -> drag = fraction -> {
            float t = fineNear ? fraction*fraction : fraction;
            set.accept(min+t*(max-min));
        });
        int base = y+(step-13)/2;
        if (hover) g.fill(left, y, left+width-32, y+step, 0x13ffffff);

        g.text(font, label, x, base, hover ? GOLD : PAPER, false);
        g.text(font, number, end-font.width(number), base, GOLD, false);
        float t = Math.clamp((value-min)/(max-min), 0, 1);
        int n = x+Math.round((end-x)*(fineNear ? (float)Math.sqrt(t) : t));
        g.fill(x, base+11, end, base+12, EDGE);
        g.fill(x, base+11, n, base+12, GOLD);
        g.fill(n-1, base+9, n+2, base+14, hover ? PAPER : GOLD);
        arrows(g, y, () -> set.accept(Math.max(min, value-increment)), () -> set.accept(Math.min(max, value+increment)));
    }

    void presets(GuiGraphicsExtractor g, int selected, String name, IntConsumer choose) {
        int y = next(), w = width/6;
        int h = step >= 24 ? step-12 : step-2;
        for (int i = 0; i < PALETTES.length; i++) {
            int index = i, x = left+i*w;
            boolean hover = hot(g, x, y, w, step, () -> choose.accept(index));
            if (hover) preview = i;
            int[] palette = PALETTES[i];
            g.fill(x, y+1, x+w-1, y+h+1, hover ? PAPER : selected == i ? GOLD : EDGE);
            g.fill(x+1, y+2, x+w-2, y+h, palette[0]);
            g.fill(x+w-10, y+3, x+w-6, y+7, palette[1]);
            for (int j=1; j<w-2; j++) {
                int ridge = Math.min(h-3, 3+Math.abs(j-w/3)/2);
                g.fill(x+j, y+ridge, x+j+1, y+h, palette[2]);
                g.fill(x+j, y+h-2-Math.max(0,j-w/2)/3, x+j+1, y+h, palette[3]);
            }
        }
        String title = preview >= 0 ? StudioLook.PRESETS.get(preview).name() : name;
        if (step >= 24) center(g, title, left+width/2, y+h+2, GOLD);
        else if (preview >= 0) {
            int x = left-18-font.width(title);
            g.fill(x-3, y, left-11, y+14, INK);
            g.text(font, title, x, y+3, GOLD, false);
        }
    }

    void footer(GuiGraphicsExtractor g, boolean original, Runnable compare, Runnable capture) {
        int y=next(), w=width/2;
        boolean over = hot(g, left, y, w-2, step, compare);
        g.fill(left, y+1, left+w-2, y+step, over ? EDGE : 0x26ffffff);
        center(g, original ? "B  Show edit" : "B  Original", left+w/2, y+(step-8)/2, PAPER);
        boolean shoot = hot(g, left+w, y, w, step, capture);
        g.fill(left+w, y+1, left+width, y+step, shoot ? PAPER : GOLD);
        center(g, "Take photo", left+w+w/2, y+(step-8)/2, INK);
    }

    boolean click(double x, double y) {
        if (x < left-8 || x >= left+width+8 || y < top-7 || y >= bottom+7) return false;
        for (var hit : areas) {
            if (hit.contains(x,y)) {
                hit.action.run();
                drag(x);
                break;
            }
        }
        return true;
    }

    boolean drag(double x) {
        if (drag == null) return false;
        drag.accept((float) Math.clamp((x-left-5)/(width-45), 0, 1));
        return true;
    }

    boolean release() {
        boolean active = drag != null;
        drag = null;
        return active;
    }
}
