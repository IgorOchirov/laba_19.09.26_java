package bank;

import bank.annotations.Audited;
import bank.annotations.RequiresRole;
import bank.domain.AccountNumber;
import bank.reflection.AnnotationInspector;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этапы 10-11: свои аннотации и reflection-инспектор.
 */
class AnnotationsReflectionTest {

    private final AnnotationInspector inspector = new AnnotationInspector();

    @Test
    void transferServiceIsAudited() {
        assertTrue(TransferService.class.isAnnotationPresent(Audited.class));
    }

    @Test
    void closeAccountRequiresAdminRole() throws NoSuchMethodException {
        Method method = BankService.class.getDeclaredMethod(
                "closeAccount", AccountNumber.class);

        RequiresRole role = method.getAnnotation(RequiresRole.class);

        assertAll(
                () -> assertNotNull(role),
                () -> assertEquals("ADMIN", role.value())
        );
    }

    @Test
    void inspectorReportsAuditedClassAndMethods() {
        List<String> lines = inspector.describe(TransferService.class);

        assertAll(
                () -> assertTrue(lines.contains("Class: bank.TransferService")),
                () -> assertTrue(lines.contains("@Audited: true")),
                () -> assertTrue(lines.contains("Declared methods:")),
                () -> assertTrue(lines.stream().anyMatch(line -> line.contains("transfer")))
        );
    }

    @Test
    void inspectorReportsRoleValue() {
        List<String> lines = inspector.describe(BankService.class);

        assertAll(
                () -> assertTrue(lines.stream().anyMatch(line -> line.contains("closeAccount"))),
                () -> assertTrue(lines.contains("   @RequiresRole -> ADMIN"))
        );
    }

    @Test
    void inspectPrintsReport() {
        PrintStream originalOut = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        try {
            System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
            inspector.inspect(BankService.class);
        } finally {
            System.setOut(originalOut);
        }

        String printed = output.toString(StandardCharsets.UTF_8);
        assertAll(
                () -> assertTrue(printed.contains("Class: bank.BankService")),
                () -> assertTrue(printed.contains("closeAccount")),
                () -> assertTrue(printed.contains("ADMIN"))
        );
    }
}
