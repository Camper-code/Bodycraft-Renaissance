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
    private static final Set<Integer> instancedPrograms=new HashSet<>();
    private static boolean boundInstanced;
    public static long instancedDraws;
    public static void useProgram(int id){boundInstanced=instancedPrograms.contains(id);}
    public static boolean drawElements(int type,int count,int format,long offset){
        if(mode!=4||!live||!lastWorldActive||!boundInstanced)return false;
        GL31.glDrawElementsInstanced(type,count,format,offset,2);instancedDraws++;return true;
    }
    private static int ubo,maskTexture,maskWidth,maskHeight;
    private static float maskX,maskY,maskW,maskH,maskGridW,maskGridH;
    private static boolean failed,live,ready,surfaceValid;
    private static float apertureScale=.95f;
    private static String scopeKey="";
    private static long capturedAt,previousAt;
    private static float velocityX,velocityY,capturedX,capturedY;
    private static float zoom=1,centerX,centerY,radiusX=.15f,radiusY=.24f;
    public static boolean enabled=true;
    // 0: strict matrix switch; 1: collapse source annulus to lens rim (same vertices).
    public static int mode=Integer.getInteger("renaissance.optics.vertexMode",4);
    public static long frames;
    public static boolean lastWorldActive;
    public static int diagnosticMode;
    public static int linked;
    public static float lastCenterX,lastCenterY,lastRadiusX,lastRadiusY;
    private static final Pattern MAIN=Pattern.compile("\\bvoid\\s+main\\s*\\(\\s*(?:void\\s*)?\\)");
    private static void uniform(float active) {
        float cx=centerX,cy=centerY,rx=radiusX,ry=radiusY;
        float ax=1,ay=0,bx=0,by=1,kBody=0,aspectBody=1,shearX=0,shearY=0,shiftX=0,shiftY=0,bodyActive=0;
        if(dev.fieldlens.FieldLens.active() && dev.fieldlens.FieldLens.settings().postProcessing){
            double k=dev.fieldlens.FieldLens.profile().distortion*dev.fieldlens.FieldLens.settings().optics;
            double aspect=(double)Minecraft.getInstance().getMainRenderTarget().width/Minecraft.getInstance().getMainRenderTarget().height;
            var pose=dev.fieldlens.FieldLens.RIG.pose;
            var shift=dev.fieldlens.LensGeometry.frameShift(pose,dev.fieldlens.FieldLens.settings().optics,aspect);
            bodyActive=1;kBody=(float)k;aspectBody=(float)aspect;shiftX=(float)shift.x();shiftY=(float)shift.y();
            double sx=Math.max(-4,Math.min(4,pose.roll()))*.00016;
            double sy=Math.max(-4,Math.min(4,pose.pitch()))*.00012;
            shearX=(float)sx;shearY=(float)sy;
            var c=dev.fieldlens.LensGeometry.sample(centerX,centerY,k,aspect);
            var l=dev.fieldlens.LensGeometry.sample(centerX-radiusX,centerY,k,aspect);var r=dev.fieldlens.LensGeometry.sample(centerX+radiusX,centerY,k,aspect);
            var b=dev.fieldlens.LensGeometry.sample(centerX,centerY-radiusY,k,aspect);var t=dev.fieldlens.LensGeometry.sample(centerX,centerY+radiusY,k,aspect);
            cx=(float)(c.x()+shift.x()+sx*centerY);cy=(float)(c.y()+shift.y()+sy*centerY);
            // Columns: source displacement for one physical normalized radius.
            double ux=(r.x()-l.x())*.5,uy=(r.y()-l.y())*.5;
            double vx=(t.x()-b.x())*.5+sx*radiusY,vy=(t.y()-b.y())*.5+sy*radiusY;
            rx=(float)(Math.abs(ux)+Math.abs(vx));ry=(float)(Math.abs(uy)+Math.abs(vy));
            double det=ux*vy-uy*vx;
            if(Math.abs(det)>1e-10){ax=(float)(vy*rx/det);ay=(float)(-uy*rx/det);bx=(float)(-vx*ry/det);by=(float)(ux*ry/det);}
        }
        if(ubo==0){ubo=GL15.glGenBuffers();GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER,ubo);GL15.glBufferData(GL31.GL_UNIFORM_BUFFER,160,GL15.GL_DYNAMIC_DRAW);}
        GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER,BINDING,ubo);
        GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER,ubo);
        GL15.glBufferSubData(GL31.GL_UNIFORM_BUFFER,0,new float[]{active,zoom,cx,cy,rx,ry,mode,mode>=3?apertureScale:1.15f,Minecraft.getInstance().getMainRenderTarget().width,Minecraft.getInstance().getMainRenderTarget().height,maskTexture!=0?1:0,Boolean.getBoolean("renaissance.optics.diagnostics")?1:0,maskX,maskY,maskW,maskH,maskGridW,maskGridH,contourShape(scopeKey)?1:0,0,capturedX,capturedY,radiusX,radiusY,ax,ay,bx,by,kBody,aspectBody,shearX,shearY,shiftX,shiftY,bodyActive,0,centerX,centerY,0,0});
        GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER,0);
    }
    public static void beforeLink(Shader shader) {
        if(!(shader instanceof ShaderInstance instance))return;
        String name=instance.getName();
        if(name.equals("blit_screen")||name.contains("gui")||name.contains("line")||(name.contains("scope")&&!name.contains("thermal_mask")))return;
        int original=0,replacement=0,geometry=0,originalFragment=0,fragment=0;
        try {
            int p=shader.getId();IntBuffer ids=BufferUtils.createIntBuffer(16),count=BufferUtils.createIntBuffer(1);
            GL20.glGetAttachedShaders(p,count,ids);
            for(int i=0;i<count.get(0);i++){
                int type=GL20.glGetShaderi(ids.get(i),GL20.GL_SHADER_TYPE);
                if(type==GL20.GL_VERTEX_SHADER)original=ids.get(i);
                if(type==GL20.GL_FRAGMENT_SHADER)originalFragment=ids.get(i);
            }
            if(original==0)return;
            String source=GL20.glGetShaderSource(original);
            // Veil may retain a prior injected shader. No duplicate wrappers.
            if(source.contains("renVertexOriginalMain"))return;
            String geometrySource=null;
            if(mode==4){
                source=InstancedOptics.vertex(source);
            }else if(mode==3){
                var sources=LensClipShader.make(source,GL11.glGetInteger(GL32.GL_MAX_GEOMETRY_TOTAL_OUTPUT_COMPONENTS));
                System.out.println("[VERTEX-OPTICS] clip planes "+name+"="+sources.planes()+" components="+sources.components());
                source=sources.vertex();geometrySource=sources.geometry();
            }else{
            var matcher=MAIN.matcher(source);if(!matcher.find())return;
            source=matcher.replaceFirst("void renVertexOriginalMain()");
            source+="""

                layout(std140) uniform RenaissanceOptics { vec4 renOptic; vec4 renRadius; vec4 renFrame; vec4 renMaskRect; vec4 renMaskGrid; vec4 renPhysical; vec4 renBasis; vec4 renBody; vec4 renShift; vec4 renCurrent; };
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
            if(geometry!=0||mode==4){
                if(originalFragment==0)throw new IllegalStateException("no fragment shader");
                fragment=GL20.glCreateShader(GL20.GL_FRAGMENT_SHADER);GL20.glShaderSource(fragment,LensClipShader.fragment(GL20.glGetShaderSource(originalFragment)));GL20.glCompileShader(fragment);
                if(GL20.glGetShaderi(fragment,GL20.GL_COMPILE_STATUS)==0)throw new IllegalStateException(GL20.glGetShaderInfoLog(fragment));
            }
            GL20.glDetachShader(p,original);GL20.glAttachShader(p,replacement);if(geometry!=0)GL20.glAttachShader(p,geometry);
            if(fragment!=0){GL20.glDetachShader(p,originalFragment);GL20.glAttachShader(p,fragment);}
            pending.put(shader,new int[]{original,replacement,geometry,originalFragment,fragment});
        } catch(Throwable e){failed=true;if(replacement!=0)GL20.glDeleteShader(replacement);if(geometry!=0)GL20.glDeleteShader(geometry);if(fragment!=0)GL20.glDeleteShader(fragment);System.err.println("[VERTEX-OPTICS] compile failure "+name+": "+e);}
    }
    public static void afterLink(Shader shader) {
        int[] shaders=pending.remove(shader);
        if(shaders==null){int block=GL31.glGetUniformBlockIndex(shader.getId(),"RenaissanceOptics");if(block!=-1)GL31.glUniformBlockBinding(shader.getId(),block,BINDING);return;}
        int p=shader.getId();
        if(GL20.glGetProgrami(p,GL20.GL_LINK_STATUS)==0){
            failed=true;System.err.println("[VERTEX-OPTICS] LINK FAILED "+GL20.glGetProgramInfoLog(p));
            GL20.glDetachShader(p,shaders[1]);if(shaders[2]!=0)GL20.glDetachShader(p,shaders[2]);GL20.glAttachShader(p,shaders[0]);if(shaders[4]!=0){GL20.glDetachShader(p,shaders[4]);GL20.glAttachShader(p,shaders[3]);}GL20.glLinkProgram(p);
        }else{
            int block=GL31.glGetUniformBlockIndex(p,"RenaissanceOptics");if(block!=-1)GL31.glUniformBlockBinding(p,block,BINDING);
            int sampler=GL20.glGetUniformLocation(p,"RenLensContour");if(sampler!=-1){int old=GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);GL20.glUseProgram(p);GL20.glUniform1i(sampler,15);GL20.glUseProgram(old);}
            if(ubo==0)uniform(0);linked++;if(mode==4)instancedPrograms.add(p);
            System.out.println("[VERTEX-OPTICS] linked "+((ShaderInstance)shader).getName()+(shaders[2]!=0?" single-surface local clipper":" no geometry stage"));
        }
        GL20.glDeleteShader(shaders[1]);if(shaders[2]!=0)GL20.glDeleteShader(shaders[2]);if(shaders[4]!=0)GL20.glDeleteShader(shaders[4]);
    }
    public static boolean available(){return !failed&&linked>10&&com.tacz.guns.config.client.RenderConfig.EXPERIMENTAL_SCOPE_LENS.get();}
    public static boolean optical(){
        var mc=Minecraft.getInstance();if(mc.player==null||!mc.player.isAlive()||mc.getCameraEntity()!=mc.player||!mc.options.getCameraType().isFirstPerson()||com.artem.pocketfpv.client.FpvClient.isPiloting())return false;
        var held=mc.player.getMainHandItem();var gun=IGun.getIGunOrNull(held);if(gun==null)return false;
        var id=gun.getAttachmentId(held,AttachmentType.SCOPE);if(DefaultAssets.isEmptyAttachmentId(id))id=gun.getBuiltInAttachmentId(held,AttachmentType.SCOPE);
        return TimelessAPI.getClientAttachmentIndex(id).map(i->i.isScope()).orElse(false) && !profileProperty(currentScope(),".enabled","true").equals("false");
    }
    public static void begin(Matrix4f projection){
        ready=false;lastWorldActive=false;
        if(!available()||!optical())return;
        var mc=Minecraft.getInstance();float partial=mc.getTimer().getGameTimeDeltaPartialTick(false);
        float ads=IClientPlayerGunOperator.fromLocalPlayer(mc.player).getClientAimingProgress(partial);if(ads<.02)return;
        var held=mc.player.getMainHandItem();zoom=net.minecraft.util.Mth.lerp((float)net.minecraft.util.Mth.smoothstep(ads),1,IGun.getIGunOrNull(held).getAimingZoom(held));
        String key=currentScope();
        if(!key.equals(scopeKey)){scopeKey=key;surfaceValid=false;maskTexture=0;capturedAt=previousAt=0;velocityX=velocityY=0;}
        long now=System.nanoTime();
        if(capturedAt==0||now-capturedAt>250_000_000L)surfaceValid=false;
        // Predict only one measured frame, bounded to 12% of the model radius.
        // This is not a second hand/model render; abrupt motion still has capture latency.
        float dt=capturedAt>previousAt?(float)Math.min(.05,(capturedAt-previousAt)*1e-9):0;
        centerX=capturedX+Math.max(-radiusX*.12f,Math.min(radiusX*.12f,velocityX*dt));
        centerY=capturedY+Math.max(-radiusY*.12f,Math.min(radiusY*.12f,velocityY*dt));
        apertureScale=apertureScale(scopeKey);
        if(maskWidth!=mc.getMainRenderTarget().width||maskHeight!=mc.getMainRenderTarget().height){maskTexture=0;surfaceValid=false;}
        if(maskTexture!=0){int old=GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);GL13.glActiveTexture(GL13.GL_TEXTURE0+15);GL11.glBindTexture(GL11.GL_TEXTURE_2D,maskTexture);GL13.glActiveTexture(old);}
        lastWorldActive=enabled&&surfaceValid;uniform(lastWorldActive?1:0);live=true;
    }
    public static void end(){if(!live)return;live=false;uniform(0);ready=true;frames++;}
    // No extra grading target/pass. Kept for the existing FieldLighting integration hook.
    public static void grade(Matrix4f projection){}
    public static Matrix4f thermalProjection(Matrix4f base){return base;}
    public static boolean thermalDepth(int type,int object,int level){return false;}
    public static float currentMagnification(){return ready?zoom:1;}
    public static void lens(ShaderInstance shader){
        shader.safeGetUniform("RenDiagnostics").set(Boolean.getBoolean("renaissance.optics.diagnostics")?Math.max(1,diagnosticMode):0);
        boolean fit=profileProperty(currentScope(),".lensFit","false").equals("true");
        shader.safeGetUniform("RenLensFit").set(fit?1:0);
        shader.safeGetUniform("RenLensCenter").set((capturedX+1)*.5f,(capturedY+1)*.5f);
        shader.safeGetUniform("RenLensRadius").set(radiusX*.5f,radiusY*.5f);
    } // Native ocular shading unless explicit QA probe.
    private static String currentScope(){
        var held=Minecraft.getInstance().player.getMainHandItem();var gun=IGun.getIGunOrNull(held);if(gun==null)return "";
        var id=gun.getAttachmentId(held,AttachmentType.SCOPE);if(DefaultAssets.isEmptyAttachmentId(id))id=gun.getBuiltInAttachmentId(held,AttachmentType.SCOPE);
        var attachment=gun.getAttachment(Minecraft.getInstance().level.registryAccess(),held,AttachmentType.SCOPE);
        var ai=com.tacz.guns.api.item.IAttachment.getIAttachmentOrNull(attachment);
        int index=ai==null?0:ai.getZoomNumber(attachment);
        return id.toString()+"@"+index;
    }
    private static final Properties apertureProfiles=new Properties();
    static {try(var in=GeometryOptics.class.getResourceAsStream("/assets/bodycraft/optics-apertures.properties")){if(in!=null)apertureProfiles.load(in);}catch(java.io.IOException ex){throw new ExceptionInInitializerError(ex);}}
    private static String profileProperty(String id,String suffix,String fallback){
        String v=apertureProfiles.getProperty(id+suffix);
        int at=id.lastIndexOf('@');
        if(v==null&&at>=0)v=apertureProfiles.getProperty(id.substring(0,at)+suffix);
        return v==null?fallback:v;
    }
    private static boolean contourShape(String id){return profileProperty(id,".shape","ellipse").equals("contour");}
    public static float apertureScale(String id){
        try{float v=Float.parseFloat(profileProperty(id,"",apertureProfiles.getProperty("default","0.95")));return Float.isFinite(v)?Math.max(.5f,Math.min(.995f,v)):.95f;}catch(NumberFormatException ex){return .95f;}
    }
    private static float profileOffset(String id,String field){
        try{float v=Float.parseFloat(profileProperty(id,"."+field,"0"));return Float.isFinite(v)?Math.max(-2f,Math.min(2f,v)):0;}catch(NumberFormatException ex){return 0;}
    }
    private static float profileRadius(String id,String axis){
        try{float v=Float.parseFloat(profileProperty(id,".radius"+axis,"1"));return Float.isFinite(v)?Math.max(.05f,Math.min(2f,v)):1;}catch(NumberFormatException ex){return 1;}
    }
    private static java.lang.reflect.Method[] contourMethods;
    public static void captureContour(Object lookup,int width,int height){
        if(lookup==null){maskTexture=0;return;}
        try{
            if(contourMethods==null){String[] names={"texture","x","y","width","height","mapWidth","mapHeight"};contourMethods=new java.lang.reflect.Method[names.length];for(int i=0;i<names.length;i++){contourMethods[i]=lookup.getClass().getDeclaredMethod(names[i]);contourMethods[i].setAccessible(true);}}
            float[] v=new float[7];for(int i=0;i<7;i++)v[i]=((Number)contourMethods[i].invoke(lookup)).floatValue();
            maskTexture=(int)v[0];maskX=v[1];maskY=v[2];maskW=v[3];maskH=v[4];maskGridW=v[5];maskGridH=v[6];maskWidth=width;maskHeight=height;
        }catch(ReflectiveOperationException ex){maskTexture=0;System.err.println("[VERTEX-OPTICS] contour fallback "+ex);}
    }
    public static boolean physicalMaskReady(){return maskTexture!=0;}
    /** Replace only the existing ocular shading mesh; stencil remains the physical aperture.
     * No added scene/lens draw, texture, copy, target, or screen-space magnification. */
    public static com.mojang.blaze3d.vertex.MeshData fullSurface(com.mojang.blaze3d.vertex.ByteBufferBuilder storage,Matrix4f modelView){
        if(!profileProperty(currentScope(),".lensFit","false").equals("true"))return null;
        var inverse=new Matrix4f(com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix()).mul(modelView).invert();
        var builder=new com.mojang.blaze3d.vertex.BufferBuilder(storage,com.mojang.blaze3d.vertex.VertexFormat.Mode.TRIANGLE_FAN,com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION);
        for(float[] xy:new float[][]{{-1,-1},{1,-1},{1,1},{-1,1}}){var p=new org.joml.Vector4f(xy[0],xy[1],0,1).mul(inverse);builder.addVertex(p.x/p.w,p.y/p.w,p.z/p.w);}
        return builder.buildOrThrow();
    }
    public static float opticalX,opticalY,opticalRadiusX,opticalRadiusY;
    public static void captureSurface(Matrix4f view,float x,float y,float radius){
        var m=new Matrix4f(com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix()).mul(view).mul(com.tacz.guns.client.util.FirstPersonRenderMath.viewToRender(view));
        var c=new org.joml.Vector4f(x,y,-90,1).mul(m);var r=new org.joml.Vector4f(x+radius,y,-90,1).mul(m);var t=new org.joml.Vector4f(x,y+radius,-90,1).mul(m);
        opticalX=c.x/c.w;opticalY=c.y/c.w;opticalRadiusX=Math.abs(r.x/r.w-opticalX);opticalRadiusY=Math.abs(t.y/t.w-opticalY);
    }
    private static final Map<Object,List<float[]>> boundsPoints=new WeakHashMap<>(),lensPoints=new WeakHashMap<>();
    public static void beginBounds(Object bounds){
        var mc=Minecraft.getInstance();
        if(mc.player!=null&&mc.level!=null&&profileProperty(currentScope(),".geometryFit","false").equals("true"))boundsPoints.put(bounds,new ArrayList<>());
    }
    public static void recordBounds(Object bounds,float u,float v){var list=boundsPoints.get(bounds);if(list!=null&&list.size()<8192&&Float.isFinite(u)&&Float.isFinite(v))list.add(new float[]{u*2-1,v*2-1});}
    public static void linkBounds(Object lens,Object bounds){var list=boundsPoints.remove(bounds);if(list!=null)lensPoints.put(lens,list);}
    private static float[] geometryFit(Object lens,float x,float y,float rx,float ry){
        var list=lensPoints.get(lens);if(list==null)return new float[]{x,y,rx,ry};
        float minX=Float.POSITIVE_INFINITY,minY=minX,maxX=-minX,maxY=-minX;int found=0;
        for(var p:list)if(Math.abs(p[0]-x)<rx*1.35f&&Math.abs(p[1]-y)<ry*1.35f){minX=Math.min(minX,p[0]);maxX=Math.max(maxX,p[0]);minY=Math.min(minY,p[1]);maxY=Math.max(maxY,p[1]);found++;}
        if(found<8||maxX-minX<rx||maxY-minY<ry)return new float[]{x,y,rx,ry};
        return new float[]{(minX+maxX)*.5f,(minY+maxY)*.5f,(maxX-minX)*.5f,(maxY-minY)*.5f};
    }
    private static java.lang.reflect.Field[] lensFields;
    /** Current ocular bounds are captured after the world render, for the next frame.
     * This intentional one-frame bound latency is exposed in the experimental QA report.
     */
    public static void captureLens(Object lens){
        try{
            if(lensFields==null){String[] names={"centerU","centerV","radiusU","radiusV"};lensFields=new java.lang.reflect.Field[4];for(int i=0;i<4;i++){lensFields[i]=lens.getClass().getDeclaredField(names[i]);lensFields[i].setAccessible(true);}}
            float x=lensFields[0].getFloat(lens)*2-1,y=lensFields[1].getFloat(lens)*2-1;
            float rawRx=lensFields[2].getFloat(lens)*2,rawRy=lensFields[3].getFloat(lens)*2;
            String id=currentScope();
            x+=profileOffset(id,"centerX")*rawRx;y+=profileOffset(id,"centerY")*rawRy;
            float[] fitted=geometryFit(lens,x,y,rawRx*profileRadius(id,"X"),rawRy*profileRadius(id,"Y"));
            x=fitted[0];y=fitted[1];
            long now=System.nanoTime();double dt=(now-capturedAt)*1e-9;
            velocityX=capturedAt!=0&&dt>.001&&dt<.25?(float)((x-capturedX)/dt):0;
            velocityY=capturedAt!=0&&dt>.001&&dt<.25?(float)((y-capturedY)/dt):0;
            previousAt=capturedAt;capturedAt=now;capturedX=x;capturedY=y;
            centerX=x;centerY=y;
            radiusX=fitted[2];radiusY=fitted[3];
            lastCenterX=centerX;lastCenterY=centerY;lastRadiusX=radiusX;lastRadiusY=radiusY;surfaceValid=true;
        }catch(ReflectiveOperationException e){failed=true;System.err.println("[VERTEX-OPTICS] lens bounds "+e);}
    }
    private static final Set<Integer> debugSeen=new HashSet<>();
    public static void debugProgram(){
        if(!Boolean.getBoolean("renaissance.qa")||!live||mode!=3)return;
        int p=GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);if(p==0||!debugSeen.add(p))return;
        try{var n=BufferUtils.createIntBuffer(1);var ids=BufferUtils.createIntBuffer(16);GL20.glGetAttachedShaders(p,n,ids);String fragment="",geometry="";for(int j=0;j<n.get(0);j++){int type=GL20.glGetShaderi(ids.get(j),GL20.GL_SHADER_TYPE);if(type==GL20.GL_FRAGMENT_SHADER)fragment=GL20.glGetShaderSource(ids.get(j));if(type==GL32.GL_GEOMETRY_SHADER)geometry=GL20.glGetShaderSource(ids.get(j));}
            System.out.println("[DRAW-DEBUG] program="+p+" mask="+fragment.contains("renLensFragmentMain")+" scopePiece="+geometry.contains("renScopePiece")+" live="+live+" ready="+ready);
            java.nio.file.Files.writeString(java.nio.file.Path.of("/tmp/bodycraft-fit-optics/draw-"+p+".fsh"),fragment);
        }catch(Exception ex){ex.printStackTrace();}
    }

}
