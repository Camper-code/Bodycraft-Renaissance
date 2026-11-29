import org.lwjgl.glfw.GLFW;import org.lwjgl.opengl.*;import org.lwjgl.BufferUtils;import java.nio.*;import java.nio.file.*;import com.artem.dryline.client.LensClipShader;import com.artem.dryline.client.InstancedOptics;
/** Sparse-wall GPU acceptance for local partitioning. One candidate draw/2D target. */
public class InstancedProof {
 public static void main(String[] args)throws Exception {
  Path out=Path.of(args[0]);Files.createDirectories(out);
  if(!GLFW.glfwInit())throw new AssertionError();GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE,GLFW.GLFW_FALSE);GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR,3);GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR,2);GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE,GLFW.GLFW_OPENGL_CORE_PROFILE);GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT,GLFW.GLFW_TRUE);
  long window=GLFW.glfwCreateWindow(512,512,"One surface clipping",0,0);GLFW.glfwMakeContextCurrent(window);GL.createCapabilities();
  String vs="#version 150\nin vec3 Position;\nout vec2 worldUv;\nvoid main(){gl_Position=vec4(Position,1);worldUv=Position.xy;}";
  String fs="#version 150\nin vec2 worldUv;out vec4 fragColor;void main(){float a=step(0.5,fract((worldUv.x+1.0)*30.0));float b=step(0.5,fract((worldUv.y+1.0)*30.0));fragColor=vec4(vec3(abs(a-b)),1.0);}";
  String vertex=InstancedOptics.vertex(vs);Files.writeString(out.resolve("instanced.vsh"),vertex);
  int prog=GL20.glCreateProgram();GL20.glAttachShader(prog,SingleSurfaceProof.shader(GL20.GL_VERTEX_SHADER,vertex));GL20.glAttachShader(prog,SingleSurfaceProof.shader(GL20.GL_FRAGMENT_SHADER,LensClipShader.fragment(fs)));GL20.glBindAttribLocation(prog,0,"Position");GL20.glLinkProgram(prog);if(GL20.glGetProgrami(prog,GL20.GL_LINK_STATUS)==0)throw new AssertionError(GL20.glGetProgramInfoLog(prog));
  int block=GL31.glGetUniformBlockIndex(prog,"RenaissanceOptics");if(block==-1)throw new AssertionError("noUBO");GL31.glUniformBlockBinding(prog,block,15);int ubo=GL15.glGenBuffers();GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER,ubo);GL15.glBufferData(GL31.GL_UNIFORM_BUFFER,new float[]{1,10,0,0,.4f,.4f,3,.82f,512,512,0,0,0,0,0,0,0,0,0,0,0,0,.4f,.4f,1,0,0,1,0,1,0,0,0,0,0,0,0,0,0,0},GL15.GL_STATIC_DRAW);GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER,15,ubo);
  int vao=GL30.glGenVertexArrays();GL30.glBindVertexArray(vao);int vbo=GL15.glGenBuffers();GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER,vbo);GL15.glBufferData(GL15.GL_ARRAY_BUFFER,new float[]{-1,-1,0,1,-1,0,1,1,0,-1,-1,0,1,1,0,-1,1,0},GL15.GL_STATIC_DRAW);GL20.glEnableVertexAttribArray(0);GL20.glVertexAttribPointer(0,3,GL11.GL_FLOAT,false,12,0);
  int tex=GL11.glGenTextures();GL11.glBindTexture(GL11.GL_TEXTURE_2D,tex);GL11.glTexImage2D(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA8,512,512,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,(ByteBuffer)null);int fbo=GL30.glGenFramebuffers();GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER,fbo);GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER,GL30.GL_COLOR_ATTACHMENT0,GL11.GL_TEXTURE_2D,tex,0);GL11.glViewport(0,0,512,512);
  GL20.glUseProgram(prog);GL20.glUniform1i(GL20.glGetUniformLocation(prog,"RenLensContour"),15);
  GL13.glActiveTexture(GL13.GL_TEXTURE0+15);int maskTex=GL11.glGenTextures();GL11.glBindTexture(GL11.GL_TEXTURE_2D,maskTex);GL11.glTexImage2D(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA8,1,1,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,BufferUtils.createByteBuffer(4));GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MIN_FILTER,GL11.GL_NEAREST);GL13.glActiveTexture(GL13.GL_TEXTURE0);
  byte[] actual=SingleSurfaceProof.drawInstanced(prog,6,out.resolve("single-surface-clipped.png"));
  byte[] normal=SingleSurfaceProof.draw(SingleSurfaceProof.program(vs),6,out.resolve("normal.png"));
  byte[] zoom=SingleSurfaceProof.draw(SingleSurfaceProof.program(vs.replace("vec4(Position,1)","vec4(Position.xy*10.0,Position.z,1.0)")),6,out.resolve("zoom-reference.png"));
  int checked=0,mismatch=0,holes=0;
  for(int y=0;y<512;y++)for(int x=0;x<512;x++){
   double dx=(2*(x+.5)/512-1)/.4,dy=(2*(y+.5)/512-1)/.4;boolean inside=true,border=false;
   double radial=Math.sqrt(dx*dx+dy*dy);inside=radial<=.82;border=Math.abs(radial-.82)<.015;
   int k=(y*512+x)*4;if(actual[k]==(byte)255&&actual[k+1]==0&&actual[k+2]==(byte)255)holes++;
   if(border)continue;checked++;byte[] reference=inside?zoom:normal;if(actual[k]!=reference[k])mismatch++;
  }
  if(GL11.glGetError()!=0)throw new AssertionError("GL error");
  String result="{\"gpu\":\""+GL11.glGetString(GL11.GL_RENDERER)+"\",\"candidateDraws\":1,\"targets\":1,\"inputTriangles\":2,\"geometryShaders\":0,\"instances\":2,\"zoom\":10,\"checkedPixels\":"+checked+",\"mismatches\":"+mismatch+",\"uncoveredPixels\":"+holes+"}\n";
  System.out.print(result);Files.writeString(out.resolve("result.json"),result);
  if(mismatch!=0||holes!=0)throw new AssertionError("localclip reference mismatch");
  // Reuse the same construction with a non-circular physical opening encoded
  // like the existing contour nearest-exterior texture. Notch + inset tests
  // both the enlarged and complementary ordinary fragment predicates.
  boolean[][] shape=new boolean[64][64];for(int y=0;y<64;y++)for(int x=0;x<64;x++){double dx=x-31.5,dy=y-31.5;shape[y][x]=dx*dx+dy*dy<31*31&&!(x>42&&y>28);}
  ByteBuffer mask=BufferUtils.createByteBuffer(64*64*4);
  for(int y=0;y<64;y++)for(int x=0;x<64;x++){int best=Integer.MAX_VALUE,sx=0,sy=0;for(int yy=0;yy<64;yy++)for(int xx=0;xx<64;xx++)if(!shape[yy][xx]){int dd=(xx-x)*(xx-x)+(yy-y)*(yy-y);if(dd<best){best=dd;sx=xx;sy=yy;}}sx++;sy++;mask.put((byte)(sx>>8)).put((byte)sx).put((byte)(sy>>8)).put((byte)sy);}mask.flip();
  GL13.glActiveTexture(GL13.GL_TEXTURE0+15);GL11.glBindTexture(GL11.GL_TEXTURE_2D,maskTex);GL11.glTexImage2D(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA8,64,64,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,mask);GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MAG_FILTER,GL11.GL_NEAREST);GL13.glActiveTexture(GL13.GL_TEXTURE0);
  GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER,ubo);GL15.glBufferData(GL31.GL_UNIFORM_BUFFER,new float[]{1,10,0,0,.4f,.4f,3,.82f,512,512,1,0,153.6f,153.6f,204.8f,204.8f,64,64,0,0,0,0,.4f,.4f,1,0,0,1,0,1,0,0,0,0,0,0,0,0,0,0},GL15.GL_STATIC_DRAW);
  byte[] physical=SingleSurfaceProof.drawInstanced(prog,6,out.resolve("physical-notched-mask.png"));int physMismatch=0,physHoles=0;
  for(int y=0;y<512;y++)for(int x=0;x<512;x++){int cx=(int)Math.floor((x+.5-153.6)/3.2),cy=(int)Math.floor((y+.5-153.6)/3.2);boolean in=cx>0&&cy>0&&cx<63&&cy<63&&shape[cy][cx]&&shape[cy-1][cx]&&shape[cy+1][cx]&&shape[cy][cx-1]&&shape[cy][cx+1];in &= (x+.5-256)*(x+.5-256)+(y+.5-256)*(y+.5-256)<=Math.pow(.82*.4*256,2);int k=(y*512+x)*4;if(physical[k]!=(in?zoom:normal)[k])physMismatch++;if(physical[k]==(byte)255&&physical[k+1]==0&&physical[k+2]==(byte)255)physHoles++;}
  String maskResult="{\"checkedPixels\":262144,\"mismatches\":"+physMismatch+",\"uncoveredPixels\":"+physHoles+",\"mask\":\"notched physical contour texture\"}\n";
  Files.writeString(out.resolve("physical-mask-result.json"),maskResult);System.out.print(maskResult);
  if(physMismatch!=0||physHoles!=0||GL11.glGetError()!=0)throw new AssertionError("physical mask reference mismatch");
  // Distinct source/physical coordinates exercise the bodycam preimage mapping.
  GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER,ubo);GL15.glBufferData(GL31.GL_UNIFORM_BUFFER,new float[]{1,10,0,0,.25f,.30f,3,.82f,512,512,1,0,153.6f,153.6f,204.8f,204.8f,64,64,0,0,0,0,.4f,.4f,1,0,0,1,0,1,0,0,0,0,0,0,0,0,0,0},GL15.GL_STATIC_DRAW);
  byte[] compressed=SingleSurfaceProof.drawInstanced(prog,6,out.resolve("compressed-source-mask.png"));int compressedMismatch=0,compressedHoles=0;
  for(int y=0;y<512;y++)for(int x=0;x<512;x++){
   double qx=(x+.5-256)/(.25*256),qy=(y+.5-256)/(.30*256);
   int cx=(int)Math.floor((256+qx*.4*256-153.6)/3.2),cy=(int)Math.floor((256+qy*.4*256-153.6)/3.2);
   boolean in=cx>0&&cy>0&&cx<63&&cy<63&&shape[cy][cx]&&shape[cy-1][cx]&&shape[cy+1][cx]&&shape[cy][cx-1]&&shape[cy][cx+1]&&qx*qx+qy*qy<=.82*.82;
   int k=(y*512+x)*4;if(compressed[k]!=(in?zoom:normal)[k])compressedMismatch++;
   if(compressed[k]==(byte)255&&compressed[k+1]==0&&compressed[k+2]==(byte)255)compressedHoles++;
  }
  String compressedResult="{\"checkedPixels\":262144,\"mismatches\":"+compressedMismatch+",\"uncoveredPixels\":"+compressedHoles+",\"mask\":\"compressed source / physical contour coordinates\"}\n";
  Files.writeString(out.resolve("compressed-mask-result.json"),compressedResult);System.out.print(compressedResult);
  if(compressedMismatch!=0||compressedHoles!=0||GL11.glGetError()!=0)throw new AssertionError("compressed mask reference mismatch");
  GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER,ubo);GL15.glBufferData(GL31.GL_UNIFORM_BUFFER,new float[]{1,10,.19f,-.11f,.25f,.30f,3,.78f,512,512,0,0,0,0,0,0,0,0,0,0,.19f,-.11f,.4f,.4f,1.05f,.13f,-.07f,.98f,0,1,0,0,0,0,0,0,0,0,0,0},GL15.GL_STATIC_DRAW);
  byte[] offset=SingleSurfaceProof.drawInstanced(prog,6,out.resolve("offset-sheared-mask.png"));
  byte[] offsetZoom=SingleSurfaceProof.draw(SingleSurfaceProof.program(vs.replace("vec4(Position,1)","vec4(vec2(.19,-.11)+(Position.xy-vec2(.19,-.11))*10.0,Position.z,1.0)")),6,out.resolve("offset-zoom-reference.png"));
  int offsetMismatch=0,offsetHoles=0,offsetChecked=0;
  for(int y=0;y<512;y++)for(int x=0;x<512;x++){
   double qx=(2*(x+.5)/512-1-.19)/.25,qy=(2*(y+.5)/512-1+.11)/.30;
   double px=1.05*qx-.07*qy,py=.13*qx+.98*qy,radial=Math.sqrt(px*px+py*py);
   if(Math.abs(radial-.78)<.015)continue;int k=(y*512+x)*4;offsetChecked++;
   if(offset[k]!=(radial<=.78?offsetZoom:normal)[k])offsetMismatch++;
   if(offset[k]==(byte)255&&offset[k+1]==0&&offset[k+2]==(byte)255)offsetHoles++;
  }
  String offsetResult="{\"checkedPixels\":"+offsetChecked+",\"mismatches\":"+offsetMismatch+",\"uncoveredPixels\":"+offsetHoles+",\"radiusScale\":0.78,\"centre\":[0.19,-0.11],\"basis\":[1.05,0.13,-0.07,0.98]}\n";
  Files.writeString(out.resolve("offset-mask-result.json"),offsetResult);System.out.print(offsetResult);
  if(offsetMismatch!=0||offsetHoles!=0||GL11.glGetError()!=0)throw new AssertionError("offset mask reference mismatch");
  double bodyK=.32,pcx=.19,pcy=-.11,rr=(pcx*pcx+pcy*pcy)/2,sc=(1-1.18*bodyK)/(1-bodyK*rr-bodyK*.18*rr*rr);
  float ccx=(float)(pcx*sc+.002+.0006*pcy),ccy=(float)(pcy*sc-.003+.0004*pcy);
  GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER,ubo);GL15.glBufferData(GL31.GL_UNIFORM_BUFFER,new float[]{1,10,ccx,ccy,.30f,.30f,3,.78f,512,512,0,0,0,0,0,0,0,0,0,0,0,0,.4f,.4f,1,0,0,1,.32f,1,.0006f,.0004f,.002f,-.003f,1,0,.19f,-.11f,0,0},GL15.GL_STATIC_DRAW);
  byte[] exact=SingleSurfaceProof.drawInstanced(prog,6,out.resolve("nonlinear-mask.png"));
  String centreString="vec2("+ccx+","+ccy+")";
  byte[] exactZoom=SingleSurfaceProof.draw(SingleSurfaceProof.program(vs.replace("vec4(Position,1)","vec4("+centreString+"+(Position.xy-"+centreString+")*10.0,Position.z,1.0)")),6,out.resolve("nonlinear-zoom-reference.png"));
  int exactChecked=0,exactMismatch=0;
  for(int y=0;y<512;y++)for(int x=0;x<512;x++){
   double sx0=2*(x+.5)/512-1,sy0=2*(y+.5)/512-1,dx=sx0,dy=sy0;
   for(int outer=0;outer<8;outer++){
    double vx=sx0-.002-.0006*dy,vy=sy0+.003-.0004*dy;double lo=0,hi=4;
    // Independent inverse: monotonic forward-map bisection, not shader Newton.
    for(int b=0;b<45;b++){double f=(lo+hi)*.5,r2=(vx*vx+vy*vy)*f*f/2;double fwd=f*(1-1.18*bodyK)/(1-bodyK*r2-bodyK*.18*r2*r2);if(fwd>1)hi=f;else lo=f;}
    double f=(lo+hi)*.5;dx=vx*f;dy=vy*f;
   }
   double rad=Math.hypot((dx-pcx)/.4,(dy-pcy)/.4);if(Math.abs(rad-.78)<.015)continue;int idx=(y*512+x)*4;exactChecked++;if(exact[idx]!=(rad<=.78?exactZoom:normal)[idx])exactMismatch++;
  }
  String exactResult="{\"checkedPixels\":"+exactChecked+",\"mismatches\":"+exactMismatch+",\"reference\":\"CPU forward-map bisection; radial bodycam + shutter + offset lens\"}\n";
  Files.writeString(out.resolve("nonlinear-mask-result.json"),exactResult);System.out.print(exactResult);if(exactMismatch!=0)throw new AssertionError("nonlinear inverse mismatch");
  // A rectangular sensor window must retain its corners, not become a circle.
  for(int y=0;y<64;y++)for(int x=0;x<64;x++)shape[y][x]=x>=6&&x<=57&&y>=15&&y<=48&&!(x>44&&y>40);
  mask.clear();
  for(int y=0;y<64;y++)for(int x=0;x<64;x++){int best=Integer.MAX_VALUE,sx=0,sy=0;for(int yy=0;yy<64;yy++)for(int xx=0;xx<64;xx++)if(!shape[yy][xx]){int dd=(xx-x)*(xx-x)+(yy-y)*(yy-y);if(dd<best){best=dd;sx=xx;sy=yy;}}sx++;sy++;mask.put((byte)(sx>>8)).put((byte)sx).put((byte)(sy>>8)).put((byte)sy);}mask.flip();
  GL13.glActiveTexture(GL13.GL_TEXTURE0+15);GL11.glBindTexture(GL11.GL_TEXTURE_2D,maskTex);GL11.glTexImage2D(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA8,64,64,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,mask);GL13.glActiveTexture(GL13.GL_TEXTURE0);
  GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER,ubo);GL15.glBufferData(GL31.GL_UNIFORM_BUFFER,new float[]{1,10,0,0,.4f,.4f,3,.90f,512,512,1,0,153.6f,153.6f,204.8f,204.8f,64,64,1,0,0,0,.4f,.4f,1,0,0,1,0,1,0,0,0,0,0,0,0,0,0,0},GL15.GL_STATIC_DRAW);
  byte[] rectangular=SingleSurfaceProof.drawInstanced(prog,6,out.resolve("rectangular-contour-mask.png"));int rectangularMismatch=0;
  for(int y=0;y<512;y++)for(int x=0;x<512;x++){
   double qx=(x+.5-256)/(.4*256)/.90,qy=(y+.5-256)/(.4*256)/.90;
   int cx=(int)Math.floor((256+qx*.4*256-153.6)/3.2),cy=(int)Math.floor((256+qy*.4*256-153.6)/3.2);
   boolean in=cx>0&&cy>0&&cx<63&&cy<63&&shape[cy][cx]&&shape[cy-1][cx]&&shape[cy+1][cx]&&shape[cy][cx-1]&&shape[cy][cx+1];
   int idx=(y*512+x)*4;if(rectangular[idx]!=(in?zoom:normal)[idx])rectangularMismatch++;
  }
  String rectangularResult="{\"checkedPixels\":262144,\"mismatches\":"+rectangularMismatch+",\"reference\":\"CPU rectangular/notched contour at0.90 scale, no ellipse cap\"}\n";
  Files.writeString(out.resolve("rectangular-mask-result.json"),rectangularResult);System.out.print(rectangularResult);if(rectangularMismatch!=0)throw new AssertionError("rectangular contour mismatch");
  GLFW.glfwDestroyWindow(window);GLFW.glfwTerminate();
 }
}
