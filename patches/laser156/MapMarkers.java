package net.campstudio.renaissance;

/** Semantic map ink; never changes discovery, collision, or terrain classification. */
public final class MapMarkers {
    private MapMarkers() {}
    public static int miniColor(int rgba,int kind){return kind==8?0xff888888:rgba;}
    public static int color(int original, byte[] cells, int width, int x, int z) {
        int kind=cells[x+z*width];
        if(kind==0)return original; // no new information through fog
        if(kind==7)return 0xffffffff;
        if(kind==8)return 0xff888888;
        // One map-texture pixel in every direction, clipped at bounds.
        for(int dz=-1;dz<=1;dz++) for(int dx=-1;dx<=1;dx++) {
            if(Math.abs(dx)+Math.abs(dz)!=1)continue;
            int nx=x+dx,nz=z+dz;
            if(nx<0||nz<0||nx>=width||nz>=cells.length/width)continue;
            int other=cells[nx+nz*width];
            if(other==7)return 0xffffffff;
        }
        if(kind==4||kind==5)return 0xff40e0d0;
        if(kind==6)return 0xff667a6d; // same ink as normal FLOOR, no height highlight
        return original;
    }
}
