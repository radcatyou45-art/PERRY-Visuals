import pathlib

files = [
    r"mods/1.21.4/src/main/java/ru/perry/visuals/PerryVisualsClient.java",
    r"mods/1.21.11/src/main/java/ru/perry/visuals/PerryVisualsClient.java",
    r"mods/1.16.5/src/main/java/ru/perry/visuals/PerryVisualsClient.java",
]

for p in files:
    path = pathlib.Path(p)
    s = path.read_text(encoding="utf-8")
    s = s.replace(
        "private boolean configNameFocused=false, codeFocused=false;",
        "private boolean configNameFocused=false, codeFocused=false;\n        private String draggingHud=null; private double dragOffX=0, dragOffY=0;"
    )
    # add HUD drag overlay in render (before super.render)
    marker = "            ctx.getMatrices().pop();\n            super.render(ctx,mouseX,mouseY,delta);"
    if marker not in s:
        marker = "            ctx.pop();\n            super.render(ctx,mouseX,mouseY,delta);"
    overlay = """            if(tab==1 && search.isEmpty()) renderHudDragOverlay(ctx,mouseX,mouseY,l,t,w,h);
"""
    if marker in s:
        s = s.replace(marker, overlay + marker, 1)
    # add method before drawBtn
    hook = "        private void drawBtn("
    if hook in s:
        s = s.replace(hook, """        private void renderHudDragOverlay(DrawContext ctx,int mouseX,int mouseY,int l,int t,int w,int h){
            // draw draggable outlines around HUD widgets on the game screen
            drawHudOutline(ctx,"Watermark",settings.hudWatermarkX,settings.hudWatermarkY,110,14);
            drawHudOutline(ctx,"Keystrokes",settings.hudKeystrokesX,settings.hudKeystrokesY,52,66);
            drawHudOutline(ctx,"Potion HUD",settings.hudPotionX,settings.hudPotionY,110,42);
            drawHudOutline(ctx,"Coordinates",settings.hudCoordsX,settings.hudCoordsY,120,14);
            drawHudOutline(ctx,"Armor HUD",settings.hudArmorX,settings.hudArmorY,72,20);
            drawHudOutline(ctx,"Target HUD",settings.hudTargetX,settings.hudTargetY,130,44);
        }
        private void drawHudOutline(DrawContext ctx,String name,int x,int y,int w,int h){
            boolean active=name.equals(draggingHud);
            fillRoundBorder(ctx,x-2,y-2,x+w+2,y+h+2,5,0x3315171E,active?0xFFFFCA28:0x55FFCA28);
            MC.textRenderer.drawWithShadow(ctx,name,x,y-11,0xFFFFCA28,false);
        }
""" + hook, 1)
    # mouseClicked: handle HUD drag when tab==1 and outside panel
    mc_hook = "            int contentTop=t+86, contentBottom=t+h-16; if(!in(mx,my,l+16,contentTop,l+w-16,contentBottom)) return super.mouseClicked(mouseX,mouseY,button);"
    if mc_hook in s:
        s = s.replace(mc_hook, """            if(tab==1 && search.isEmpty() && button==0 && !in(mx,my,l,t,l+w,t+h)){
                int[][] boxes={{settings.hudWatermarkX,settings.hudWatermarkY,110,14},{settings.hudKeystrokesX,settings.hudKeystrokesY,52,66},{settings.hudPotionX,settings.hudPotionY,110,42},{settings.hudCoordsX,settings.hudCoordsY,120,14},{settings.hudArmorX,settings.hudArmorY,72,20},{settings.hudTargetX,settings.hudTargetY,130,44}};
                String[] names={"Watermark","Keystrokes","Potion HUD","Coordinates","Armor HUD","Target HUD"};
                for(int i=0;i<names.length;i++){ if(in(mx,my,boxes[i][0]-4,boxes[i][1]-14,boxes[i][0]+boxes[i][2]+4,boxes[i][1]+boxes[i][3]+4)){ draggingHud=names[i]; dragOffX=mx-boxes[i][0]; dragOffY=my-boxes[i][1]; return true; } }
            }
""" + mc_hook, 1)
    # mouseDragged: update HUD positions
    md_hook = "@Override public boolean mouseDragged(double mouseX,double mouseY,int button,double dx,double dy){ if(button!=0) return super.mouseDragged(mouseX,mouseY,button,dx,dy);"
    if md_hook in s:
        s = s.replace(md_hook, md_hook + "\n            if(draggingHud!=null){ int nx=(int)(mouseX-dragOffX), ny=(int)(mouseY-dragOffY); switch(draggingHud){case\"Watermark\":settings.hudWatermarkX=nx;settings.hudWatermarkY=ny;break;case\"Keystrokes\":settings.hudKeystrokesX=nx;settings.hudKeystrokesY=ny;break;case\"Potion HUD\":settings.hudPotionX=nx;settings.hudPotionY=ny;break;case\"Coordinates\":settings.hudCoordsX=nx;settings.hudCoordsY=ny;break;case\"Armor HUD\":settings.hudArmorX=nx;settings.hudArmorY=ny;break;case\"Target HUD\":settings.hudTargetX=nx;settings.hudTargetY=ny;break;} settings.save(); return true; }", 1)
    # mouseReleased to stop dragging
    rel_hook = "@Override public boolean mouseScrolled("
    if rel_hook in s:
        s = s.replace(rel_hook, "@Override public boolean mouseReleased(double mouseX,double mouseY,int button){ if(draggingHud!=null){ draggingHud=null; return true; } return super.mouseReleased(mouseX,mouseY,button); }\n        " + rel_hook, 1)
    path.write_text(s, encoding="utf-8")
    print("patched", p)
