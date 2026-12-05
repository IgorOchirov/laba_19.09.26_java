package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этап 7: Consumer выполняет действие над каждым элементом.
 */
class CollectionFunctionsForEachTest {

    @Test
    void forEachAppliesLambdaToEveryElement() {
        List<AccountSummary> summaries = summaries();
        List<AccountSummary> visited = new ArrayList<>();
        Consumer<AccountSummary> printer = summary -> visited.add(summary);

        CollectionFunctions.forEach(summaries, printer);

        assertEquals(summaries, visited);
    }

    @Test
    void forEachWithMethodReferencePrintsEveryElement() {
        List<AccountSummary> summaries = summaries();
        PrintStream originalOut = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        try {
            System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
            // method reference создаём после перенаправления System.out
            CollectionFunctions.forEach(summaries, System.out::println);
        } finally {
            System.setOut(originalOut);
        }

        String printed = output.toString(StandardCharsets.UTF_8);
        int lineCount = 0;
        for (String line : printed.split("\\R")) {
            if (!line.isBlank()) {
                lineCount++;
            }
        }

        final int printedLines = lineCount;
        assertAll(
                () -> assertEquals(2, printedLines),
                () -> assertTrue(printed
                        .contains("AccountSummary[number=AccountNumber[value=1111111111]"))
        );
    }

    @Test
    void forEachOnEmptyListDoesNothing() {
        List<AccountSummary> visited = new ArrayList<>();

        CollectionFunctions.forEach(new ArrayList<AccountSummary>(), visited::add);

        assertTrue(visited.isEmpty());
    }

    private List<AccountSummary> summaries() {
        List<AccountSummary> summaries = new ArrayList<>();
        summaries.add(new AccountSummary(new AccountNumber("1111111111"), "DebitAccount", 1_000));
        summaries.add(new AccountSummary(new AccountNumber("2222222222"), "CreditAccount", 5_000));
        return summaries;
    }
}
