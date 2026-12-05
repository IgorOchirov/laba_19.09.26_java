package bank.reflection;

import bank.annotations.Audited;
import bank.annotations.RequiresRole;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Этап 11: инспектор аннотаций через reflection.
 */
public class AnnotationInspector {

    public void inspect(Class<?> type) {
        describe(type).forEach(System.out::println);
    }

    public List<String> describe(Class<?> type) {
        Objects.requireNonNull(type, "Type must not be null");

        List<String> lines = new ArrayList<>();
        lines.add("Class: " + type.getName());
        lines.add("@Audited: " + type.isAnnotationPresent(Audited.class));
        lines.add("Declared methods:");

        for (Method method : type.getDeclaredMethods()) {
            lines.add(" - " + method.getName());

            RequiresRole role = method.getAnnotation(RequiresRole.class);
            if (role != null) {
                lines.add("   @RequiresRole -> " + role.value());
            }
        }

        return lines;
    }
}
