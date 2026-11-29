import org.lwjgl.glfw.GLFW;import org.lwjgl.opengl.*;import org.lwjgl.BufferUtils;import java.nio.*;import java.nio.file.*;import com.artem.dryline.client.LensClipShader;
/** Sparse-wall GPU acceptance for local partitioning. One candidate draw/2D target. */
public class LocalClipProof {
 public static void main(String[] args)throws Exception {
  Path out=Path.of(args[0]);Files.createDirectories(out);
  if(!GLFW.glfwInit())throw new AssertionError();GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE,GLFW.GLFW_FALSE);GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR,3);GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR,2);GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE,GLFW.GLFW_OPENGL_CORE_PROFILE);GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT,GLFW.GLFW_TRUE);
  long window=GLFW.glfwCreateWindow(512,512,"One surface clipping",0,0);GLFW.glfwMakeContextCurrent(window);GL.createCapabilities();
  String vs="#version 150\nin vec3 Position;\nout vec2 worldUv;\nvoid main(){gl_Position=vec4(Position,1);worldUv=Position.xy;}";
  String fs="#version 150\nin vec2 worldUv;out vec4 fragColor;void main(){float a=step(0.5,fract((worldUv.x+1.0)*30.0));float b=step(0.5,fract((worldUv.y+1.0)*30.0));fragColor=vec4(vec3(abs(a-b)),1.0);}";
  var sources=LensClipShader.make(vs);Files.writeString(out.resolve("clipper.geom"),sources.geometry());
  int prog=GL20.glCreateProgram();GL20.glAttachShader(prog,SingleSurfaceProof.shader(GL20.GL_VERTEX_SHADER,sources.vertex()));GL20.glAttachShader(prog,SingleSurfaceProof.shader(GL32.GL_GEOMETRY_SHADER,sources.geometry()));GL20.glAttachShader(prog,SingleSurfaceProof.shader(GL20.GL_FRAGMENT_SHADER,fs));GL20.glBindAttribLocation(prog,0,"Position");GL20.glLinkProgram(prog);if(GL20.glGetProgrami(prog,GL20.GL_LINK_STATUS)==0)throw new AssertionError(GL20.glGetProgramInfoLog(prog));
  int block=GL31.glGetUniformBlockIndex(prog,"RenaissanceOptics");if(block==-1)throw new AssertionError("noUBO");GL31.glUniformBlockBinding(prog,block,15);int ubo=GL15.glGenBuffers();GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER,ubo);GL15.glBufferData(GL31.GL_UNIFORM_BUFFER,new float[]{1,10,0,0,.4f,.4f,3,1.02f},GL15.GL_STATIC_DRAW);GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER,15,ubo);
  int vao=GL30.glGenVertexArrays();GL30.glBindVertexArray(vao);int vbo=GL15.glGenBuffers();GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER,vbo);GL15.glBufferData(GL15.GL_ARRAY_BUFFER,new float[]{-1,-1,0,1,-1,0,1,1,0,-1,-1,0,1,1,0,-1,1,0},GL15.GL_STATIC_DRAW);GL20.glEnableVertexAttribArray(0);GL20.glVertexAttribPointer(0,3,GL11.GL_FLOAT,false,12,0);
  int tex=GL11.glGenTextures();GL11.glBindTexture(GL11.GL_TEXTURE_2D,tex);GL11.glTexImage2D(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA8,512,512,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,(ByteBuffer)null);int fbo=GL30.glGenFramebuffers();GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER,fbo);GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER,GL30.GL_COLOR_ATTACHMENT0,GL11.GL_TEXTURE_2D,tex,0);GL11.glViewport(0,0,512,512);
  byte[] actual=SingleSurfaceProof.draw(prog,6,out.resolve("single-surface-clipped.png"));
  byte[] normal=SingleSurfaceProof.draw(SingleSurfaceProof.program(vs),6,out.resolve("normal.png"));
  byte[] zoom=SingleSurfaceProof.draw(SingleSurfaceProof.program(vs.replace("vec4(Position,1)","vec4(Position.xy*10.0,Position.z,1.0)")),6,out.resolve("zoom-reference.png"));
  int checked=0,mismatch=0,holes=0;
  for(int y=0;y<512;y++)for(int x=0;x<512;x++){
   double dx=(2*(x+.5)/512-1)/.4,dy=(2*(y+.5)/512-1)/.4;boolean inside=true,border=false;
   for(int j=0;j<8;j++){double v=1.02-dx*Math.cos(j*Math.PI/4)-dy*Math.sin(j*Math.PI/4);inside&=v>=0;border|=Math.abs(v)<.015;}
   int k=(y*512+x)*4;if(actual[k]==(byte)255&&actual[k+1]==0&&actual[k+2]==(byte)255)holes++;
   if(border)continue;checked++;byte[] reference=inside?zoom:normal;if(actual[k]!=reference[k])mismatch++;
  }
  if(GL11.glGetError()!=0)throw new AssertionError("GL error");
  String result="{\"gpu\":\""+GL11.glGetString(GL11.GL_RENDERER)+"\",\"candidateDraws\":1,\"targets\":1,\"inputTriangles\":2,\"clipPlanes\":8,\"zoom\":10,\"checkedPixels\":"+checked+",\"mismatches\":"+mismatch+",\"uncoveredPixels\":"+holes+"}\n";
  System.out.print(result);Files.writeString(out.resolve("result.json"),result);
  if(mismatch!=0||holes!=0)throw new AssertionError("localclip reference mismatch");GLFW.glfwDestroyWindow(window);GLFW.glfwTerminate();
 }
}
