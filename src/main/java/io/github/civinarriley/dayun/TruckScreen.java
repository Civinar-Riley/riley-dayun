package io.github.civinarriley.dayun;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class TruckScreen extends AbstractContainerScreen<TruckMenu> {
    private final Button[] actions=new Button[4];
    TruckScreen(TruckMenu m, Inventory inv, Component title) {
        super(m,inv,title);
        imageWidth=180;
        imageHeight=m.mode==TruckMenu.CARGO?240:m.mode==TruckMenu.TANK?176:158;
    }
    @Override protected void init() {
        super.init();
        if (menu.mode==TruckMenu.CARGO) {
            for (int i=0;i<3;i++) button(i,108+21*i,5,20,17,Component.literal(String.valueOf(i+1)));
        } else if (menu.mode==TruckMenu.MANAGE) {
            for (int i=0;i<4;i++) button(i,10,43+i*27,160,22,Component.translatable("dayun.action."+i));
        }
        update();
    }
    private void button(int i,int x,int y,int w,int h,Component name) {
        actions[i]=addRenderableWidget(Button.builder(name,b -> {
            if (minecraft.gameMode!=null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId,i);
        }).bounds(leftPos+x,topPos+y,w,h).build());
    }
    private void update() {
        if (menu.mode==TruckMenu.CARGO) for (int i=0;i<3;i++) actions[i].active=i!=menu.page.get();
        if (menu.mode==TruckMenu.MANAGE) for (int i=0;i<2;i++) {
            boolean on=(menu.access.get() & (1<<i))!=0;
            actions[i].setMessage(Component.translatable("dayun.action."+i,Component.translatable(on?"dayun.public":"dayun.owner")));
        }
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float dt) {
        update(); super.render(g,mouseX,mouseY,dt); renderTooltip(g,mouseX,mouseY);
    }
    @Override protected void renderBg(GuiGraphics g,float tick,int mx,int my) {
        int x=leftPos,y=topPos;
        g.fill(x-2,y-2,x+imageWidth+2,y+imageHeight+2,0xff101924);
        g.fill(x,y,x+imageWidth,y+imageHeight,0xffcfdae0);
        g.fill(x,y,x+imageWidth,y+26,0xff172e42);
        g.fill(x,y,x+3,y+26,0xfff6b64e);
        for (var slot:menu.slots) {
            int a=x+slot.x,b=y+slot.y;
            g.fill(a-1,b-1,a+17,b+17,0xffeff7f7);
            g.fill(a-1,b-1,a+16,b+16,0xff607989);
            g.fill(a,b,a+16,b+16,0xff9caeb7);
        }
        if (menu.mode==TruckMenu.TANK) {
            g.fill(x+43,y+54,x+169,y+59,0xff7c98a3);
            g.fill(x+43,y+54,x+43+menu.range.get()*126/13000,y+59,0xffeb932f);
        }
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y) {
        int ink=0xff183346;
        g.drawString(font,title,10,9,0xfff7fbff,false);
        if (menu.mode==TruckMenu.CARGO) {
            g.drawString(font,menu.used.get()+"/162",60,9,0xffffc575,false);
            g.drawString(font,playerInventoryTitle,10,144,ink,false);
        } else if (menu.mode==TruckMenu.TANK) {
            g.drawString(font,Component.translatable("dayun.range",menu.range.get()),43,39,ink,false);
            g.drawString(font,Component.translatable("dayun.coal"),10,67,ink,false);
        } else g.drawString(font,Component.translatable("dayun.condition",menu.condition.get(),menu.used.get()),10,31,ink,false);
    }
}
