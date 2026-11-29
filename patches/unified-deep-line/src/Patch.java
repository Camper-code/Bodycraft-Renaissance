import java.nio.file.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Surgical patch: untouched original instructions/frames remain byte-for-byte equivalent. */
public final class Patch implements Opcodes {
    static final String LINE = "com/artem/dryline/DeepLine";
    static final String HELPER = "net/campstudio/renaissance/Sectors";
    static int initialized, codes, themed, variants, hidden, operationKeys, operationClicks;
    static void straight(MethodNode m, InsnList code) {
        m.instructions = code;
        m.tryCatchBlocks.clear();
        if (m.localVariables != null) m.localVariables.clear();
        m.visibleLocalVariableAnnotations = null;
        m.invisibleLocalVariableAnnotations = null;
    }
    static InsnList call(String name, String desc, int... locals) {
        InsnList code = new InsnList();
        for (int local : locals) code.add(new VarInsnNode(ALOAD, local));
        code.add(new MethodInsnNode(INVOKESTATIC, HELPER, name, desc, false));
        return code;
    }
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        boolean green=args.length>1 && args[1].equals("green");
        for (String name : List.of(LINE, "com/artem/dryline/Match", "com/artem/dryline/client/OperationsScreen", "com/artem/dryline/DeepOperation")) {
            Path file = root.resolve(name + ".class");
            ClassNode c = new ClassNode();
            new ClassReader(Files.readAllBytes(file)).accept(c, 0);
            for (MethodNode m : c.methods) {
                if (name.endsWith("/Match") && m.name.equals("<init>")) {
                    for (AbstractInsnNode i : m.instructions.toArray()) if (i.getOpcode() == RETURN) {
                        InsnList set = new InsnList();
                        set.add(new VarInsnNode(ALOAD, 0));
                        set.add(new FieldInsnNode(GETSTATIC, "com/artem/dryline/DeepOperation", "RANDOM_SECTORS", "I"));
                        set.add(new FieldInsnNode(PUTFIELD, name, "operation", "I"));
                        m.instructions.insertBefore(i, set);
                    }
                }
                if (name.endsWith("/Match") && m.name.equals("order")) {
                    InsnList skip = new InsnList();
                    LabelNode proceed = new LabelNode();
                    skip.add(new VarInsnNode(ILOAD, 1));
                    skip.add(new IntInsnNode(BIPUSH, 18));
                    skip.add(new JumpInsnNode(IF_ICMPNE, proceed));
                    skip.add(new InsnNode(RETURN));
                    skip.add(proceed);
                    skip.add(new FrameNode(F_SAME, 0, null, 0, null));
                    m.instructions.insert(skip);
                }
                if (name.equals(LINE) && m.name.equals("create")) {
                    // Preserve validated map load, constructor, difficulty and sector count prefix.
                    AbstractInsnNode start = null, tail = null;
                    for (AbstractInsnNode i : m.instructions) {
                        if (i instanceof FieldInsnNode f && f.getOpcode() == PUTFIELD && f.name.equals("sectors")) start = i.getNext();
                        if (i instanceof InvokeDynamicInsnNode d && d.name.equals("accept")) {
                            tail = i.getPrevious().getPrevious(); // ALOAD roster, ALOAD run
                            break;
                        }
                    }
                    if (start == null || tail == null || !(tail instanceof VarInsnNode v) || v.var != 1)
                        throw new IllegalStateException("Unexpected create() shape");
                    for (AbstractInsnNode i = start; i != tail;) {
                        AbstractInsnNode next = i.getNext();
                        m.instructions.remove(i);
                        i = next;
                    }
                    m.instructions.insertBefore(tail, call("initialize", "(Ljava/lang/Object;)V", 6));
                    if (m.localVariables != null) m.localVariables.clear();
                    initialized++;
                }
                if (name.equals(LINE) && m.name.equals("sectorCode")) {
                    InsnList code = call("sectorCode", "(Ljava/lang/Object;)I", 0);
                    code.add(new InsnNode(IRETURN));
                    straight(m, code);
                    codes++;
                }
                if (name.equals(LINE) && m.name.equals("themed")) {
                    InsnList code = call("allPieces", "(Ljava/lang/Object;Ljava/lang/String;Ljava/util/Random;)Ljava/util/List;", 0, 1, 3);
                    code.add(new InsnNode(ARETURN));
                    straight(m, code);
                    themed++;
                }
                if (name.equals(LINE) && Set.of("buildWide", "buildRooms", "buildTower", "buildDescent", "buildChain", "buildFavelaMaze").contains(m.name)) {
                    for (AbstractInsnNode i : m.instructions) {
                        if (i instanceof MethodInsnNode invoke && invoke.owner.equals(LINE) && invoke.name.equals("stage")) {
                            invoke.setOpcode(INVOKESTATIC);
                            invoke.owner = HELPER;
                            invoke.name = "variant";
                            invoke.desc = "(Ljava/lang/Object;)I";
                            variants++;
                        }
                    }
                }
                if (name.endsWith("OperationsScreen") && m.name.equals("arrangeOperations")) {
                    boolean operation = false;
                    for (AbstractInsnNode i : m.instructions.toArray()) {
                        if (i instanceof InvokeDynamicInsnNode dynamic && Arrays.asList(dynamic.bsmArgs).contains("difficulty_\u0001")) {
                            // Reuse the removed selector's space for the difficulty control.
                            for (AbstractInsnNode back=i.getPrevious(); back!=null; back=back.getPrevious()) {
                                if (back instanceof IntInsnNode x && x.operand==419) {
                                    x.operand=343;
                                    for (AbstractInsnNode next=back.getNext(); next!=i; next=next.getNext())
                                        if (next instanceof IntInsnNode width && width.operand==72) {
                                            m.instructions.set(width,new IntInsnNode(SIPUSH,148)); break;
                                        }
                                    break;
                                }
                            }
                        }
                        if (i instanceof MethodInsnNode invoke && invoke.owner.equals("com/artem/dryline/DeepOperation") && invoke.name.equals("choiceKey")) operation = true;
                        if (operation && i instanceof MethodInsnNode invoke && invoke.name.equals("control")) {
                            InsnList hide = new InsnList();
                            hide.add(new InsnNode(DUP));
                            hide.add(new VarInsnNode(ALOAD, 0));
                            hide.add(new MethodInsnNode(INVOKESTATIC, HELPER, "hideOperation", "(Ljava/lang/Object;Ljava/lang/Object;)V", false));
                            m.instructions.insert(i, hide);
                            hidden++;
                            operation = false;
                        }
                    }
                }
                if (name.endsWith("OperationsScreen") && m.name.equals("lambda$arrangeOperations$13")) {
                    // No hidden keyboard/programmatic path to the removed operation action.
                    InsnList code = new InsnList(); code.add(new InsnNode(RETURN)); straight(m, code);
                    operationClicks++;
                }
                if (name.endsWith("DeepOperation") && m.name.equals("choiceKey")) {
                    InsnList code = new InsnList();
                    code.add(new LdcInsnNode("random_sectors")); code.add(new InsnNode(ARETURN));
                    straight(m, code); operationKeys++;
                }
            }
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            c.accept(writer);
            Files.write(file, writer.toByteArray());
        }
        if (initialized != 1 || codes != 1 || themed != 1 || variants < 8 || hidden != 1 || operationKeys != 1 || operationClicks != 1)
            throw new IllegalStateException("Patch count mismatch: " + List.of(initialized, codes, themed, variants, hidden, operationKeys, operationClicks));
        if(green) { green(root); mapMarkers(root); qol(root); }
        System.out.println("Patch verified: " + variants + " geometry-stage sites; six-sector schedule; unified names; operation control removed");
    }

    static void green(Path root) throws Exception {
        Map<Integer,Integer> palette=new HashMap<>();
        int[][] pairs={
            {0xffef7477,0xff72d993},{0xffe96b70,0xff48bd75},{0xffff8b8e,0xff91ecaa},
            {0xff100d0e,0xff0b1410},{0xff28191b,0xff14281d},{0xfff3eeee,0xffedf5ef},
            {0xffafa2a4,0xffa2b8aa},{0xff8f777a,0xff6f8978},{0x72735458,0x7242654e},
            {0x153d2224,0x15223d2c},{0x3016090b,0x3009160e},{0x6e632f36,0x6e23533a},
            {0x8c100d0e,0x8c0b1410},{0xd0100d0e,0xd00b1410},{0xf0141012,0xf00c1912},
            {0xff141012,0xff0c1912},{0xff191314,0xff101e16},{0xff332126,0xff213b2b},
            {0x2a94636a,0x2a639474},{0x424e3035,0x422b4b35},{0x46632f36,0x4623533a},
            {0x4c6b3740,0x4c295b3b},{0x66130e10,0x660b1811},{0x805e2d35,0x80255035},
            {0xb334181d,0xb3183424},{0xff090709,0xff070d09},{0xff1e1215,0xff121e17},
            {0x105b3b42,0x103b5b47},{0x7d3a43,0x3a7d51},{0xe66f73,0x6fe694},
            {0x452831,0x284535},{0xea7178,0x71ea9c},{0xff736b,0x72d993},
            {0xe47a7a,0x72d993},{0xa9565c,0x56a970}
        };
        for(int[] p:pairs)palette.put(p[0],p[1]);
        // Reviewed colour literals from HUD, map, notes and vanilla menu theme mixins.
        // The camera recording overlay is intentionally outside this allowlist.
        int[][] extra={{0x00120b0d,0x000b120d},
            {0x00140d10,0x000d140f},
            {0x00171112,0x00111713},
            {0x0024191b,0x0019241d},
            {0x00272125,0x00212723},
            {0x00342c30,0x002c342f},
            {0x0044383b,0x0038443c},
            {0x00452831,0x00284532},
            {0x004b4244,0x00424b45},
            {0x00625154,0x00516257},
            {0x007d3a43,0x003a7d50},
            {0x00a9565c,0x0056a972},
            {0x00afa2a4,0x00a2afa6},
            {0x00e47a7a,0x007ae49d},
            {0x00e66f73,0x006fe697},
            {0x00ea7178,0x0071ea99},
            {0x00ef7477,0x0074ef9d},
            {0x00f2b8ba,0x00b8f2cb},
            {0x00f3eeee,0x00eef3f0},
            {0x00ff736b,0x006bff9c},
            {0x105b3b42,0x103b5b46},
            {0x153d2224,0x15223d2b},
            {0x1cef7477,0x1c74ef9d},
            {0x2a94636a,0x2a639473},
            {0x3016090b,0x3009160d},
            {0x33735458,0x3354735e},
            {0x33e66f73,0x336fe697},
            {0x404e3035,0x40304e3a},
            {0x424e3035,0x42304e3a},
            {0x46632f36,0x462f6340},
            {0x4c6b3740,0x4c376b48},
            {0x55ef7477,0x5574ef9d},
            {0x59e66f73,0x596fe697},
            {0x66130e10,0x660e1310},
            {0x66301a1c,0x661a3021},
            {0x6e632f36,0x6e2f6340},
            {0x72735458,0x7254735e},
            {0x804e3035,0x80304e3a},
            {0x805e2d35,0x802d5e3d},
            {0x8c100d0e,0x8c0d100e},
            {0x9fe96b70,0x9f6be995},
            {0xa0120b0d,0xa00b120d},
            {0xa8120b0d,0xa80b120d},
            {0xaa171012,0xaa101712},
            {0xad120b0d,0xad0b120d},
            {0xad130c0f,0xad0c130e},
            {0xb0120b0d,0xb00b120d},
            {0xb334181d,0xb3183421},
            {0xb9a74650,0xb946a766},
            {0xbb120b0d,0xbb0b120d},
            {0xc0120b0d,0xc00b120d},
            {0xc8ef7477,0xc874ef9d},
            {0xca120b0d,0xca0b120d},
            {0xd0100d0e,0xd00d100e},
            {0xf0141012,0xf0101411},
            {0xf91b1113,0xf9111b14},
            {0xff100d0e,0xff0d100e},
            {0xff120d0f,0xff0d120f},
            {0xff141012,0xff101411},
            {0xff150d11,0xff0d1510},
            {0xff151012,0xff101512},
            {0xff191314,0xff131915},
            {0xff1e1215,0xff121e16},
            {0xff1f171a,0xff171f1a},
            {0xff25191d,0xff19251d},
            {0xff28191b,0xff19281e},
            {0xff332126,0xff213327},
            {0xff392a2e,0xff2a392f},
            {0xff4d2329,0xff234d31},
            {0xff6f5440,0xff406f50},
            {0xff754751,0xff477556},
            {0xff7a6668,0xff667a6d},
            {0xff8a8486,0xff848a86},
            {0xff8f777a,0xff778f7f},
            {0xff9a8185,0xff819a89},
            {0xffac9c9e,0xff9caca1},
            {0xffafa2a4,0xffa2afa6},
            {0xffb9824f,0xff4fb972},
            {0xffc7b2b6,0xffb2c7b9},
            {0xffcdb9bd,0xffb9cdc0},
            {0xffd25158,0xff51d27c},
            {0xffd2575c,0xff57d280},
            {0xffd2bfc2,0xffbfd2c5},
            {0xffd2c6c6,0xffc6d2ca},
            {0xffe5484f,0xff48e57c},
            {0xffe6d8da,0xffd8e6dd},
            {0xffe96b70,0xff6be995},
            {0xffef7477,0xff74ef9d},
            {0xfff0b45e,0xff5ef08f},
            {0xfff0e7e7,0xffe7f0ea},
            {0xfff3eeee,0xffeef3f0},
            {0xfff4e9e9,0xffe9f4ed},
            {0xffff767c,0xff76ffa4},
            {0xffff8b8e,0xff8bffb2}};
        for(int[] p:extra)palette.putIfAbsent(p[0],p[1]);
        int replacements=0,logos=0,subtitles=0;
        for(Path path:Files.walk(root.resolve("com/artem/dryline/client")).filter(p->p.toString().endsWith(".class")).toList()) {
            String file=path.getFileName().toString();
            if(!List.of("ChangelogFeed", "TabletScreen", "TabletDevice", "TabletHands", "TabletHousing", "LineScreen", "MenuTheme", "Logo", "OperationsScreen", "LineClient", "DeepLineClient", "DeepLineMap", "ChangelogPanel", "ChangelogNotes", "MatchRecords", "RangeHelp", "PlateHud", "DressingClient", "TeammateFrames", "TabletNotices", "TabletGlass", "ButtonThemeMixin", "ScreenThemeMixin", "SplashThemeMixin", "WorldLoadingThemeMixin", "PauseScreenMixin", "ConnectScreenMixin").stream().anyMatch(n->file.equals(n+".class")||file.startsWith(n+"$")))continue;
            ClassNode c=new ClassNode();new ClassReader(Files.readAllBytes(path)).accept(c,0);
            for(FieldNode f:c.fields)if(f.value instanceof Integer v && palette.containsKey(v))f.value=palette.get(v);
            for(MethodNode m:c.methods)for(AbstractInsnNode i:m.instructions.toArray()) {
                if(i instanceof LdcInsnNode url && url.cst instanceof String value && value.equals("https://api.github.com/repos/MrStiv2/BODYCRAFT/releases?per_page=100")) url.cst="https://api.github.com/repos/Camper-code/Bodycraft-Renaissance/releases?per_page=100";
                AbstractInsnNode previous=i.getPrevious();
                while(previous!=null&&previous.getOpcode()<0)previous=previous.getPrevious();
                if(file.equals("Logo.class")&&m.name.equals("draw")&&i.getOpcode()==RETURN&&previous instanceof MethodInsnNode last&&last.name.equals("popPose")) {
                    InsnList subtitle=new InsnList();
                    subtitle.add(new VarInsnNode(ALOAD,0));
                    for(int n=1;n<=4;n++)subtitle.add(new VarInsnNode(FLOAD,n));
                    subtitle.add(new MethodInsnNode(INVOKESTATIC,"com/artem/dryline/client/QolClient","subtitle","(Lnet/minecraft/client/gui/GuiGraphics;FFFF)V",false));
                    m.instructions.insertBefore(i,subtitle);
                    subtitles++;
                }
                if(i instanceof LdcInsnNode ldc && ldc.cst instanceof Integer v && palette.containsKey(v)) {ldc.cst=palette.get(v);replacements++;}
                if(i instanceof IntInsnNode small && (small.getOpcode()==SIPUSH||small.getOpcode()==BIPUSH) && palette.containsKey(small.operand)) {m.instructions.set(i,new LdcInsnNode(palette.get(small.operand)));replacements++;}
                if(file.equals("TabletHands$ScreenLight.class")&&m.name.equals("tint")&&i instanceof LdcInsnNode ldc&&ldc.cst instanceof Float v) {
                    if(v==0.5490196f)ldc.cst=0.0f;
                    else if(v==0.5803921f)ldc.cst=0.4f;
                }
                if(file.equals("TabletHands$ScreenLight.class")&&m.name.equals("tint")&&i.getOpcode()==FCONST_0)
                    m.instructions.set(i,new LdcInsnNode(0.55f));
                if(file.equals("Logo.class")&&m.name.equals("texture")&&i instanceof MethodInsnNode invoke&&invoke.owner.equals("com/mojang/blaze3d/platform/NativeImage")&&invoke.name.equals("read")) {
                    InsnList code=new InsnList();code.add(new InsnNode(DUP));code.add(new MethodInsnNode(INVOKESTATIC,"net/campstudio/renaissance/GreenTheme","logo","(Ljava/lang/Object;)V",false));m.instructions.insert(i,code);logos++;
                }
            }
            ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);Files.write(path,w.toByteArray());
        }
        if(replacements<30||logos!=1||subtitles!=1)throw new IllegalStateException("Green palette patch shape mismatch "+replacements+"/"+logos+"/"+subtitles);
        System.out.println("Green tablet palette: "+replacements+" colour constants; logo ink and screen light updated");
    }
    static void mapMarkers(Path root) throws Exception {
        String base="com/artem/dryline/client/DeepLineMap";
        int hooks=0, legends=0;
        for(String name:List.of(base,base+"$Sector")) {
            Path p=root.resolve(name+".class");
            ClassNode c=new ClassNode();new ClassReader(Files.readAllBytes(p)).accept(c,0);
            for(MethodNode m:c.methods)for(AbstractInsnNode i:m.instructions.toArray()) {
                if(name.equals(base)&&m.name.equals("<clinit>")&&i instanceof LdcInsnNode v&&Integer.valueOf(-3550610).equals(v.cst)) {v.cst=0xffffffff;legends++;}
                if(name.endsWith("$Sector")&&m.name.equals("paint")&&i instanceof MethodInsnNode call&&call.owner.equals(base)&&call.name.equals("abgr")) {
                    // Existing ARGB is on stack; locals come from pinned upstream paint().
                    InsnList code=new InsnList();
                    code.add(new VarInsnNode(ALOAD,3)); // byte[] cells
                    code.add(new VarInsnNode(ALOAD,0));
                    code.add(new FieldInsnNode(GETFIELD,name,"width","I"));
                    code.add(new VarInsnNode(ILOAD,5)); // x
                    code.add(new VarInsnNode(ILOAD,4)); // z
                    code.add(new MethodInsnNode(INVOKESTATIC,"net/campstudio/renaissance/MapMarkers","color","(I[BIII)I",false));
                    m.instructions.insertBefore(i,code);hooks++;
                }
            }
            ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);Files.write(p,w.toByteArray());
        }
        if(hooks!=1||legends!=1)throw new IllegalStateException("Map marker shape mismatch "+hooks+"/"+legends);
    }

    static void qol(Path root) throws Exception {
        String base="com/artem/dryline/client/",helper=base+"QolClient";
        for(String file:List.of("OperationsScreen","DeepLineMap","TeammateFrames","MenuTheme","LineClient","TabletScreen","BodyMotion","WeaponMuzzle")) {
            Path p=root.resolve(base+file+".class");ClassNode c=new ClassNode();new ClassReader(Files.readAllBytes(p)).accept(c,0);
            List<MethodNode> added=new ArrayList<>();
            for(MethodNode m:c.methods) {
                if(file.equals("WeaponMuzzle")&&m.name.equals("capture")){
                    InsnList code=new InsnList();for(int n=0;n<4;n++)code.add(new VarInsnNode(ALOAD,n));code.add(new MethodInsnNode(INVOKESTATIC,base+"GunPivot","capture","(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/tacz/guns/client/model/BedrockGunModel;)V",false));m.instructions.insert(code);
                }
                if(file.equals("TabletScreen")&&m.name.equals("brand"))m.instructions.insert(new IincInsnNode(2,-4));
                if(file.equals("DeepLineMap")&&m.name.equals("rooms")) {
                    InsnList code=new InsnList();for(int n=0;n<3;n++)code.add(new VarInsnNode(ALOAD,n));code.add(new VarInsnNode(ILOAD,3));
                    code.add(new MethodInsnNode(INVOKESTATIC,helper,"rooms","(Lnet/minecraft/client/gui/GuiGraphics;Ljava/lang/Object;Ljava/lang/Object;I)V",false));code.add(new InsnNode(RETURN));straight(m,code);
                }
                if(file.equals("DeepLineMap")&&m.name.equals("needle")) {
                    MethodNode wrapper=new MethodNode(ASM9,m.access,"needle",m.desc,null,null);m.name="needleOriginal";
                    InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(new VarInsnNode(FLOAD,1));code.add(new VarInsnNode(FLOAD,2));code.add(new VarInsnNode(ALOAD,3));code.add(new VarInsnNode(DLOAD,4));code.add(new VarInsnNode(DLOAD,6));code.add(new VarInsnNode(FLOAD,8));
                    code.add(new MethodInsnNode(INVOKESTATIC,helper,"needle","(Ljava/lang/Object;FFLjava/lang/Object;DDF)V",false));code.add(new InsnNode(RETURN));straight(wrapper,code);added.add(wrapper);
                }
                for(AbstractInsnNode i:m.instructions.toArray()) {
                    if(file.equals("TeammateFrames")&&m.name.equals("inView")&&i instanceof LdcInsnNode ldc&&Double.valueOf(96.0).equals(ldc.cst))m.instructions.set(i,new MethodInsnNode(INVOKESTATIC,helper,"indicatorReach","()D",false));
                    if(file.equals("BodyMotion")&&m.name.equals("followWeapon")&&i instanceof LdcInsnNode ldc&&ldc.cst instanceof Float f){
                        if(f==.65f)ldc.cst=3.5f; // smaller hip deadzone ~4 degrees
                        if(f==.45f)ldc.cst=2.25f;
                        if(f==.08f)ldc.cst=1.125f; // ADS deadzone half hip size
                        if(f==.1f&&i.getPrevious() instanceof LdcInsnNode prev&&prev.cst instanceof Float pf&&(pf==.65f||pf==3.5f))ldc.cst=1.75f;
                        if(f==6.5f)ldc.cst=17f; // ADS safety cap must exceed the deadzone
                        if(f==4f)ldc.cst=10f;
                    }
                    if(file.equals("BodyMotion")&&m.name.equals("applyWeaponInertia")&&i instanceof MethodInsnNode invoke&&invoke.name.equals("rotateAround")){
                        m.instructions.insertBefore(i,new VarInsnNode(ALOAD,0));m.instructions.set(i,new MethodInsnNode(INVOKESTATIC,base+"GunPivot","rotate","(Lcom/mojang/blaze3d/vertex/PoseStack;Lorg/joml/Quaternionf;FFFLnet/minecraft/client/player/LocalPlayer;)V",false));
                    }
                    if(file.equals("BodyMotion")&&m.name.equals("followWeapon")&&i instanceof MethodInsnNode invoke&&invoke.owner.equals("org/joml/Quaternionf")&&invoke.name.equals("mul")){
                        InsnList code=new InsnList();code.add(new InsnNode(DUP));code.add(new VarInsnNode(FLOAD,10));code.add(new VarInsnNode(ILOAD,14));code.add(new MethodInsnNode(INVOKESTATIC,base+"AdsAlignment","align","(Lorg/joml/Quaternionf;FZ)V",false));m.instructions.insert(i,code);
                    }
                    if(file.equals("BodyMotion")&&m.name.equals("weaponDirection")&&i instanceof MethodInsnNode invoke&&invoke.name.equals("directionFromRotation")){
                        InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(new VarInsnNode(FLOAD,1));code.add(new FieldInsnNode(GETSTATIC,base+"BodyMotion","cameraPitch","F"));code.add(new FieldInsnNode(GETSTATIC,base+"BodyMotion","cameraYaw","F"));m.instructions.insertBefore(i,code);m.instructions.set(i,new MethodInsnNode(INVOKESTATIC,base+"AdsAlignment","direction","(FFLnet/minecraft/world/entity/LivingEntity;FFF)Lnet/minecraft/world/phys/Vec3;",false));
                    }
                    if(file.equals("OperationsScreen")&&m.name.equals("arrangeSettings")&&i.getOpcode()==RETURN){
                        InsnList code=new InsnList();code.add(new VarInsnNode(ALOAD,0));code.add(new MethodInsnNode(INVOKESTATIC,helper,"settings","(Ljava/lang/Object;)V",false));m.instructions.insertBefore(i,code);
                    }
                    if(file.equals("LineClient")&&m.name.equals("drawCombatSignals")&&i instanceof VarInsnNode v&&v.getOpcode()==ISTORE&&v.var==5){
                        m.instructions.insertBefore(i,new MethodInsnNode(INVOKESTATIC,helper,"droneBottom","(I)I",false));
                    }
                    if(file.equals("MenuTheme")&&m.name.equals("bootMark")&&(i.getOpcode()==ICONST_1||i.getOpcode()==ICONST_3))m.instructions.set(i,new IntInsnNode(BIPUSH,i.getOpcode()==ICONST_1?11:13));
                    if(file.equals("TeammateFrames")&&List.of("begin","capture","useRecordedLens","render","clear").contains(m.name)&&i.getOpcode()==RETURN){
                        InsnList code=new InsnList();int local=0;
                        for(Type arg:Type.getArgumentTypes(m.desc)){code.add(new VarInsnNode(arg.getOpcode(ILOAD),local));local+=arg.getSize();}
                        code.add(new MethodInsnNode(INVOKESTATIC,base+"EnemyFrames",m.name,m.desc,false));m.instructions.insertBefore(i,code);
                    }
                }
            }
            c.methods.addAll(added);ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);Files.write(p,w.toByteArray());
        }
    }

}
