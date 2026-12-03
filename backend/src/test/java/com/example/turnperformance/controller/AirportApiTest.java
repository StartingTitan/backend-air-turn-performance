package com.example.turnperformance.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@SpringBootTest
@AutoConfigureMockMvc
class AirportApiTest {

    private static final String WEEK = "from=2026-08-03&to=2026-08-09";

    @Autowired
    private MockMvc mvc;

    @Test
    void returnsAllFiveSlas() throws Exception {
        mvc.perform(get("/api/airports/slas"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [
                          {"airportCode": "LGW", "targetTurnMinutes": 40},
                          {"airportCode": "LTN", "targetTurnMinutes": 35},
                          {"airportCode": "MAN", "targetTurnMinutes": 42},
                          {"airportCode": "BRS", "targetTurnMinutes": 38},
                          {"airportCode": "AMS", "targetTurnMinutes": 45}
                        ]
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void summarisesEveryAirportForTheWeek() throws Exception {
        mvc.perform(get("/api/airports/performance?" + WEEK))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-08-03"))
                .andExpect(jsonPath("$.to").value("2026-08-09"))
                .andExpect(jsonPath("$.airports[*].airportCode").value(contains("LGW", "LTN", "MAN", "BRS", "AMS")))
                .andExpect(jsonPath("$.airports[*].turnCount").value(everyItem(is(28))))
                .andExpect(jsonPath("$.airports[*].dailyPerformance").value(everyItem(hasSize(7))))
                .andExpect(jsonPath("$.airports[?(@.airportCode == 'LGW')].turnsMeetingSla").value(contains(27)))
                .andExpect(jsonPath("$.airports[?(@.airportCode == 'LTN')].averageTurnMinutes").value(contains(35.1)))
                .andExpect(jsonPath("$.airports[?(@.airportCode == 'LTN')].turnsMissingSla").value(contains(15)))
                .andExpect(jsonPath("$.airports[?(@.airportCode == 'LTN')].slaCompliancePercentage").value(contains(46.4)))
                .andExpect(jsonPath("$.airports[?(@.airportCode == 'BRS')].slaCompliancePercentage").value(contains(85.7)));
    }

    @Test
    void returnsEveryTurnAndItsOperationsForOneAirport() throws Exception {
        mvc.perform(get("/api/airports/LGW/performance?from=2026-08-03&to=2026-08-03"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.airportCode").value("LGW"))
                .andExpect(jsonPath("$.turnCount").value(4))
                .andExpect(jsonPath("$.dailyPerformance", hasSize(1)))
                .andExpect(jsonPath("$.turns", hasSize(4)))
                .andExpect(jsonPath("$.turns[0].flightNumber").value("EZY8101"))
                .andExpect(jsonPath("$.turns[0].arrivalDateTime").value("2026-08-03T06:02:00"))
                .andExpect(jsonPath("$.turns[0].departureDateTime").value("2026-08-03T06:33:00"))
                .andExpect(jsonPath("$.turns[0].totalTurnMinutes").value(31.0))
                .andExpect(jsonPath("$.turns[0].slaTargetMinutes").value(40))
                .andExpect(jsonPath("$.turns[0].metSla").value(true))
                .andExpect(jsonPath("$.turns[0].operations[*].eventType").value(contains(
                        "aircraftUnloading", "aircraftCleaning", "aircraftLoading", "departurePreparation")))
                .andExpect(jsonPath("$.turns[0].operations[0].startedAt").value("2026-08-03T06:04:00"))
                .andExpect(jsonPath("$.turns[0].operations[0].durationMinutes").value(6.0));
    }

    @Test
    void returnsZerosForARangeWithoutTurns() throws Exception {
        mvc.perform(get("/api/airports/performance?from=2026-09-01&to=2026-09-07"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.airports", hasSize(0)));

        mvc.perform(get("/api/airports/AMS/performance?from=2026-09-01&to=2026-09-07"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.turnCount").value(0))
                .andExpect(jsonPath("$.averageTurnMinutes").value(0.0))
                .andExpect(jsonPath("$.slaCompliancePercentage").value(0.0))
                .andExpect(jsonPath("$.dailyPerformance", hasSize(0)))
                .andExpect(jsonPath("$.turns", hasSize(0)));
    }

    @Test
    void rejectsAnUnknownAirportWith404() throws Exception {
        mvc.perform(get("/api/airports/XYZ/performance?" + WEEK))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void treatsAirportCodesAsCaseSensitive() throws Exception {
        mvc.perform(get("/api/airports/lgw/performance?" + WEEK)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsMissingMalformedOrReversedDatesWith400() throws Exception {
        for (String query : new String[] {
                "", "from=2026-08-03", "to=2026-08-09", "from=2026-08-03&to=09-08-2026",
                "from=2026-8-3&to=2026-08-09", "from=2026-02-30&to=2026-03-01", "from=2026-08-09&to=2026-08-03"}) {
            mvc.perform(get("/api/airports/performance?" + query)).andExpect(status().isBadRequest());
            mvc.perform(get("/api/airports/LGW/performance?" + query)).andExpect(status().isBadRequest());
        }
    }

    @Test
    void allowsTheViteDevServerToCallTheApi() throws Exception {
        mvc.perform(get("/api/airports/slas").header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void servesSwaggerUi() throws Exception {
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Swagger UI")));
    }

    @Test
    void generatesTheOpenApiDefinitionFromTheAnnotations() throws Exception {
        String airportPerformance = "$.paths['/api/airports/{airportCode}/performance'].get";
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Aircraft Turn Performance API"))
                .andExpect(jsonPath("$.tags[*].name").value(contains("Airports")))
                .andExpect(jsonPath("$.paths.length()").value(3))
                .andExpect(jsonPath(airportPerformance + ".operationId").value("getAirportPerformance"))
                .andExpect(jsonPath(airportPerformance + ".responses.length()").value(4))
                .andExpect(jsonPath("$.paths['/api/airports/slas'].get.responses.length()").value(2))
                .andExpect(jsonPath("$.components.schemas.TurnDetail.readOnly").value(true))
                .andExpect(jsonPath("$.components.schemas.TurnOperation.properties.eventType.enum").value(hasSize(4)));
    }

    @Test
    void keepsTheCommittedOpenApiFileInSyncWithTheCode() throws Exception {
        String generated = mvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String committed = Files.readString(Path.of("openapi.yaml"));
        assertThat(committed)
                .as("backend/openapi.yaml is out of date. Regenerate it from /v3/api-docs.yaml (see backend/README.md)")
                .isEqualTo(generated);
    }

    @Test
    void reportsHealthyOnceTheDataHasLoaded() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
