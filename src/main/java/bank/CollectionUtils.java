package bank;

import bank.domain.*;
import bank.ports.*;

import java.util.List;

public final class CollectionUtils {

    private CollectionUtils() {
    }

    public static <T> void copy(List<? extends T> source, List<? super T> target) {
        for (T value : source) {
            target.add(value);
        }
    }
}
