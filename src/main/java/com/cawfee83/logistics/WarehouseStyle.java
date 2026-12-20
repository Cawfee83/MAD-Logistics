package com.cawfee83.logistics;

import net.minecraft.client.gui.GuiGraphics;

/** Shared MAD warm-dark controller palette and low-cost pixel-rounded panels.
 * Drawn at native GUI scale, without stretched vanilla button textures. */
final class WarehouseStyle {
    static final int EDGE=0xff685443,BACK=0xff211c19,PANEL=0xff2c2521,CARD=0xff352d27,
        INSET=0xff191715,LINE=0xff4d4035,TEXT=0xffeee3d3,MUTED=0xffb7a99b,
        GOLD=0xffd9ad70,CYAN=0xff86d8d5,GREEN=0xff90c99a,RED=0xffdb9187,AMBER=0xffe8bc75;
    private WarehouseStyle(){}
    static void rounded(GuiGraphics g,int x,int y,int w,int h,int r,int color){
        r=Math.max(0,Math.min(r,Math.min(w,h)/2));
        if(r==0){g.fill(x,y,x+w,y+h,color);return;}
        g.fill(x,y+r,x+w,y+h-r,color);
        for(int i=0;i<r;i++){
            double dy=r-i-.5;
            int inset=Math.max(0,(int)Math.ceil(r-Math.sqrt(r*r-dy*dy)-.5));
            g.fill(x+inset,y+i,x+w-inset,y+i+1,color);
            g.fill(x+inset,y+h-i-1,x+w-inset,y+h-i,color);
        }
    }
    static void outline(GuiGraphics g,int x,int y,int w,int h,int r,int edge,int fill){
        rounded(g,x,y,w,h,r,edge);
        rounded(g,x+1,y+1,w-2,h-2,Math.max(0,r-1),fill);
    }
    static void bar(GuiGraphics g,int x,int y,int w,int h,double value,int color){
        rounded(g,x,y,w,h,h/2,INSET);
        int n=(int)Math.round(w*Math.max(0,Math.min(1,value)));
        if(n>0)rounded(g,x,y,n,h,h/2,color);
    }
}

