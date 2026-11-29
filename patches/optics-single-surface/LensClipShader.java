package com.artem.dryline.client;

import java.util.*;
import java.util.regex.*;

/** Homogeneous polygon partition, one output surface. Each original triangle's
 * visible pieces are emitted only in their respective disjoint screen regions.
 * Coarse convex partitions bracket the actual ocular circle. A flat piece flag
 * lets the fragment shader enforce complementary fitted coverage with discard, without alpha.
 */
public final class LensClipShader {
 public record Sources(String vertex,String geometry,int components,int planes){}
 public static Sources make(String vertex){return make(vertex,1024);}
 public static Sources make(String vertex,int outputBudget){
  var vars=new ArrayList<String[]>();
  var m=Pattern.compile("(?m)^\\s*((?:flat|noperspective|smooth)\\s+)?out\\s+(float|int|vec[234]|ivec[234])\\s+(\\w+)\\s*;").matcher(vertex);
  int components=5;
  while(m.find()){
   String type=m.group(2);int width=type.equals("int")||type.equals("float")?1:Integer.parseInt(type.substring(type.length()-1));components+=width;
   vars.add(new String[]{m.group(1)==null?"":m.group(1),type,m.group(3)});
  }
  int planes=4;if(components*10>outputBudget)throw new IllegalStateException("insufficient clip output budget "+components);
  StringBuilder g=new StringBuilder("#version 150\nlayout(triangles) in;layout(triangle_strip,max_vertices=43) out;\nlayout(std140) uniform RenaissanceOptics {vec4 renOptic;vec4 renRadius;vec4 renFrame;vec4 renMaskRect;vec4 renMaskGrid;vec4 renPhysical;vec4 renBasis;vec4 renBody;vec4 renShift;vec4 renCurrent;};\nflat out int renScopePiece;int currentPiece=0;float cutSupport;\n");
  for(var v:vars){vertex=vertex.replaceAll("\\b"+v[2]+"\\b","renIn_"+v[2]);g.append(v[0]+"in "+v[1]+" renIn_"+v[2]+"[];"+v[0]+"out "+v[1]+" "+v[2]+";\n");}
  g.append("struct V {vec4 p;\n");for(var v:vars)g.append(v[1]+" "+v[2]+";\n");g.append("};\nV a[12];V b[12];V c[12];\nV interpolateV(V x,V y,float t){V v;v.p=mix(x.p,y.p,t);\n");
  for(var v:vars){String expr=v[0].contains("flat")||v[1].contains("int")||v[1].startsWith("ivec")?"x."+v[2]:"mix(x."+v[2]+",y."+v[2]+",t)";if(v[0].contains("noperspective"))expr="mix(x."+v[2]+",y."+v[2]+",t*y.p.w/v.p.w)";g.append("v."+v[2]+"="+expr+";\n");}
  g.append("return v;}\nvoid emitV(V v){gl_Position=v.p;renScopePiece=currentPiece;\n");for(var v:vars)g.append(v[2]+"=v."+v[2]+";\n");g.append("EmitVertex();}\n");
  g.append("""
   // Zig-zag strip triangulates a convex polygon without duplicating fan vertices.
   void emitB(int n){if(n<3)return;int lo=0;int hi=n-1;emitV(b[lo++]);while(lo<=hi){emitV(b[lo++]);if(lo<=hi)emitV(b[hi--]);}EndPrimitive();}
   vec2 planeNormal(int j){float t=6.28318530718*float(j)/8.0;return vec2(cos(t),sin(t));}
   float distancePlane(V v,int j){return cutSupport*v.p.w-dot((v.p.xy-renOptic.zw*v.p.w)/renRadius.xy,planeNormal(j));}
   void initTriangle(bool magnified){for(int i=0;i<3;i++){a[i].p=gl_in[i].gl_Position;if(magnified)a[i].p.xy=renOptic.zw*a[i].p.w+(a[i].p.xy-renOptic.zw*a[i].p.w)*renOptic.y;
   """);
  for(var v:vars)g.append("a[i]."+v[2]+"=renIn_"+v[2]+"["+(v[0].contains("flat")?"2":"i")+"];\n");
  g.append("""
   }}
   void main(){
    currentPiece=0;cutSupport=1.02;initTriangle(false);
    // Normal geometry stays available everywhere it might be revealed by the
    // physical aperture's per-pixel mask. Outside the guard box it emits once.
    if(renOptic.x<0.5){for(int i=0;i<3;i++)emitV(a[i]);EndPrimitive();return;}
    bool farOutside=false;
    for(int j=0;j<8;j++)if(distancePlane(a[0],j)<0.0&&distancePlane(a[1],j)<0.0&&distancePlane(a[2],j)<0.0)farOutside=true;
    for(int i=0;i<3;i++)emitV(a[i]);EndPrimitive();
    if(farOutside)return;
    currentPiece=1;initTriangle(true);int count=3;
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
  String geometry=g.toString().replace("max_vertices=43","max_vertices=10").replace("j<8","j<"+planes).replace("/8.0","/"+planes+".0");
  return new Sources(vertex,geometry,components,planes);
 }
 public static String fragment(String source){
  if(source.contains("renLensFragmentMain"))return source;
  var m=Pattern.compile("\\bvoid\\s+main\\s*\\(\\s*(?:void\\s*)?\\)").matcher(source);
  if(!m.find())throw new IllegalStateException("no fragment main");
  var output=Pattern.compile("(?m)^\\s*out\\s+vec4\\s+(\\w+)\\s*;").matcher(source);
  String diagnostic=output.find()?"if(renOptic.x>0.5&&renFrame.w>0.5) "+output.group(1)+"=renScopePiece!=0?vec4(1,0,1,1):vec4(0,1,1,1);":"";
  return (m.replaceFirst("void renLensFragmentMain()")+"""

   flat in int renScopePiece;
   layout(std140) uniform RenaissanceOptics {vec4 renOptic;vec4 renRadius;vec4 renFrame;vec4 renMaskRect;vec4 renMaskGrid;vec4 renPhysical;vec4 renBasis;vec4 renBody;vec4 renShift;vec4 renCurrent;};
   uniform sampler2D RenLensContour;
   vec2 recordedDisplay(vec2 source){
    float k=clamp(renBody.x,0.0,0.58),aspect=max(.1,renBody.y);
    vec2 result=source-renShift.xy;
    for(int shutter=0;shutter<2;shutter++){
     vec2 v=source-renShift.xy-renBody.zw*result.y;
     float r=(v.x*v.x*aspect*aspect+v.y*v.y)/(aspect*aspect+1.0);
     float a=1.0-1.18*k,b=k*r,c=k*.18*r*r,f=1.0/a;
     for(int j=0;j<5;j++){float f2=f*f;f-=(a*f+b*f2+c*f2*f2-1.0)/(a+2.0*b*f+4.0*c*f2*f);}
     result=v*f;
    }
    return result;
   }
   bool physicalLens(){
    vec2 q=(gl_FragCoord.xy/renFrame.xy*2.0-1.0-renOptic.zw)/renRadius.xy;
    if(any(greaterThan(abs(q),vec2(1.08))))return false;
    q=renShift.z>0.5?(recordedDisplay(gl_FragCoord.xy/renFrame.xy*2.0-1.0)-renCurrent.xy)/renPhysical.zw:mat2(renBasis.xy,renBasis.zw)*q;
    if((renMaskGrid.z<0.5||renFrame.z<0.5)&&dot(q,q)>renRadius.w*renRadius.w)return false;
    if(renMaskGrid.z>0.5&&renFrame.z>0.5)q/=max(renRadius.w,0.01);
    if(renFrame.z<0.5)return true;
    vec2 physical=(renPhysical.xy+q*renPhysical.zw+1.0)*0.5*renFrame.xy;
    vec2 pos=physical-renMaskRect.xy;
    if(any(lessThan(pos,vec2(0.0)))||any(greaterThanEqual(pos,renMaskRect.zw)))return false;
    vec2 cellSize=renMaskRect.zw/renMaskGrid.xy;
    ivec2 cell=ivec2(clamp(floor(pos/cellSize),vec2(0.0),renMaskGrid.xy-1.0));
    vec4 bytes=floor(texelFetch(RenLensContour,cell,0)*255.0+0.5);
    vec2 seed=vec2(bytes.r*256.0+bytes.g,bytes.b*256.0+bytes.a)-1.0;
    return seed.x<0.0||length(seed-vec2(cell))>1.0;
   }
   void main(){
    if(renOptic.x>0.5){
     bool inLens=physicalLens();
     if((renScopePiece!=0)!=inLens)discard;
    }
    renLensFragmentMain();
    REN_DIAGNOSTIC
   }
   """).replace("REN_DIAGNOSTIC",diagnostic);
 }

}
