package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class TypeErasureTest {

    @Test
    void genericListsHaveSameRuntimeClass() {
        List<String> strings = new ArrayList<>();
        List<Integer> numbers = new ArrayList<>();

        assertAll(
                () -> assertEquals(ArrayList.class, strings.getClass()),
                () -> assertEquals(ArrayList.class, numbers.getClass()),
                () -> assertSame(strings.getClass(), numbers.getClass())
        );
    }
}
