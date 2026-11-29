package com.artem.dryline.client;
import java.util.regex.Pattern;
/** Two projected instances of each original triangle, no geometry stage. Hardware
 * clipping handles sparse meshes; the calibrated fragment predicate partitions them.
 * HIP draws one instance through the ordinary Minecraft indexed draw path. */
public final class InstancedOptics {
 public static String vertex(String source){
  if(source.contains("gl_InstanceID"))throw new IllegalStateException("native instancing shader requires explicit integration");
  var m=Pattern.compile("\\bvoid\\s+main\\s*\\(\\s*(?:void\\s*)?\\)").matcher(source);
  if(!m.find())throw new IllegalStateException("no vertex main");
  return m.replaceFirst("void renVertexOriginalMain()")+"""

   flat out int renScopePiece;
   layout(std140) uniform RenaissanceOptics {vec4 renOptic;vec4 renRadius;vec4 renFrame;vec4 renMaskRect;vec4 renMaskGrid;vec4 renPhysical;vec4 renBasis;vec4 renBody;vec4 renShift;vec4 renCurrent;};
   void main(){
    renVertexOriginalMain();
    renScopePiece=gl_InstanceID;
    if(renOptic.x>0.5 && renScopePiece!=0)
     gl_Position.xy=renOptic.zw*gl_Position.w+(gl_Position.xy-renOptic.zw*gl_Position.w)*renOptic.y;
   }
   """;
 }
}
