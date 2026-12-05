package bank;

import bank.domain.*;
import bank.ports.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Учебные функции высшего порядка над списками.
 * Реализованы вручную, без Stream API.
 */
public final class CollectionFunctions {

    private CollectionFunctions() {
    }

    public static <T> List<T> filter(
            List<T> source,
            Predicate<? super T> condition) {
        if (source == null) {
            throw new IllegalArgumentException("Source list must not be null");
        }
        if (condition == null) {
            throw new IllegalArgumentException("Condition must not be null");
        }

        List<T> result = new ArrayList<>();
        for (T value : source) {
            if (condition.test(value)) {
                result.add(value);
            }
        }
        return result;
    }

    public static <T, R> List<R> map(
            List<T> source,
            Function<? super T, ? extends R> mapper) {
        if (source == null) {
            throw new IllegalArgumentException("Source list must not be null");
        }
        if (mapper == null) {
            throw new IllegalArgumentException("Mapper must not be null");
        }

        List<R> result = new ArrayList<>();
        for (T value : source) {
            result.add(mapper.apply(value));
        }
        return result;
    }

    public static <T> void forEach(
            List<T> source,
            Consumer<? super T> action) {
        if (source == null) {
            throw new IllegalArgumentException("Source list must not be null");
        }
        if (action == null) {
            throw new IllegalArgumentException("Action must not be null");
        }

        for (T value : source) {
            action.accept(value);
        }
    }
}
