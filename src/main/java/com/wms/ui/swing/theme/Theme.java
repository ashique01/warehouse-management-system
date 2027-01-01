package com.wms.ui.swing.theme;

import java.awt.Color;
import java.awt.Font;

public final class Theme {

    private Theme() {
    }

    public static final Color BACKGROUND = new Color(18, 24, 32);
    public static final Color SURFACE = new Color(27, 36, 47);
    public static final Color SURFACE_LIGHT = new Color(36, 48, 62);

    public static final Color PRIMARY = new Color(20, 184, 166);
    public static final Color PRIMARY_HOVER = new Color(13, 148, 136);

    public static final Color TEXT = new Color(235, 241, 247);
    public static final Color TEXT_MUTED = new Color(153, 167, 182);

    public static final Color SUCCESS = new Color(34, 197, 94);
    public static final Color WARNING = new Color(245, 158, 11);
    public static final Color DANGER = new Color(239, 68, 68);
    public static final Color BORDER = new Color(55, 68, 84);

    public static final Font FONT =
            new Font("SansSerif", Font.PLAIN, 13);

    public static final Font FONT_MEDIUM =
            new Font("SansSerif", Font.BOLD, 14);

    public static final Font FONT_TITLE =
            new Font("SansSerif", Font.BOLD, 25);

    public static final Font FONT_HEADING =
            new Font("SansSerif", Font.BOLD, 17);

    public static final Font FONT_METRIC =
            new Font("SansSerif", Font.BOLD, 29);
}