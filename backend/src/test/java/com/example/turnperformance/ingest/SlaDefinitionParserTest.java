package com.example.turnperformance.ingest;

import com.example.turnperformance.model.AirportSla;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class SlaDefinitionParserTest {

    private static final String TABLE = """
            # Airport turn SLAs

            The target is the maximum total turn time for the airport.

            | Airport | Airport code | Target turn time |
            |---|---|---:|
            | London Gatwick | `LGW` | 40 minutes |
            | London Luton | `LTN` | 35 minutes |
            """;

    @Test
    void readsEachTableRowAndIgnoresEverythingElse() {
        assertThat(SlaDefinitionParser.parse(TABLE))
                .containsExactly(new AirportSla("LGW", 40), new AirportSla("LTN", 35));
    }

    @Test
    void failsWhenNoSlasAreDefined() {
        assertThatIllegalStateException().isThrownBy(() -> SlaDefinitionParser.parse("# Nothing here"));
    }

    @Test
    void failsWhenAnAirportIsDefinedTwice() {
        assertThatIllegalStateException()
                .isThrownBy(() -> SlaDefinitionParser.parse(TABLE + "| Gatwick again | `LGW` | 30 minutes |\n"))
                .withMessageContaining("LGW");
    }
}
