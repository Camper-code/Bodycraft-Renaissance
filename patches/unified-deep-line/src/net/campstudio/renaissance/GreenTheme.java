package net.campstudio.renaissance;

import java.lang.reflect.Method;

/** Recolour only the logo's red ink; retain its original alpha/shape and neutral ink. */
public final class GreenTheme {
    private GreenTheme() {}
    public static void logo(Object image) {
        try {
            Class<?> c = image.getClass();
            Method width=c.getMethod("getWidth"), height=c.getMethod("getHeight");
            Method read=c.getMethod("getPixelRGBA",int.class,int.class);
            Method write=c.getMethod("setPixelRGBA",int.class,int.class,int.class);
            for(int y=0;y<(int)height.invoke(image);y++) for(int x=0;x<(int)width.invoke(image);x++) {
                int abgr=(int)read.invoke(image,x,y);
                int r=abgr&255,g=abgr>>>8&255,b=abgr>>>16&255;
                if(r>g*1.12 && r>b*1.08)
                    write.invoke(image,x,y,(abgr&0xff000000)|(Math.max(b,(int)(r*.58))<<16)|(r<<8)|g);
            }
        } catch(ReflectiveOperationException e) {throw new IllegalStateException("Logo palette adapter mismatch",e);}
    }
}
