package com.artem.dryline.client;
import java.util.*;import net.minecraft.client.Minecraft;import net.minecraft.client.gui.GuiGraphics;import net.minecraft.client.gui.screens.Screen;import net.neoforged.neoforge.network.PacketDistributor;import net.campstudio.renaissance.QolMod;
/** In-place OperationsScreen page: preserves the same held tablet/device and input projection. */
public final class QolTabletPage {
 private record State(int flags,boolean host){}
 private static final Map<Object,State> pages=new WeakHashMap<>();
 private static void rebuild(Object screen){try{var m=Screen.class.getDeclaredMethod("rebuildWidgets");m.setAccessible(true);m.invoke(screen);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}
 public static void entry(Object screen){var s=(TabletScreen)screen;s.control(66,238,422,20,TabletScreen.styled("Quality of Life"),false,b->{pages.put(screen,new State(QolClient.flags,QolClient.host()));rebuild(screen);});}
 public static boolean arrange(Object screen){if(!pages.containsKey(screen))return false;var s=(TabletScreen)screen;pages.put(screen,new State(QolClient.flags,QolClient.host()));s.control(66,78,102,18,TabletScreen.styled("< Settings"),false,b->{pages.remove(screen);rebuild(screen);});String[] names={"Hitmarkers","Enemy outlines (red)","Heading-up minimap","Show unvisited rooms","Exit direction arrow"};for(int i=0;i<5;i++){int bit=1<<i;var b=s.control(66,112+i*27,422,22,TabletScreen.styled(((QolClient.flags&bit)!=0?"[x] ":"[ ] ")+names[i]),(QolClient.flags&bit)!=0,button->{if(QolClient.host())PacketDistributor.sendToServer(new QolMod.Change(QolClient.flags^bit));});b.active=QolClient.host();}return true;}
 public static boolean display(Object screen,GuiGraphics g){if(!pages.containsKey(screen))return false;var s=(TabletScreen)screen;s.draw(g,TabletScreen.styled("Quality of Life"),186,83,1f,0xff91ecaa);s.draw(g,TabletScreen.styled(QolClient.host()?"Host settings - apply to everyone":"Controlled by the host"),66,251,.82f,0xffa2b8aa);return true;}
 public static void tick(Object screen){var old=pages.get(screen);if(old!=null&&(old.flags!=QolClient.flags||old.host!=QolClient.host()))rebuild(screen);}
 public static void reset(Object screen){if(pages.remove(screen)!=null)rebuild(screen);}
 public static boolean key(Object screen,int key){if(key==256&&pages.containsKey(screen)){reset(screen);return true;}return false;}
}
