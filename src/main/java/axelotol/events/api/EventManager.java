package axelotol.events.api;

import axelotol.events.api.events.Event;
import axelotol.events.api.events.EventStoppable;
import axelotol.util.panic.SelfDestructGuard;
import axelotol.util.perf.Lag;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.InaccessibleObjectException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class EventManager {
    public static volatile boolean hasPacketListeners = false;
    private static final MethodType CALL = MethodType.methodType(void.class, Event.class);
    private static final Map<Class<? extends Event>, MethodData[]> REGISTRY = new ConcurrentHashMap<>();
    private static final Object LOCK = new Object();
    private static final ClassValue<Method[]> METHODS = new ClassValue<>() {
        @Override
        protected Method[] computeValue(Class<?> type) {
            return Arrays.stream(type.getDeclaredMethods()).filter(method -> !isMethodBad(method)).toArray(Method[]::new);
        }
    };

    public EventManager() {
        cleanMap(false);
    }

    public static void register(Object object) {
        for (Method method : METHODS.get(object.getClass())) {
            register(method, object);
        }
    }

    public static void register(Object object, Class<? extends Event> eventClass) {
        for (Method method : METHODS.get(object.getClass())) {
            if (method.getParameterTypes()[0] != eventClass) continue;
            register(method, object);
        }
    }

    public static void unregister(Object object) {
        synchronized (LOCK) {
            for (Class<? extends Event> type : REGISTRY.keySet()) {
                strip(type, object);
            }
        }
    }

    public static void unregister(Object object, Class<? extends Event> eventClass) {
        synchronized (LOCK) {
            strip(eventClass, object);
        }
    }

    public static void removeEntry(Class<? extends Event> indexClass) {
        synchronized (LOCK) {
            REGISTRY.remove(indexClass);
            updateFlags();
        }
    }

    public static void cleanMap(boolean onlyEmptyEntries) {
        synchronized (LOCK) {
            if (onlyEmptyEntries) REGISTRY.entrySet().removeIf(entry -> entry.getValue().length == 0);
            else REGISTRY.clear();
            updateFlags();
        }
    }

    public static Event callEvent(Event event) {
        if (SelfDestructGuard.isActive()
                || axelotol.util.media.CaptureContext.isCleanPass()) return event;
        MethodData[] list = REGISTRY.get(event.getClass());
        if (list == null || list.length == 0) return event;
        EventStoppable stoppable = event instanceof EventStoppable stopped ? stopped : null;
        boolean time = Lag.armed;
        for (MethodData data : list) {
            long start = time ? System.nanoTime() : 0L;
            try {
                data.call(event);
            } catch (Throwable error) {
                data.fail(error);
            }
            if (time) Lag.add(data.slot, start);
            if (stoppable != null && stoppable.isStopped()) break;
        }
        return event;
    }

    private static void updateFlags() {
        MethodData[] packets = REGISTRY.get(axelotol.events.impl.PacketEvent.class);
        hasPacketListeners = packets != null && packets.length > 0;
    }

    private static void register(Method method, Object object) {
        @SuppressWarnings("unchecked")
        Class<? extends Event> type = (Class<? extends Event>) method.getParameterTypes()[0];
        synchronized (LOCK) {
            MethodData[] current = REGISTRY.get(type);
            if (current != null) {
                for (MethodData data : current) {
                    if (data.source == object && data.method.equals(method)) return;
                }
            }
            MethodData data = new MethodData(object, method, method.getAnnotation(EventHandler.class).value());
            MethodData[] next = insert(current, data);
            REGISTRY.put(type, next);
            updateFlags();
        }
    }

    private static void strip(Class<? extends Event> type, Object object) {
        MethodData[] current = REGISTRY.get(type);
        if (current == null) return;
        int keep = 0;
        for (MethodData data : current) if (data.source != object) keep++;
        if (keep == current.length) return;
        if (keep == 0) {
            REGISTRY.remove(type);
            updateFlags();
            return;
        }
        MethodData[] next = new MethodData[keep];
        int index = 0;
        for (MethodData data : current) if (data.source != object) next[index++] = data;
        REGISTRY.put(type, next);
        updateFlags();
    }

    private static MethodData[] insert(MethodData[] current, MethodData data) {
        int size = current == null ? 0 : current.length;
        MethodData[] next = new MethodData[size + 1];
        int at = size;
        for (int index = 0; index < size; index++) {
            if (current[index].priority > data.priority) {
                at = index;
                break;
            }
        }
        if (size > 0 && at > 0) System.arraycopy(current, 0, next, 0, at);
        next[at] = data;
        if (size > at) System.arraycopy(current, at, next, at + 1, size - at);
        return next;
    }

    private static boolean isMethodBad(Method method) {
        return method.getParameterCount() != 1 || !method.isAnnotationPresent(EventHandler.class)
                || !Event.class.isAssignableFrom(method.getParameterTypes()[0]);
    }

    private static MethodHandle bind(Method method, Object object) {
        boolean stat = Modifier.isStatic(method.getModifiers());
        MethodHandle handle = null;
        if (Modifier.isPublic(method.getModifiers()) && Modifier.isPublic(method.getDeclaringClass().getModifiers())) {
            try {
                handle = MethodHandles.publicLookup().unreflect(method);
            } catch (IllegalAccessException ignored) {}
        }
        if (handle == null) {
            try {
                handle = MethodHandles.privateLookupIn(method.getDeclaringClass(), MethodHandles.lookup()).unreflect(method);
            } catch (IllegalAccessException | SecurityException | InaccessibleObjectException ignored) {}
        }
        if (handle == null) {
            try {
                method.setAccessible(true);
                handle = MethodHandles.lookup().unreflect(method);
            } catch (IllegalAccessException | InaccessibleObjectException ignored) {
                return null;
            }
        }
        if (!stat) handle = handle.bindTo(object);
        return handle.asType(CALL);
    }

    private static final class MethodData {
        final Object source;
        final Method method;
        final MethodHandle handle;
        final byte priority;
        final int slot;
        final String name;
        long lastFail;

        MethodData(Object source, Method method, byte priority) {
            this.source = source;
            this.method = method;
            this.handle = bind(method, source);
            this.priority = priority;
            String owner = source.getClass().getSimpleName();
            if (owner.isEmpty()) owner = source.getClass().getName();
            this.name = owner + "." + method.getName();
            this.slot = Lag.slot(name);
            if (handle == null) method.setAccessible(true);
        }

        void call(Event event) throws Throwable {
            if (handle != null) handle.invokeExact(event);
            else method.invoke(source, event);
        }

        void fail(Throwable error) {
            long now = System.nanoTime();
            if (now - lastFail < 5_000_000_000L) return;
            lastFail = now;
            Throwable cause = error instanceof InvocationTargetException wrapped && wrapped.getCause() != null
                    ? wrapped.getCause() : error;
            Lag.LOG.warn("Слушатель {} упал", name, cause);
        }
    }
}
