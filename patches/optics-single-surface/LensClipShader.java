package com.artem.dryline.client;

import java.util.*;
import java.util.regex.*;

/** Homogeneous polygon partition, one output surface. Each original triangle's
 * visible pieces are emitted only in their respective disjoint screen regions.
 * Lens boundary is an octagon circumscribing the ocular circle; corners hide
 * behind the opaque scope housing. This is NOT an exact circular clipper.
 */
public final class LensClipShader {
 public record Sources(String vertex,String geometry,int components,int planes){}
 public static Sources make(String vertex){return make(vertex,1024);}
 public static Sources make(String vertex,int outputBudget){
  var vars=new ArrayList<String[]>();
  var m=Pattern.compile("(?m)^\\s*((?:flat|noperspective|smooth)\\s+)?out\\s+(float|int|vec[234]|ivec[234])\\s+(\\w+)\\s*;").matcher(vertex);
  int components=4;
  while(m.find()){
   String type=m.group(2);int width=type.equals("int")||type.equals("float")?1:Integer.parseInt(type.substring(type.length()-1));components+=width;
   vars.add(new String[]{m.group(1)==null?"":m.group(1),type,m.group(3)});
  }
  int planes=Math.min(8,(outputBudget/components-3)/5);if(planes<4)throw new IllegalStateException("insufficient clip output budget "+components);
  StringBuilder g=new StringBuilder("#version 150\nlayout(triangles) in;layout(triangle_strip,max_vertices=43) out;\nlayout(std140) uniform RenaissanceOptics {vec4 renOptic;vec4 renRadius;};\n");
  for(var v:vars){vertex=vertex.replaceAll("\\b"+v[2]+"\\b","renIn_"+v[2]);g.append(v[0]+"in "+v[1]+" renIn_"+v[2]+"[];"+v[0]+"out "+v[1]+" "+v[2]+";\n");}
  g.append("struct V {vec4 p;\n");for(var v:vars)g.append(v[1]+" "+v[2]+";\n");g.append("};\nV a[12];V b[12];V c[12];\nV interpolateV(V x,V y,float t){V v;v.p=mix(x.p,y.p,t);\n");
  for(var v:vars){String expr=v[0].contains("flat")||v[1].contains("int")||v[1].startsWith("ivec")?"x."+v[2]:"mix(x."+v[2]+",y."+v[2]+",t)";if(v[0].contains("noperspective"))expr="mix(x."+v[2]+",y."+v[2]+",t*y.p.w/v.p.w)";g.append("v."+v[2]+"="+expr+";\n");}
  g.append("return v;}\nvoid emitV(V v){gl_Position=v.p;\n");for(var v:vars)g.append(v[2]+"=v."+v[2]+";\n");g.append("EmitVertex();}\n");
  g.append("""
   // Zig-zag strip triangulates a convex polygon without duplicating fan vertices.
   void emitB(int n){if(n<3)return;int lo=0;int hi=n-1;emitV(b[lo++]);while(lo<=hi){emitV(b[lo++]);if(lo<=hi)emitV(b[hi--]);}EndPrimitive();}
   vec2 planeNormal(int j){float t=6.28318530718*float(j)/8.0;return vec2(cos(t),sin(t));}
   float distancePlane(V v,int j){return renRadius.w*v.p.w-dot((v.p.xy-renOptic.zw*v.p.w)/renRadius.xy,planeNormal(j));}
   void initTriangle(bool magnified){for(int i=0;i<3;i++){a[i].p=gl_in[i].gl_Position;if(magnified)a[i].p.xy=renOptic.zw*a[i].p.w+(a[i].p.xy-renOptic.zw*a[i].p.w)*renOptic.y;
   """);
  for(var v:vars)g.append("a[i]."+v[2]+"=renIn_"+v[2]+"["+(v[0].contains("flat")?"2":"i")+"];\n");
  g.append("""
   }}
   void main(){
    initTriangle(false);
    if(renOptic.x<0.5){for(int i=0;i<3;i++)emitV(a[i]);EndPrimitive();return;}
    // Far outside the lens: unchanged triangle, no clipping loop or duplication.
    for(int j=0;j<8;j++){if(distancePlane(a[0],j)<0.0&&distancePlane(a[1],j)<0.0&&distancePlane(a[2],j)<0.0){for(int i=0;i<3;i++)emitV(a[i]);EndPrimitive();return;}}
    initTriangle(true);bool entirelyInside=true;
    for(int j=0;j<8;j++)for(int i=0;i<3;i++)if(distancePlane(a[i],j)<0.0)entirelyInside=false;
    if(entirelyInside){for(int i=0;i<3;i++)emitV(a[i]);EndPrimitive();return;}
    // Original projection: subtract the convex lens polygon, emit outside pieces.
    initTriangle(false);int count=3;
    for(int j=0;j<8;j++){
     if(count<3)break;int ni=0;int no=0;V prev=a[count-1];float dp=distancePlane(prev,j);
     for(int i=0;i<12;i++){if(i>=count)break;V cur=a[i];float dc=distancePlane(cur,j);bool ip=dp>=0.0;bool ic=dc>=0.0;
      if(ip!=ic){V v=interpolateV(prev,cur,dp/(dp-dc));c[ni++]=v;b[no++]=v;}
      if(ic)c[ni++]=cur;else b[no++]=cur;prev=cur;dp=dc;
     }
     emitB(no);count=ni;for(int i=0;i<12;i++){if(i>=count)break;a[i]=c[i];}
    }
    // Scope projection: intersect with the SAME screen polygon; no overlapping
    // background region, no array layer or second world draw.
    initTriangle(true);count=3;
    for(int j=0;j<8;j++){
     if(count<3)break;int ni=0;V prev=a[count-1];float dp=distancePlane(prev,j);
     for(int i=0;i<12;i++){if(i>=count)break;V cur=a[i];float dc=distancePlane(cur,j);bool ip=dp>=0.0;bool ic=dc>=0.0;
      if(ip!=ic)c[ni++]=interpolateV(prev,cur,dp/(dp-dc));if(ic)c[ni++]=cur;prev=cur;dp=dc;
     }
     count=ni;for(int i=0;i<12;i++){if(i>=count)break;a[i]=c[i];}
    }
    for(int i=0;i<12;i++){if(i>=count)break;b[i]=a[i];}emitB(count);
   }
   """);
  String geometry=g.toString().replace("max_vertices=43","max_vertices="+(planes*5+3)).replace("j<8","j<"+planes).replace("/8.0","/"+planes+".0");
  return new Sources(vertex,geometry,components,planes);
 }
}
