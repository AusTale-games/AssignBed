package games.austale.assignbed.util;

import java.lang.reflect.Method;

public final class ReflectionUtil {

    private ReflectionUtil() {
    }

    public static Object tryInvoke(Object target, String methodName, Object... args) {
        if (target == null) {
            return null;
        }
        Class<?> type = target.getClass();
        Method[] methods = type.getMethods();
        for (Method method : methods) {
            if (!method.getName().equals(methodName)) {
                continue;
            }
            Class<?>[] parameterTypes = method.getParameterTypes();
            if (parameterTypes.length != args.length) {
                continue;
            }
            if (!areCompatible(parameterTypes, args)) {
                continue;
            }
            try {
                return method.invoke(target, args);
            } catch (Exception ignored) {
                return null;
            }
        }
        return null;
    }

    public static boolean tryInvokeVoid(Object target, String methodName, Object... args) {
        if (target == null) {
            return false;
        }
        Class<?> type = target.getClass();
        Method[] methods = type.getMethods();
        for (Method method : methods) {
            if (!method.getName().equals(methodName)) {
                continue;
            }
            Class<?>[] parameterTypes = method.getParameterTypes();
            if (parameterTypes.length != args.length) {
                continue;
            }
            if (!areCompatible(parameterTypes, args)) {
                continue;
            }
            try {
                method.invoke(target, args);
                return true;
            } catch (Exception ignored) {
                return false;
            }
        }
        return false;
    }

    private static boolean areCompatible(Class<?>[] parameterTypes, Object[] args) {
        for (int index = 0; index < parameterTypes.length; index++) {
            Object arg = args[index];
            if (arg == null) {
                continue;
            }
            Class<?> parameterType = parameterTypes[index];
            if (parameterType.isPrimitive()) {
                if (!isWrapperForPrimitive(parameterType, arg.getClass())) {
                    return false;
                }
                continue;
            }
            if (!parameterType.isAssignableFrom(arg.getClass())) {
                return false;
            }
        }
        return true;
    }

    private static boolean isWrapperForPrimitive(Class<?> primitiveType, Class<?> wrapperType) {
        return (primitiveType == boolean.class && wrapperType == Boolean.class)
                || (primitiveType == byte.class && wrapperType == Byte.class)
                || (primitiveType == char.class && wrapperType == Character.class)
                || (primitiveType == short.class && wrapperType == Short.class)
                || (primitiveType == int.class && wrapperType == Integer.class)
                || (primitiveType == long.class && wrapperType == Long.class)
                || (primitiveType == float.class && wrapperType == Float.class)
                || (primitiveType == double.class && wrapperType == Double.class);
    }
}
