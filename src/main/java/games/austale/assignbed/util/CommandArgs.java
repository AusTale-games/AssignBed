package games.austale.assignbed.util;

import com.hypixel.hytale.server.core.command.system.CommandContext;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class CommandArgs {

    private CommandArgs() {
    }

    public static List<String> resolve(CommandContext context, String commandName) {
        Object result = ReflectionUtil.tryInvoke(context, "getArguments");
        if (result == null) {
            result = ReflectionUtil.tryInvoke(context, "getArgs");
        }
        if (result == null) {
            result = ReflectionUtil.tryInvoke(context, "getCommandArgs");
        }
        if (result == null) {
            result = ReflectionUtil.tryInvoke(context, "getRawArgs");
        }
        if (result == null) {
            result = ReflectionUtil.tryInvoke(context, "getInputString");
        }
        if (result == null) {
            result = ReflectionUtil.tryInvoke(context, "getInput");
        }
        if (result == null) {
            result = ReflectionUtil.tryInvoke(context, "getCommandLine");
        }

        if (result == null) {
            return Collections.emptyList();
        }
        if (result instanceof String[] array) {
            return new ArrayList<>(Arrays.asList(array));
        }
        if (result instanceof List<?> list) {
            List<String> args = new ArrayList<>();
            for (Object item : list) {
                if (item != null) {
                    args.add(item.toString());
                }
            }
            return args;
        }
        if (result instanceof Iterable<?> iterable) {
            List<String> args = new ArrayList<>();
            for (Object item : iterable) {
                if (item != null) {
                    args.add(item.toString());
                }
            }
            return args;
        }
        if (result instanceof String text) {
            return splitCommandLine(text, commandName);
        }
        return Collections.emptyList();
    }

    private static List<String> splitCommandLine(String text, String commandName) {
        if (text == null || text.isBlank()) {
            return Collections.emptyList();
        }
        String[] tokens = text.trim().split("\\s+");
        if (tokens.length == 0) {
            return Collections.emptyList();
        }
        if (commandName != null && commandName.equalsIgnoreCase(stripSlash(tokens[0]))) {
            if (tokens.length == 1) {
                return Collections.emptyList();
            }
            return new ArrayList<>(Arrays.asList(tokens).subList(1, tokens.length));
        }
        return new ArrayList<>(Arrays.asList(tokens));
    }

    private static String stripSlash(String value) {
        if (value == null) {
            return "";
        }
        return value.startsWith("/") ? value.substring(1) : value;
    }
}
