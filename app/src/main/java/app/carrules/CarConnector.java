package app.carrules;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Opens the head unit maker's car interface (ECARX AdaptAPI) by reflection and finds its parts: the sensor part
 * and the function part that {@link CarLink} reads and writes through. Nothing here is written to the car.
 */
final class CarConnector {
    private final Context ctx;
    private final ExecutorService pool = Executors.newCachedThreadPool(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "car-call");
            t.setDaemon(true);
            return t;
        }
    });

    CarConnector(Context context) {
        this.ctx = context.getApplicationContext();
    }

    /** A connected car object, or null. */
    Object openCar() {
        Class<?> carCls = Refl.cls(CarLink.CAR_CLASS);
        if (carCls == null) return null;
        return createCar(carCls);
    }

    Map<String, Object> partsOf(Object car) {
        return managers(car);
    }

    private Object createCar(Class<?> carCls) {
        List<Method> factories = new ArrayList<Method>();
        for (Method m : Refl.methods(carCls)) {
            try {
                if (!Modifier.isStatic(m.getModifiers())) continue;
                Class<?> r = m.getReturnType();
                if (r == Void.TYPE || r.isPrimitive()) continue;
                String n = m.getName().toLowerCase(Locale.ROOT);
                if (n.startsWith("create") || n.equals("getinstance") || n.equals("newinstance") || n.equals("init")) {
                    factories.add(m);
                }
            } catch (Throwable ignored) {
                // Skip methods whose types cannot be loaded.
            }
        }
        Collections.sort(factories, new Comparator<Method>() {
            @Override
            public int compare(Method a, Method b) {
                return a.getParameterTypes().length - b.getParameterTypes().length;
            }
        });
        for (Method m : factories) {
            try {
                Object[] args = fillAll(m.getParameterTypes());
                Object made = Refl.callEx(null, m, args);
                if (made != null && prepare(made)) return made;
            } catch (Exception e) {
                // Try the next way of building the car object.
            }
        }
        List<Constructor<?>> constructors = new ArrayList<Constructor<?>>();
        try {
            constructors.addAll(Arrays.asList(carCls.getDeclaredConstructors()));
        } catch (Throwable t) {
            // No constructors to try.
        }
        Collections.sort(constructors, new Comparator<Constructor<?>>() {
            @Override
            public int compare(Constructor<?> a, Constructor<?> b) {
                return a.getParameterTypes().length - b.getParameterTypes().length;
            }
        });
        for (Constructor<?> k : constructors) {
            try {
                k.setAccessible(true);
                Object made = k.newInstance(fillAll(k.getParameterTypes()));
                if (prepare(made)) return made;
            } catch (Throwable t) {
                // Try the next constructor.
            }
        }
        return null;
    }

    /** Connects the car object if it has connect(), then waits a few seconds for its parts to appear. */
    private boolean prepare(Object car) {
        final Object target = car;
        Method connect = Refl.find(car.getClass(), "connect");
        if (connect != null) {
            final Method connectM = connect;
            try {
                timed(new Callable<Object>() {
                    @Override
                    public Object call() throws Exception {
                        return Refl.callEx(target, connectM);
                    }
                }, 4000);
            } catch (Exception e) {
                // The car may connect by itself; the parts are waited for below.
            }
        }
        long end = System.currentTimeMillis() + 6000;
        while (true) {
            if (!managers(car).isEmpty()) return true;
            if (System.currentTimeMillis() > end) break;
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                break;
            }
        }
        return false;
    }

    /** Every read-only getter of the car object that returns an object: the function part, the sensor part and so on. */
    private Map<String, Object> managers(Object car) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        final Object target = car;
        for (Method m : Refl.sortedMethods(car.getClass())) {
            try {
                if (m.getParameterTypes().length != 0) continue;
                Class<?> r = m.getReturnType();
                if (r.isPrimitive() || r == String.class || r == Void.TYPE || Number.class.isAssignableFrom(r)
                        || r == Boolean.class || r == Object.class) {
                    continue;
                }
                String n = m.getName();
                if (n.equals("getClass") || !Refl.readOnlyName(n) || Refl.sensitive(n)) continue;
                final Method method = m;
                Object value = timed(new Callable<Object>() {
                    @Override
                    public Object call() throws Exception {
                        return Refl.callEx(target, method);
                    }
                }, 2500);
                // An Android Context is not a part of the car; its getters only add noise to COMPARE.
                if (value != null && !(value instanceof Context)) map.put(n, value);
            } catch (Exception ignored) {
                // A getter that fails or hangs is simply not a usable part.
            } catch (Throwable ignored) {
                // Linkage problems too.
            }
        }
        return map;
    }

    private Object[] fillAll(Class<?>[] types) {
        Object[] args = new Object[types.length];
        for (int i = 0; i < types.length; i++) args[i] = fill(types[i]);
        return args;
    }

    private Object fill(final Class<?> t) {
        if (t == Context.class || t == android.content.ContextWrapper.class) return ctx;
        if (t == android.app.Application.class && ctx instanceof android.app.Application) return ctx;
        if (t == Handler.class) return new Handler(Looper.getMainLooper());
        if (t == Looper.class) return Looper.getMainLooper();
        if (t == Executor.class) {
            final Handler handler = new Handler(Looper.getMainLooper());
            return new Executor() {
                @Override
                public void execute(Runnable command) {
                    handler.post(command);
                }
            };
        }
        if (t == String.class) return ctx.getPackageName();
        if (t == boolean.class) return Boolean.FALSE;
        if (t == int.class) return Integer.valueOf(0);
        if (t == long.class) return Long.valueOf(5000L);
        if (t == float.class) return Float.valueOf(0f);
        if (t == double.class) return Double.valueOf(0d);
        if (t == short.class) return Short.valueOf((short) 0);
        if (t == byte.class) return Byte.valueOf((byte) 0);
        if (t == char.class) return Character.valueOf((char) 0);
        if (t.isInterface()) {
            try {
                return Proxy.newProxyInstance(ctx.getClassLoader(), new Class<?>[] {t}, new java.lang.reflect.InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        return defaultFor(method.getReturnType());
                    }
                });
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }

    private static Object defaultFor(Class<?> r) {
        if (r == boolean.class) return Boolean.FALSE;
        if (r == int.class) return Integer.valueOf(0);
        if (r == long.class) return Long.valueOf(0L);
        if (r == float.class) return Float.valueOf(0f);
        if (r == double.class) return Double.valueOf(0d);
        if (r == short.class) return Short.valueOf((short) 0);
        if (r == byte.class) return Byte.valueOf((byte) 0);
        if (r == char.class) return Character.valueOf((char) 0);
        return null;
    }

    private <T> T timed(Callable<T> task, long ms) throws Exception {
        Future<T> future = pool.submit(task);
        try {
            return future.get(ms, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw e;
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof Exception) throw (Exception) cause;
            throw e;
        }
    }
}
