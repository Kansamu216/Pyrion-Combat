package dev.kansamu.pyrioncombat;

/** Same 81 x 9 footprint as one vanilla row of hearts. Pixels use half-open coordinates. */
final class StaminaBar {
    interface Pixels { void fill(int x0, int y0, int x1, int y1, int color); }

    private static final int INK = 0xff161816, GOLD = 0xffffe4a0;
    private static final String[] LEAF = {
            "    #####",
            "  ##+++*#",
            " #++**+*#",
            " #+**+*=#",
            "#+**+**=#",
            "#**+**=# ",
            "#=+==##  ",
            "#+###    ",
            "##       "
    };

    private static int width(int points) {
        return (points * 70 + Stamina.MAX - 1) / Stamina.MAX;
    }

    static void paint(Pixels g, int x, int y, int points, int cost, int trail, boolean recovering, boolean denied) {
        boolean low = points < cost;
        int light = low ? 0xffffb679 : 0xffc4f892;
        int body = low ? 0xfff17048 : 0xff69d580;
        int shade = low ? 0xffa33f33 : 0xff298868;
        if (denied && low) {
            g.fill(x+2,y,x+7,y+6,INK);
            g.fill(x+2,y+6,x+7,y+9,INK);
            g.fill(x+3,y+1,x+6,y+4,light);
            g.fill(x+4,y+4,x+5,y+5,body);
            g.fill(x+3,y+6,x+6,y+8,light);
        } else {
            for (int row = 0; row < LEAF.length; row++) {
                for (int col = 0; col < LEAF[row].length(); col++) {
                    int color = switch (LEAF[row].charAt(col)) {
                        case '#' -> INK;
                        case '+' -> light;
                        case '*' -> body;
                        case '=' -> shade;
                        default -> 0;
                    };
                    if (color != 0) g.fill(x+col,y+row,x+col+1,y+row+1,color);
                }
            }
        }

        int left = x+10, end = left + width(points);
        g.fill(left-1,y+2,left+71,y+7,INK);
        g.fill(left,y+1,left+70,y+8,INK);
        g.fill(left,y+2,left+70,y+7,0xff373833);
        g.fill(left,y+2,left+70,y+3,0xff252828);
        g.fill(left,y+6,left+70,y+7,0xff555444);
        if (trail > 0) {
            int oldEnd = left + width(Math.min(Stamina.MAX, points + trail));
            g.fill(end,y+2,oldEnd,y+7,0xffd98642);
            g.fill(end,y+2,oldEnd,y+3,GOLD);
        }
        if (points > 0) {
            g.fill(left,y+2,end,y+3,light);
            g.fill(left,y+3,end,y+5,body);
            g.fill(left,y+5,end,y+7,shade);
            if (recovering) g.fill(end-1,y+2,end,y+7,0xffefffcd);
        }
        for (int i=1; i<5; i++) {
            int tick = left + 14*i;
            g.fill(tick-1,y+2,tick,y+7,0xff233329);
        }
        // Gold notch marks the local movement's cost, independently of cooldown.
        int marker = left + width(cost) - 1;
        g.fill(marker-2,y,marker+3,y+2,INK);
        g.fill(marker-1,y+1,marker+2,y+3,INK);
        g.fill(marker-1,y,marker+2,y+1,GOLD);
        g.fill(marker,y+1,marker+1,y+2,GOLD);
    }
}
