package annina.test;

import net.fabricmc.loader.impl.transformer.PackageAccessFixer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;

/**
 * 单独进程中的布局测试入口，只读取开发环境类。无需启动客户端或服务器。
 * 正式游戏由 Fabric Loader 处理映射后的包可见性，并在原版注册表冻结前运行模组入口。
 * 这里仅在测试类加载器内模拟这两步，既不改写磁盘上的游戏 jar，也不加载游戏 Mixin。
 */
public final class LayoutBootstrap extends ClassLoader {
    private static final String CHECK = "annina.world.generation.chunk_generator.CheckLayouts";

    public static void main(String[] args) throws Throwable {
        LayoutBootstrap loader = new LayoutBootstrap();
        Thread.currentThread().setContextClassLoader(loader);
        try {
            loader.loadClass(CHECK).getMethod("main", String[].class).invoke(null, (Object) args);
        } catch (InvocationTargetException failed) {
            throw failed.getCause();
        }
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (!name.startsWith("net.minecraft.") && !name.startsWith("annina.") && !name.startsWith("net.fabricmc.fabric.")) {
            return super.loadClass(name, resolve);
        }
        synchronized (getClassLoadingLock(name)) {
            Class<?> type = findLoadedClass(name);
            if (type == null) {
                try (var input = getResourceAsStream(name.replace('.', '/') + ".class")) {
                    if (input == null) throw new ClassNotFoundException(name);
                    byte[] bytes = input.readAllBytes();
                    if (name.startsWith("net.minecraft.")) bytes = transform(name, bytes);
                    type = defineClass(name, bytes, 0, bytes.length);
                } catch (IOException ex) {
                    throw new ClassNotFoundException(name, ex);
                }
            }
            if (resolve) resolveClass(type);
            return type;
        }
    }

    private static byte[] transform(String name, byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, 0);
        ClassVisitor visitor = new PackageAccessFixer(Opcodes.ASM9, writer);
        if (name.equals("net.minecraft.Bootstrap")) visitor = beforeRegistryFreeze(visitor);
        reader.accept(visitor, 0);
        return writer.toByteArray();
    }

    private static ClassVisitor beforeRegistryFreeze(ClassVisitor next) {
        return new ClassVisitor(Opcodes.ASM9, next) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                var method = super.visitMethod(access, name, descriptor, signature, exceptions);
                if (!name.equals("initialize")) return method;
                return new MethodVisitor(Opcodes.ASM9, method) {
                    @Override
                    public void visitMethodInsn(int opcode, String owner, String target, String desc, boolean isInterface) {
                        if (owner.equals("net/minecraft/registry/Registries") && target.equals("bootstrap")) {
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, CHECK.replace('.', '/'), "register", "()V", false);
                        }
                        super.visitMethodInsn(opcode, owner, target, desc, isInterface);
                    }
                };
            }
        };
    }
}

