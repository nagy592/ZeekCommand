package app.carrules;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Small reflection helpers for the car probe. Everything here only looks; nothing here changes the car. */
final class Refl {
    /** An integer constant found on a class, such as a sensor type or function id. */
    static final class Const {
        final String owner;
        final String name;
        final int value;

        Const(String owner, String name, int value) {
            this.owner = owner;
            this.name = name;
            this.value = value;
        }

        String shortOwner() {
            int dot = owner.lastIndexOf('.');
            return dot >= 0 ? owner.substring(dot + 1) : owner;
        }
    }

    // Names that could carry personal data are never read or printed.
    private static final Pattern SENSITIVE = Pattern.compile(
            "(?:^|[a-z_])(?:Vin|VIN|Serial|SERIAL|Imei|IMEI|Imsi|IMSI|Iccid|ICCID|Mac|MAC|Plate|PLATE|Token|TOKEN"
                    + "|Password|PASSWORD|Account|ACCOUNT|Phone|PHONE|Latitude|LATITUDE|Longitude|LONGITUDE"
                    + "|Gps|GPS|Location|LOCATION|Secret|SECRET"
                    + "|UserId|USERID|USER_ID|UserName|USERNAME|USER_NAME|UserProfile|USER_PROFILE|Uid|UID"
                    + "|Face|FACE|Nickname|NICKNAME|Email|EMAIL)(?![a-z])");

    private static final String[] NOT_READ_ONLY = {
        "set", "register", "unregister", "start", "stop", "request", "send", "update", "enable", "disable",
        "open", "close", "reset", "write", "control", "switch", "toggle", "connect", "release", "destroy",
        "clear", "delete", "remove", "add", "put", "post", "notify", "cancel", "apply", "execute", "trigger",
        "launch", "play", "pause", "lock", "unlock"
    };

    private Refl() {}

    static Class<?> cls(String name) {
        try {
            return Class.forName(name);
        } catch (Throwable t) {
            return null;
        }
    }

    static boolean sensitive(String name) {
        return name != null && SENSITIVE.matcher(name).find();
    }

    /** True only for names that read: get..., is..., has..., query..., read... and nothing that sounds like a change. */
    static boolean readOnlyName(String name) {
        String l = name.toLowerCase(Locale.ROOT);
        boolean reads = l.startsWith("get") || l.startsWith("is") || l.startsWith("has")
                || l.startsWith("query") || l.startsWith("read");
        if (!reads) return false;
        for (String bad : NOT_READ_ONLY) {
            if (l.contains(bad)) return false;
        }
        return true;
    }

    static Method[] methods(Class<?> c) {
        try {
            return c.getMethods();
        } catch (Throwable t) {
            return new Method[0];
        }
    }

    static Method find(Class<?> c, String name, Class<?>... params) {
        for (Method m : methods(c)) {
            try {
                if (m.getName().equals(name) && Arrays.equals(m.getParameterTypes(), params)) return m;
            } catch (Throwable ignored) {
                // A method whose types cannot be loaded is skipped.
            }
        }
        return null;
    }

    static List<Method> sortedMethods(Class<?> c) {
        List<Method> list = new ArrayList<Method>(Arrays.asList(methods(c)));
        Collections.sort(list, new Comparator<Method>() {
            @Override
            public int compare(Method a, Method b) {
                return a.getName().compareTo(b.getName());
            }
        });
        return list;
    }

    /** Calls a method; any failure, including linkage errors, comes out as an Exception. */
    static Object callEx(Object target, Method m, Object... args) throws Exception {
        try {
            m.setAccessible(true);
        } catch (Throwable ignored) {
            // Public methods work without it.
        }
        try {
            return m.invoke(target, args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            if (cause instanceof Exception) throw (Exception) cause;
            throw new Exception(cause.getClass().getSimpleName() + ": " + cause.getMessage());
        } catch (Exception e) {
            throw e;
        } catch (Throwable t) {
            throw new Exception(t.getClass().getSimpleName() + ": " + t.getMessage());
        }
    }

    static String brief(Throwable t) {
        String message = t.getMessage();
        String text = t.getClass().getSimpleName() + (message == null ? "" : ": " + message);
        return cut(text, 160);
    }

    static String cut(String s, int max) {
        if (s == null) return "null";
        String flat = s.replace('\n', ' ');
        return flat.length() <= max ? flat : flat.substring(0, max) + "...";
    }

    static String hex(int v) {
        return String.format(Locale.ROOT, "0x%08X", v);
    }

    // "SomeClass@1f3a9c": the number is different for every new object and would look like a change.
    private static final Pattern OBJECT_HASH = Pattern.compile("(?<=[\\w$\\];])@[0-9a-f]{4,8}(?![\\w.-])");

    /** Turns any value into one short line of text that stays the same while the value does. */
    static String show(Object v) {
        try {
            String plain = plainObject(v);
            if (plain != null) return plain;
            return OBJECT_HASH.matcher(text(v)).replaceAll("");
        } catch (Throwable t) {
            return "(cannot print " + (v == null ? "null" : v.getClass().getName()) + ")";
        }
    }

    /**
     * For an object that does not describe itself, lists what its simple getters say, so that a real change
     * inside it is still visible. Returns null for anything else.
     */
    private static String plainObject(Object v) {
        if (v == null || v.getClass().isArray() || v instanceof Collection) return null;
        String own = v.getClass().getName() + "@" + Integer.toHexString(v.hashCode());
        if (!own.equals(String.valueOf(v))) return null;
        StringBuilder sb = new StringBuilder(v.getClass().getSimpleName()).append('{');
        int shown = 0;
        for (Method m : sortedMethods(v.getClass())) {
            if (shown >= 8) break;
            Class<?> r = m.getReturnType();
            if (m.getParameterTypes().length != 0 || m.getDeclaringClass() == Object.class) continue;
            if (!(r.isPrimitive() && r != void.class) && r != String.class) continue;
            if (m.getName().equals("hashCode") || !readOnlyName(m.getName()) || sensitive(m.getName())) continue;
            try {
                String value = cut(String.valueOf(callEx(v, m)), 40);
                sb.append(shown == 0 ? "" : ", ").append(m.getName()).append('=').append(value);
                shown++;
            } catch (Exception ignored) {
                // A getter that fails is left out.
            }
        }
        return sb.append('}').toString();
    }

    private static String text(Object v) {
        try {
            if (v == null) return "null";
            if (v instanceof Integer || v instanceof Short || v instanceof Byte) {
                int i = ((Number) v).intValue();
                return i + " (0x" + Integer.toHexString(i) + ")";
            }
            if (v instanceof Long) return v + " (0x" + Long.toHexString((Long) v) + ")";
            if (v.getClass().isArray()) {
                int n = Array.getLength(v);
                StringBuilder sb = new StringBuilder("[");
                for (int i = 0; i < n && i < 24; i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(Array.get(v, i));
                }
                if (n > 24) sb.append(", ... ").append(n).append(" items");
                return sb.append(']').toString();
            }
            if (v instanceof Collection) {
                Collection<?> c = (Collection<?>) v;
                StringBuilder sb = new StringBuilder("[");
                int i = 0;
                for (Object o : c) {
                    if (i++ >= 24) {
                        sb.append(", ... ").append(c.size()).append(" items");
                        break;
                    }
                    if (i > 1) sb.append(", ");
                    sb.append(cut(String.valueOf(o), 60));
                }
                return sb.append(']').toString();
            }
            return cut(String.valueOf(v), 240);
        } catch (Throwable t) {
            return "(cannot print " + v.getClass().getName() + ")";
        }
    }

    private static String types(Class<?>[] ts) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ts.length; i++) {
            if (i > 0) sb.append(", ");
            sb.append(ts[i].getSimpleName());
        }
        return sb.toString();
    }

    /** Lists a class: what it extends, its constructors and its methods. This is how new signals are discovered. */
    static String describe(Class<?> c) {
        StringBuilder sb = new StringBuilder();
        try {
            sb.append("  class ").append(c.getName());
            Class<?> sup = c.getSuperclass();
            if (sup != null && sup != Object.class) sb.append(" extends ").append(sup.getName());
            Class<?>[] ifs = c.getInterfaces();
            if (ifs.length > 0) {
                sb.append(" implements ");
                for (int i = 0; i < ifs.length; i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(ifs[i].getName());
                }
            }
            sb.append('\n');
        } catch (Throwable t) {
            sb.append("  class ").append(c.getName()).append(" (details unavailable)\n");
        }
        try {
            for (Constructor<?> k : c.getDeclaredConstructors()) {
                sb.append("    new(").append(types(k.getParameterTypes())).append(")\n");
            }
        } catch (Throwable t) {
            sb.append("    (constructors unavailable: ").append(brief(t)).append(")\n");
        }
        try {
            List<Method> ms = new ArrayList<Method>(Arrays.asList(c.getDeclaredMethods()));
            Collections.sort(ms, new Comparator<Method>() {
                @Override
                public int compare(Method a, Method b) {
                    return a.getName().compareTo(b.getName());
                }
            });
            int shown = 0;
            for (Method m : ms) {
                if (shown++ >= 300) {
                    sb.append("    ... ").append(ms.size()).append(" methods in all\n");
                    break;
                }
                sb.append("    ").append(Modifier.isStatic(m.getModifiers()) ? "static " : "")
                        .append(m.getReturnType().getSimpleName()).append(' ').append(m.getName())
                        .append('(').append(types(m.getParameterTypes())).append(")\n");
            }
        } catch (Throwable t) {
            sb.append("    (methods unavailable: ").append(brief(t)).append(")\n");
        }
        return sb.toString();
    }

    /** Collects public static final int constants from a class, its nested classes, interfaces and parents. */
    static void collectConstants(Class<?> c, List<Const> out, Set<Class<?>> seen, int depth) {
        if (c == null || depth > 4 || !seen.add(c)) return;
        String name = c.getName();
        if (name.startsWith("java.") || name.startsWith("javax.") || name.startsWith("android.os.")
                || name.startsWith("android.content.") || name.startsWith("kotlin.")) {
            return;
        }
        try {
            for (Field f : c.getDeclaredFields()) {
                int mod = f.getModifiers();
                if (Modifier.isStatic(mod) && Modifier.isFinal(mod) && f.getType() == int.class) {
                    try {
                        f.setAccessible(true);
                        out.add(new Const(name, f.getName(), f.getInt(null)));
                    } catch (Throwable ignored) {
                        // Skip constants that cannot be read.
                    }
                }
            }
        } catch (Throwable ignored) {
            // Skip classes whose fields cannot be listed.
        }
        try {
            for (Class<?> nested : c.getDeclaredClasses()) collectConstants(nested, out, seen, depth + 1);
        } catch (Throwable ignored) {
            // Nested classes are optional.
        }
        try {
            for (Class<?> i : c.getInterfaces()) collectConstants(i, out, seen, depth + 1);
        } catch (Throwable ignored) {
            // Interfaces are optional.
        }
        try {
            collectConstants(c.getSuperclass(), out, seen, depth + 1);
        } catch (Throwable ignored) {
            // Parents are optional.
        }
    }
}
