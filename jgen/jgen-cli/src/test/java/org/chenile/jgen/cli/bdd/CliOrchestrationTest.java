package org.chenile.jgen.cli.bdd;

import io.cucumber.core.cli.Main;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Run CLI behaviour scenarios through the existing JUnit Jupiter test setup. */
class CliOrchestrationTest {
    @Test
    void cliOrchestration() {
        assertEquals(0, Main.run(new String[]{"--glue", "org.chenile.jgen.cli.bdd",
                "--plugin", "pretty", "classpath:features/cli-orchestration.feature"}, getClass().getClassLoader()));
    }
}
