package dev.waco0311.cosmowarp.util;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.waco0311.cosmowarp.Cosmonauticswarpdrive;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Calls Dimensional Sable's sub-level warp, whichever version is installed (see GitHub issue #5).
 *
 *  - Dimensional Sable 1.0.x (and the copy bundled in Cosmonautics 26.08.x):
 *      dev.egg.SubLevelWarper.WarpSubLevel(ServerSubLevel, ServerLevel, Vector3d)
 *  - Dimensional Sable 1.1.0+:
 *      dev.egg.dimensionalsable.SubLevelWarper.warpConnectedSubLevels(...)
 *
 * Resolved once by reflection, so one cosmowarp jar runs against either. The new method is
 * matched by name and by parameter types we can supply (sub-level, target level, and a position
 * as Vector3d / Vector3dc / Vec3), so a small signature difference doesn't break it.
 */
public final class SubLevelWarperCompat {

    private SubLevelWarperCompat() {}

    private static final String[][] CANDIDATES = {
            {"dev.egg.dimensionalsable.SubLevelWarper", "warpConnectedSubLevels"},
            {"dev.egg.dimensionalsable.SubLevelWarper", "warpSubLevel"},
            {"dev.egg.dimensionalsable.SubLevelWarper", "WarpSubLevel"},
            {"dev.egg.SubLevelWarper", "WarpSubLevel"},
    };

    private static Method method;
    private static boolean resolved;

    private static synchronized Method resolve() {
        if (resolved) return method;
        resolved = true;
        for (String[] c : CANDIDATES) {
            Class<?> cls;
            try {
                cls = Class.forName(c[0], false, SubLevelWarperCompat.class.getClassLoader());
            } catch (ClassNotFoundException e) {
                continue;
            }
            for (Method m : cls.getMethods()) {
                if (!m.getName().equals(c[1]) || !Modifier.isStatic(m.getModifiers())) continue;
                if (fits(m.getParameterTypes())) {
                    method = m;
                    Cosmonauticswarpdrive.LOGGER.info("cosmowarp: using {}.{}{}", c[0], c[1],
                            java.util.Arrays.toString(m.getParameterTypes()));
                    return method;
                }
            }
        }
        Cosmonauticswarpdrive.LOGGER.error("cosmowarp: no compatible Dimensional Sable SubLevelWarper found -- warps will fail");
        return null;
    }

    private static boolean fits(Class<?>[] p) {
        if (p.length != 3) return false;
        return p[0].isAssignableFrom(ServerSubLevel.class)
                && p[1].isAssignableFrom(ServerLevel.class)
                && (p[2].isAssignableFrom(Vector3d.class) || p[2] == Vec3.class);
    }

    /** @return true if a warper was found and called without throwing. */
    public static boolean warp(ServerSubLevel subLevel, ServerLevel destLevel, Vector3dc destPos) {
        Method m = resolve();
        if (m == null) return false;
        Object pos = m.getParameterTypes()[2] == Vec3.class
                ? new Vec3(destPos.x(), destPos.y(), destPos.z())
                : new Vector3d(destPos);
        try {
            m.invoke(null, subLevel, destLevel, pos);
            return true;
        } catch (ReflectiveOperationException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            if (cause instanceof RuntimeException re) throw re;
            throw new RuntimeException("Dimensional Sable warp failed", cause);
        }
    }
}
