import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.*;
import org.lwjgl.BufferUtils;
import java.nio.*;
import java.nio.file.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

/** Actual GPU counterexample: a large textured wall covering the entire lens.
 * Candidate: one glDrawArrays, one 2D target, unchanged vertices/triangles.
 * Reference draws are isolated validation, never part of the candidate frame.
 */
public final class SingleSurfaceProof {
    static final int W=512;
    static int shader(int type,String code) {
        int s=GL20.glCreateShader(type); GL20.glShaderSource(s,code); GL20.glCompileShader(s);
        if(GL20.glGetShaderi(s,GL20.GL_COMPILE_STATUS)==0)throw new AssertionError(GL20.glGetShaderInfoLog(s));
        return s;
    }
    static int program(String vs) {
        String fs="#version 150\nin vec2 worldUv;out vec4 fragColor;void main(){float a=step(0.5,fract((worldUv.x+1.0)*30.0));float b=step(0.5,fract((worldUv.y+1.0)*30.0));fragColor=vec4(vec3(abs(a-b)),1.0);}";
        int p=GL20.glCreateProgram();GL20.glAttachShader(p,shader(GL20.GL_VERTEX_SHADER,vs));GL20.glAttachShader(p,shader(GL20.GL_FRAGMENT_SHADER,fs));GL20.glBindAttribLocation(p,0,"Position");GL20.glLinkProgram(p);
        if(GL20.glGetProgrami(p,GL20.GL_LINK_STATUS)==0)throw new AssertionError(GL20.glGetProgramInfoLog(p));
        return p;
    }
    static byte[] draw(int p,int count,Path path) throws Exception {
        GL20.glUseProgram(p);GL20.glUniform1f(GL20.glGetUniformLocation(p,"Zoom"),10);GL20.glUniform1f(GL20.glGetUniformLocation(p,"LensRadius"),.4f);
        GL11.glClearColor(1,0,1,1);GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        GL11.glDrawArrays(GL11.GL_TRIANGLES,0,count); // Exactly one candidate draw.
        ByteBuffer b=BufferUtils.createByteBuffer(W*W*4);GL11.glReadPixels(0,0,W,W,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,b);
        byte[] bytes=new byte[b.capacity()];b.get(bytes);BufferedImage img=new BufferedImage(W,W,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<W;y++)for(int x=0;x<W;x++){int i=(y*W+x)*4;img.setRGB(x,W-1-y,(bytes[i]&255)<<16|(bytes[i+1]&255)<<8|(bytes[i+2]&255));}
        ImageIO.write(img,"png",path.toFile());return bytes;
    }
    static byte[] drawInstanced(int p,int count,Path path) throws Exception {
        GL20.glUseProgram(p);GL20.glUniform1f(GL20.glGetUniformLocation(p,"Zoom"),10);GL20.glUniform1f(GL20.glGetUniformLocation(p,"LensRadius"),.4f);
        GL11.glClearColor(1,0,1,1);GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        GL31.glDrawArraysInstanced(GL11.GL_TRIANGLES,0,count,2); // Exactly one candidate draw.
        ByteBuffer b=BufferUtils.createByteBuffer(W*W*4);GL11.glReadPixels(0,0,W,W,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,b);
        byte[] bytes=new byte[b.capacity()];b.get(bytes);BufferedImage img=new BufferedImage(W,W,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<W;y++)for(int x=0;x<W;x++){int i=(y*W+x)*4;img.setRGB(x,W-1-y,(bytes[i]&255)<<16|(bytes[i+1]&255)<<8|(bytes[i+2]&255));}
        ImageIO.write(img,"png",path.toFile());return bytes;
    }
    public static void main(String[] args) throws Exception {
        Path src=Path.of(args[0]),out=Path.of(args[1]);Files.createDirectories(out);
        if(!GLFW.glfwInit())throw new AssertionError("GLFW");
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE,GLFW.GLFW_FALSE);GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR,3);GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR,2);GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE,GLFW.GLFW_OPENGL_CORE_PROFILE);GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT,GLFW.GLFW_TRUE);
        long window=GLFW.glfwCreateWindow(W,W,"Single surface optics proof",0,0);if(window==0)throw new AssertionError("GL context");GLFW.glfwMakeContextCurrent(window);GL.createCapabilities();
        int vao=GL30.glGenVertexArrays();GL30.glBindVertexArray(vao);
        int vbo=GL15.glGenBuffers();GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER,vbo);
        FloatBuffer wall=BufferUtils.createFloatBuffer(18);wall.put(new float[]{-1,-1,0,1,-1,0,1,1,0,-1,-1,0,1,1,0,-1,1,0}).flip();GL15.glBufferData(GL15.GL_ARRAY_BUFFER,wall,GL15.GL_STATIC_DRAW);
        GL20.glEnableVertexAttribArray(0);GL20.glVertexAttribPointer(0,3,GL11.GL_FLOAT,false,12,0);
        int tex=GL11.glGenTextures();GL11.glBindTexture(GL11.GL_TEXTURE_2D,tex);GL11.glTexImage2D(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA8,W,W,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,(ByteBuffer)null);
        int fbo=GL30.glGenFramebuffers();GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER,fbo);GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER,GL30.GL_COLOR_ATTACHMENT0,GL11.GL_TEXTURE_2D,tex,0);
        if(GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER)!=GL30.GL_FRAMEBUFFER_COMPLETE)throw new AssertionError("FBO");GL11.glViewport(0,0,W,W);
        String literal=Files.readString(src.resolve("conditional.vsh"));
        byte[] candidate=draw(program(literal),6,out.resolve("conditional.png"));
        String ref="#version 150\nin vec3 Position;out vec2 worldUv;void main(){gl_Position=vec4(Position,1);worldUv=Position.xy;}";
        byte[] normal=draw(program(ref),6,out.resolve("normal.png"));
        byte[] zoom=draw(program(ref.replace("vec4(Position,1)","vec4(Position.xy*10.0,Position.z,1.0)")),6,out.resolve("scope-reference.png"));
        int normalDiff=0,inside=0,insideDiff=0,outsideDiff=0;
        for(int y=0;y<W;y++)for(int x=0;x<W;x++){
            int i=(y*W+x)*4;boolean n=candidate[i]!=normal[i],z=candidate[i]!=zoom[i];if(n)normalDiff++;
            double px=2*(x+.5)/W-1,py=2*(y+.5)/W-1;
            if(px*px+py*py<.39*.39){inside++;if(z)insideDiff++;}else if(px*px+py*py>.41*.41&&n)outsideDiff++;
        }
        if(normalDiff!=0||insideDiff==0||outsideDiff!=0)throw new AssertionError("Unexpected counterexample");
        int err=GL11.glGetError();if(err!=GL11.GL_NO_ERROR)throw new AssertionError("GL error "+err);
        String result="{\n  \"renderer\": \""+GL11.glGetString(GL11.GL_RENDERER)+"\",\n  \"candidateDrawCalls\": 1,\n  \"colorTargets\": 1,\n  \"arrayLayers\": 0,\n  \"vertices\": 6,\n  \"geometryShader\": false,\n  \"resolution\": [512,512],\n  \"zoom\": 10,\n  \"candidateVsNormalDifferentPixels\": "+normalDiff+",\n  \"testedLensPixels\": "+inside+",\n  \"lensVsCorrectProjectionDifferentPixels\": "+insideDiff+",\n  \"outsideLensDifferentPixels\": "+outsideDiff+",\n  \"acceptance\": \"FAIL: textured wall does not magnify\"\n}\n";
        Files.writeString(out.resolve("result.json"),result);System.out.print(result);
        GLFW.glfwDestroyWindow(window);GLFW.glfwTerminate();
    }
}
