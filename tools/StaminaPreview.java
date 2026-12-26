package dev.kansamu.pyrioncombat;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Headless HUD layout check. Only the surrounding labels are added by this preview. */
public final class StaminaPreview {
    private static final int WIDTH = 1302, HEIGHT = 698;
    private static final int WHITE = 0xf2f7e6, SOFT = 0xb6cbc0, GOLD = 0xffdf95;
    private final BufferedImage page = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
    private final Graphics2D g = page.createGraphics();

    private void text(String label, int x, int y, int size, int color, boolean bold) {
        g.setFont(new Font("Microsoft YaHei", bold ? Font.BOLD : Font.PLAIN, size));
        g.setColor(new Color(color));
        g.drawString(label,x,y);
    }

    private void sample(int x, int y, String title, String detail, int pts, int cost,
                        int trail, boolean regen, boolean denied) {
        text(title,x,y,29,WHITE,true);
        String value = pts + " / 100";
        g.setFont(new Font("Consolas", Font.BOLD, 27));
        g.setColor(new Color(pts < cost ? 0xffab70 : 0xb6ef98));
        g.drawString(value,x+486-g.getFontMetrics().stringWidth(value),y);
        StaminaBar.paint((l,t,r,b,argb) -> {
            g.setColor(new Color(argb,true));
            g.fillRect(x+l*6,y+28+t*6,(r-l)*6,(b-t)*6);
        },0,0,pts,cost,trail,regen,denied);
        text(detail,x,y+128,22,SOFT,false);
    }

    private static final int ROLL = Stamina.cost(CombatNetwork.ROLL);
    private static final int WATER = Stamina.cost(CombatNetwork.WATER_DODGE);
    private static final int AIR = Stamina.cost(CombatNetwork.AIR);

    private void render(File out) throws Exception {
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0,0,new Color(0x1b3933),WIDTH,HEIGHT,new Color(0x0f1c20)));
        g.fillRect(0,0,WIDTH,HEIGHT);
        text("漂泊之森   /   战斗附属",72,57,21,0x9bd9ae,true);
        text("体力条",70,124,48,WHITE,true);
        text("地面翻滚  " + ROLL + "        水下闪避  " + WATER + "        空中闪避  " + AIR,636,115,25,GOLD,true);
        g.setColor(new Color(0x426055));
        g.fillRect(74,163,1154,2);
        g.fillRect(650,207,2,407);
        g.fillRect(94,401,486,1);
        g.fillRect(722,401,486,1);
        sample(94,235,"体力充足","金色刻度标出当前动作所需的体力",Stamina.MAX,ROLL,0,false,false);
        sample(722,235,"第一次翻滚","橙色部分短暂显示刚消耗的 " + ROLL + " 点",Stamina.MAX-ROLL,ROLL,ROLL,false,false);
        sample(94,462,"第二次翻滚","间隔 0.6 秒，剩余体力还够再翻滚一次",Stamina.MAX-2*ROLL,ROLL,ROLL,false,false);
        sample(722,462,"第三次翻滚后","立即尝试第四次会被拒绝，需等体力恢复",Stamina.MAX-3*ROLL,ROLL,0,false,true);
        g.dispose();
        ImageIO.write(page,"png",out);
    }

    private static void verifyBounds() {
        for (int points=0; points<=Stamina.MAX; points++) {
            for (int cost : new int[] {ROLL,WATER,AIR}) {
                for (int i=0; i<3; i++) {
                    StaminaBar.paint((l,t,r,b,color) -> {
                        if (l<0 || t<0 || r>81 || b>9 || l>r || t>b)
                            throw new AssertionError("HUD outside health column");
                    },0,0,points,cost,i==0 ? Math.min(100-points,cost) : 0,i==1,i==2);
                }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        verifyBounds();
        new StaminaPreview().render(new File(args[0]));
    }
}
