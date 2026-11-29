package com.artem.dryline.client;

import com.mojang.blaze3d.shaders.Shader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.*;
import java.nio.IntBuffer;
import java.util.*;
import java.util.regex.Pattern;

/** Experimental single-surface lens warp. Modes0-2 are vertex-only; mode3 uses
 * local polygon clipping. No new framebuffer, blit or scene pass.
 * Reuses the stable integration symbol names; does not reuse its layered implementation.
 */
public final class GeometryOptics {
    private static final int BINDING=15;
    private static final Map<Shader,int[]> pending=new WeakHashMap<>();
    private static int ubo;
    private static boolean failed,live,ready;
    private static float zoom=1,centerX,centerY,radiusX=.15f,radiusY=.24f;
    public static boolean enabled=true;
    // 0: strict matrix switch; 1: collapse source annulus to lens rim (same vertices).
    public static int mode=Integer.getInteger("renaissance.optics.vertexMode",0);
    public static long frames;
    public static int linked;
    public static float lastCenterX,lastCenterY,lastRadiusX,lastRadiusY;
    private static final Pattern MAIN=Pattern.compile("\\bvoid\\s+main\\s*\\(\\s*(?:void\\s*)?\\)");
    private static void uniform(float active) {
        if(ubo==0){ubo=GL15.glGenBuffers();GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER,ubo);GL15.glBufferData(GL31.GL_UNIFORM_BUFFER,32,GL15.GL_DYNAMIC_DRAW);}
        GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER,BINDING,ubo);
        GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER,ubo);
        GL15.glBufferSubData(GL31.GL_UNIFORM_BUFFER,0,new float[]{active,zoom,centerX,centerY,radiusX,radiusY,mode,mode==3?1.02f:1.15f});
        GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER,0);
    }
    public static void beforeLink(Shader shader) {
        if(!(shader instanceof ShaderInstance instance))return;
        String name=instance.getName();
        if(name.equals("blit_screen")||name.contains("gui")||name.contains("line")||(name.contains("scope")&&!name.contains("thermal_mask")))return;
        int original=0,replacement=0,geometry=0;
        try {
            int p=shader.getId();IntBuffer ids=BufferUtils.createIntBuffer(16),count=BufferUtils.createIntBuffer(1);
            GL20.glGetAttachedShaders(p,count,ids);
            for(int i=0;i<count.get(0);i++)if(GL20.glGetShaderi(ids.get(i),GL20.GL_SHADER_TYPE)==GL20.GL_VERTEX_SHADER)original=ids.get(i);
            if(original==0)return;
            String source=GL20.glGetShaderSource(original);
            // Veil may retain a prior injected shader. No duplicate wrappers.
            if(source.contains("renVertexOriginalMain"))return;
            String geometrySource=null;
            if(mode==3){
                var sources=LensClipShader.make(source,GL11.glGetInteger(GL32.GL_MAX_GEOMETRY_TOTAL_OUTPUT_COMPONENTS));
                System.out.println("[VERTEX-OPTICS] clip planes "+name+"="+sources.planes()+" components="+sources.components());
                source=sources.vertex();geometrySource=sources.geometry();
            }else{
            var matcher=MAIN.matcher(source);if(!matcher.find())return;
            source=matcher.replaceFirst("void renVertexOriginalMain()");
            source+="""

                layout(std140) uniform RenaissanceOptics { vec4 renOptic; vec4 renRadius; };
                void main() {
                    renVertexOriginalMain();
                    if (renOptic.x < 0.5 || gl_Position.w <= 0.0001) return;
                    vec2 n = gl_Position.xy / gl_Position.w;
                    vec2 r = max(renRadius.xy, vec2(0.00001));
                    vec2 d = n - renOptic.zw;
                    vec2 scoped = d * renOptic.y;
                    vec2 q = scoped / r;
                    if (dot(q,q) <= 1.0) {
                        gl_Position.xy = (renOptic.zw + scoped) * gl_Position.w;
                    } else if (renRadius.z > 1.5) {
                        float radial = length(d / r);
                        float outer = renRadius.w;
                        if (radial < outer) {
                            float mapped = 1.0 + (radial-1.0/renOptic.y)*(outer-1.0)/(outer-1.0/renOptic.y);
                            gl_Position.xy = (renOptic.zw + d * mapped / max(radial,0.00001)) * gl_Position.w;
                        }
                    } else if (renRadius.z > 0.5) {
                        float radial = length(d / r);
                        if (radial < 1.0) gl_Position.xy = (renOptic.zw + d / max(radial,0.00001)) * gl_Position.w;
                    }
                }
                """;
            }
            replacement=GL20.glCreateShader(GL20.GL_VERTEX_SHADER);GL20.glShaderSource(replacement,source);GL20.glCompileShader(replacement);
            if(GL20.glGetShaderi(replacement,GL20.GL_COMPILE_STATUS)==0)throw new IllegalStateException(GL20.glGetShaderInfoLog(replacement));
            if(geometrySource!=null){geometry=GL20.glCreateShader(GL32.GL_GEOMETRY_SHADER);GL20.glShaderSource(geometry,geometrySource);GL20.glCompileShader(geometry);if(GL20.glGetShaderi(geometry,GL20.GL_COMPILE_STATUS)==0)throw new IllegalStateException(GL20.glGetShaderInfoLog(geometry));}
            GL20.glDetachShader(p,original);GL20.glAttachShader(p,replacement);if(geometry!=0)GL20.glAttachShader(p,geometry);
            pending.put(shader,new int[]{original,replacement,geometry});
        } catch(Throwable e){failed=true;if(replacement!=0)GL20.glDeleteShader(replacement);if(geometry!=0)GL20.glDeleteShader(geometry);System.err.println("[VERTEX-OPTICS] compile failure "+name+": "+e);}
    }
    public static void afterLink(Shader shader) {
        int[] shaders=pending.remove(shader);
        if(shaders==null){int block=GL31.glGetUniformBlockIndex(shader.getId(),"RenaissanceOptics");if(block!=-1)GL31.glUniformBlockBinding(shader.getId(),block,BINDING);return;}
        int p=shader.getId();
        if(GL20.glGetProgrami(p,GL20.GL_LINK_STATUS)==0){
            failed=true;System.err.println("[VERTEX-OPTICS] LINK FAILED "+GL20.glGetProgramInfoLog(p));
            GL20.glDetachShader(p,shaders[1]);if(shaders[2]!=0)GL20.glDetachShader(p,shaders[2]);GL20.glAttachShader(p,shaders[0]);GL20.glLinkProgram(p);
        }else{
            int block=GL31.glGetUniformBlockIndex(p,"RenaissanceOptics");if(block!=-1)GL31.glUniformBlockBinding(p,block,BINDING);
            if(ubo==0)uniform(0);linked++;
            System.out.println("[VERTEX-OPTICS] linked "+((ShaderInstance)shader).getName()+(shaders[2]!=0?" single-surface local clipper":" no geometry stage"));
        }
        GL20.glDeleteShader(shaders[1]);if(shaders[2]!=0)GL20.glDeleteShader(shaders[2]);
    }
    public static boolean available(){return !failed&&linked>10&&com.tacz.guns.config.client.RenderConfig.EXPERIMENTAL_SCOPE_LENS.get();}
    public static boolean optical(){
        var mc=Minecraft.getInstance();if(mc.player==null||!mc.player.isAlive()||mc.getCameraEntity()!=mc.player||!mc.options.getCameraType().isFirstPerson()||com.artem.pocketfpv.client.FpvClient.isPiloting())return false;
        var held=mc.player.getMainHandItem();var gun=IGun.getIGunOrNull(held);if(gun==null)return false;
        var id=gun.getAttachmentId(held,AttachmentType.SCOPE);if(DefaultAssets.isEmptyAttachmentId(id))id=gun.getBuiltInAttachmentId(held,AttachmentType.SCOPE);
        return TimelessAPI.getClientAttachmentIndex(id).map(i->i.isScope()).orElse(false);
    }
    public static void begin(Matrix4f projection){
        ready=false;
        if(!available()||!optical())return;
        var mc=Minecraft.getInstance();float partial=mc.getTimer().getGameTimeDeltaPartialTick(false);
        float ads=IClientPlayerGunOperator.fromLocalPlayer(mc.player).getClientAimingProgress(partial);if(ads<.02)return;
        var held=mc.player.getMainHandItem();zoom=net.minecraft.util.Mth.lerp((float)net.minecraft.util.Mth.smoothstep(ads),1,IGun.getIGunOrNull(held).getAimingZoom(held));
        uniform(enabled?1:0);live=true;
    }
    public static void end(){if(!live)return;live=false;uniform(0);ready=true;frames++;}
    // No extra grading target/pass. Kept for the existing FieldLighting integration hook.
    public static void grade(Matrix4f projection){}
    public static Matrix4f thermalProjection(Matrix4f base){return base;}
    public static boolean thermalDepth(int type,int object,int level){return false;}
    public static float currentMagnification(){return ready?zoom:1;}
    public static void lens(ShaderInstance shader){}
    private static java.lang.reflect.Field[] lensFields;
    /** Current ocular bounds are captured after the world render, for the next frame.
     * This intentional one-frame bound latency is exposed in the experimental QA report.
     */
    public static void captureLens(Object lens){
        try{
            if(lensFields==null){String[] names={"centerU","centerV","radiusU","radiusV"};lensFields=new java.lang.reflect.Field[4];for(int i=0;i<4;i++){lensFields[i]=lens.getClass().getDeclaredField(names[i]);lensFields[i].setAccessible(true);}}
            centerX=lensFields[0].getFloat(lens)*2-1;centerY=lensFields[1].getFloat(lens)*2-1;
            radiusX=lensFields[2].getFloat(lens)*2;radiusY=lensFields[3].getFloat(lens)*2;
            lastCenterX=centerX;lastCenterY=centerY;lastRadiusX=radiusX;lastRadiusY=radiusY;
        }catch(ReflectiveOperationException e){failed=true;System.err.println("[VERTEX-OPTICS] lens bounds "+e);}
    }
}
