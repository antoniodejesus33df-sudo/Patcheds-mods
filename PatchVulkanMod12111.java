import java.io.*;
import java.util.*;
import java.util.zip.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/**
 * Parches de VulkanMod 0.6.8+1.21.11 (Android, Endiq-jar) para GPUs con Vulkan 1.1 (LGPL-3.0, igual que VulkanMod).
 *  1. Queue: si el driver no marca ninguna cola como "transfer", usar la de graficos.
 *  2. SPIRVUtils: compilar los shaders para Vulkan 1.1 en vez de 1.2.
 * Uso: java --add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED
 *      --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED PatchVulkanMod12111.java entrada.jar salida.jar
 */
public class PatchVulkanMod12111 {
    static final String QUEUE = "net/vulkanmod/vulkan/queue/Queue";

    public static void main(String[] args) throws IOException {
        int done = 0;
        try (ZipFile in = new ZipFile(args[0]); ZipOutputStream out = new ZipOutputStream(new FileOutputStream(args[1]))) {
            for (ZipEntry e : Collections.list(in.entries())) {
                byte[] data = in.getInputStream(e).readAllBytes();
                if (e.getName().equals(QUEUE + ".class")) { data = patch(data, PatchVulkanMod12111::queue); done++; }
                if (e.getName().equals("net/vulkanmod/vulkan/shader/SpirvCompiler.class")) { data = patch(data, PatchVulkanMod12111::shaders); done++; }
                if (e.getName().equals("fabric.mod.json"))
                    data = new String(data, "UTF-8").replace("\"0.6.8+1.21.11-dev-android\"", "\"0.6.8+1.21.11-vk11\"").getBytes("UTF-8");
                out.putNextEntry(new ZipEntry(e.getName()));
                out.write(data);
                out.closeEntry();
            }
        }
        if (done != 2) throw new IllegalStateException("Clases parcheadas: " + done + " de 2");
        System.out.println("OK: " + args[1]);
    }

    interface Fix { boolean apply(MethodNode m); }

    static byte[] patch(byte[] data, Fix fix) {
        ClassNode c = new ClassNode();
        new ClassReader(data).accept(c, 0);
        int n = 0;
        for (MethodNode m : c.methods) if (fix.apply(m)) n++;
        if (n != 1) throw new IllegalStateException(c.name + ": " + n + " coincidencias, se esperaba 1");
        ClassWriter w = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        c.accept(w);
        return w.toByteArray();
    }

    // throw new RuntimeException("...transfer...")  ->  transferIndex = indices.graphicsFamily
    static boolean queue(MethodNode m) {
        for (AbstractInsnNode i : m.instructions.toArray()) {
            if (!(i instanceof LdcInsnNode l) || !"Failed to find queue family with transfer support".equals(l.cst)) continue;
            AbstractInsnNode first = i.getPrevious().getPrevious(); // NEW, DUP
            AbstractInsnNode athrow = i.getNext().getNext();       // INVOKESPECIAL, ATHROW
            if (first.getOpcode() != NEW || athrow.getOpcode() != ATHROW) throw new IllegalStateException("Codigo inesperado");
            VarInsnNode store = null;
            for (AbstractInsnNode j = athrow.getNext(); j != null; j = j.getNext())
                if (j instanceof VarInsnNode v && v.getOpcode() == ILOAD) { store = v; break; }
            InsnList fixed = new InsnList();
            fixed.add(new VarInsnNode(ALOAD, 1));
            fixed.add(new FieldInsnNode(GETFIELD, QUEUE + "$QueueFamilyIndices", "graphicsFamily", "I"));
            fixed.add(new VarInsnNode(ISTORE, store.var));
            m.instructions.insertBefore(first, fixed);
            for (AbstractInsnNode j = first; ; ) {
                AbstractInsnNode next = j.getNext();
                m.instructions.remove(j);
                if (j == athrow) break;
                j = next;
            }
            return true;
        }
        return false;
    }

    // shaderc_compile_options_set_target_env(options, vulkan, VK_API_VERSION_1_1)
    static boolean shaders(MethodNode m) {
        for (AbstractInsnNode i : m.instructions.toArray()) {
            if (!(i instanceof MethodInsnNode call) || !call.name.equals("shaderc_compile_options_set_target_env")) continue;
            AbstractInsnNode version = i.getPrevious(), target = version.getPrevious();
            m.instructions.set(version, new LdcInsnNode((1 << 22) | (1 << 12)));
            m.instructions.set(target, new InsnNode(ICONST_0));
            return true;
        }
        return false;
    }
}
