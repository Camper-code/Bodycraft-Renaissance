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
        System.out.println("Patch verified: " + variants + " geometry-stage sites; six-sector schedule; unified names; operation control removed");
    }
}
