package com.dutchblitzscorer.web;

import com.dutchblitzscorer.application.GameService;
import com.dutchblitzscorer.domain.factory.DutchBlitzGameCreator;
import com.dutchblitzscorer.domain.strategy.HighestScoreWinningStrategy;
import com.dutchblitzscorer.infrastructure.InMemoryGameStore;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GameControllerTest {
    private MockMvc mvc;
    private static final String GAME = "/api/game";
    private static final String ROUNDS = GAME + "/rounds";

    @BeforeEach
    void setUp() {
        GameService service = new GameService(new DutchBlitzGameCreator(), new InMemoryGameStore(),
                new HighestScoreWinningStrategy());
        ObjectMapper mapper = new ObjectMapper()
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
        mvc = MockMvcBuilders.standaloneSetup(new GameController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper)).build();
    }

    private void start() throws Exception {
        mvc.perform(post(GAME).contentType(APPLICATION_JSON).content("""
                {"names":["Alice","Bob","Cara"],"cards":["GREEN_PUMP","BLUE_PLOW","RED_BUGGY"]}
                """)).andExpect(status().isCreated());
    }

    private String scores(int a, int b, int c) {
        return "{\"scores\":[{\"playerId\":1,\"score\":%d},{\"playerId\":2,\"score\":%d},{\"playerId\":3,\"score\":%d}]}".formatted(a,b,c);
    }

    private void add(int a, int b, int c) throws Exception {
        mvc.perform(post(ROUNDS).contentType(APPLICATION_JSON).content(scores(a,b,c)))
                .andExpect(status().isOk());
    }

    @Test void createsAndDisplaysZeroScoresWithCards() throws Exception { // AC-1, AC-5
        start();
        mvc.perform(get(GAME)).andExpect(status().isOk())
                .andExpect(jsonPath("$.players.length()").value(3))
                .andExpect(jsonPath("$.players[0].name").value("Alice"))
                .andExpect(jsonPath("$.players[0].card").value("GREEN_PUMP"))
                .andExpect(jsonPath("$.totals['1']").value(0))
                .andExpect(jsonPath("$.rounds.length()").value(0))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test void missingGameReturns404() throws Exception {
        mvc.perform(get(GAME)).andExpect(status().isNotFound()).andExpect(jsonPath("$.message").exists());
        mvc.perform(post(ROUNDS).contentType(APPLICATION_JSON).content(scores(1,2,3))).andExpect(status().isNotFound());
        mvc.perform(delete(ROUNDS+"/last")).andExpect(status().isNotFound());
    }

    @Test void invalidStartPreservesExistingGame() throws Exception { // AC-2
        start(); add(15,-4,0);
        for (String body : new String[]{"{\"names\":[\"X\"]}", "{\"names\":[\"A\",\"B\",\"C\",\"D\",\"E\"]}",
                "{\"names\":[\"A\",\" \"]}", "{\"names\":[1,\"B\"]}",
                "{\"names\":[\"A\",\"B\"],\"cards\":[\"GREEN_PUMP\",\"GREEN_PUMP\"]}",
                "{\"names\":[\"A\",\"B\"],\"cards\":[\"UNKNOWN\",\"GREEN_PUMP\"]}",
                "{\"names\":[\"A\",\"B\"],\"cards\":null}"}) {
            mvc.perform(post(GAME).contentType(APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
        mvc.perform(get(GAME)).andExpect(jsonPath("$.players[0].name").value("Alice"))
                .andExpect(jsonPath("$.totals['1']").value(15));
    }

    @Test void signedScoresAndHistoryAreSerialized() throws Exception { // AC-3,4,5
        start(); add(20,-4,0); add(15,10,0);
        mvc.perform(get(GAME)).andExpect(jsonPath("$.rounds.length()").value(2))
                .andExpect(jsonPath("$.rounds[0].number").value(1))
                .andExpect(jsonPath("$.rounds[0].scores['2']").value(-4))
                .andExpect(jsonPath("$.totals['1']").value(35))
                .andExpect(jsonPath("$.totals['2']").value(6));
    }

    @Test void editAndDeleteAnyRoundRenumbersHistory() throws Exception { // expanded AC-6,7
        start(); add(15,-4,0); add(20,10,3); add(5,1,2);
        mvc.perform(put(ROUNDS+"/1").contentType(APPLICATION_JSON).content(scores(10,-4,0)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totals['1']").value(35));
        mvc.perform(delete(ROUNDS+"/2")).andExpect(status().isOk())
                .andExpect(jsonPath("$.rounds[1].number").value(2))
                .andExpect(jsonPath("$.rounds[1].scores['1']").value(5))
                .andExpect(jsonPath("$.totals['1']").value(15));
    }

    @Test void lastRoundAliasesStillWork() throws Exception { // AC-6,7
        start(); add(15,0,0);
        mvc.perform(put(ROUNDS+"/last").contentType(APPLICATION_JSON).content(scores(10,0,0)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totals['1']").value(10));
        mvc.perform(delete(ROUNDS+"/last")).andExpect(status().isOk()).andExpect(jsonPath("$.totals['1']").value(0));
    }

    @Test void emptyAndUnknownRoundErrors() throws Exception { // AC-8
        start();
        mvc.perform(put(ROUNDS+"/last").contentType(APPLICATION_JSON).content(scores(1,2,3))).andExpect(status().isConflict());
        mvc.perform(delete(ROUNDS+"/last")).andExpect(status().isConflict());
        mvc.perform(delete(ROUNDS+"/1")).andExpect(status().isConflict());
        add(1,2,3);
        mvc.perform(delete(ROUNDS+"/2")).andExpect(status().isNotFound());
        mvc.perform(delete(ROUNDS+"/0")).andExpect(status().isBadRequest());
        mvc.perform(delete(ROUNDS+"/abc")).andExpect(status().isBadRequest());
        mvc.perform(get(GAME)).andExpect(jsonPath("$.rounds.length()").value(1));
    }

    @Test void winnersAndCorrectionsAfterCompletion() throws Exception { // AC-9,10,11,12
        start(); add(70,70,10);
        mvc.perform(post(ROUNDS).contentType(APPLICATION_JSON).content(scores(10,10,0)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.winnerIds.length()").value(2));
        mvc.perform(post(ROUNDS).contentType(APPLICATION_JSON).content(scores(1,1,1))).andExpect(status().isConflict());
        mvc.perform(put(ROUNDS+"/1").contentType(APPLICATION_JSON).content(scores(60,60,10)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.winnerIds.length()").value(0));
        add(10,0,0);
        mvc.perform(get(GAME)).andExpect(jsonPath("$.winnerIds[0]").value(1));
        mvc.perform(delete(ROUNDS+"/1")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test void validNewGameReplacesPreviousGameWithDefaultCards() throws Exception { // AC-13
        start(); add(15,0,0);
        mvc.perform(post(GAME).contentType(APPLICATION_JSON).content("{\"names\":[\"D\",\"E\"]}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.players.length()").value(2))
                .andExpect(jsonPath("$.players[1].card").value("BLUE_PLOW"))
                .andExpect(jsonPath("$.rounds.length()").value(0)).andExpect(jsonPath("$.totals['1']").value(0));
    }

    @Test void badScoreTypesAndIdsDoNotMutateGame() throws Exception { // AC-14
        start(); add(15,0,0);
        String valid = scores(7,8,9);
        String[] invalid = {
                valid.replace("\"score\":7", "\"score\":7.0"), valid.replace("\"score\":7", "\"score\":7.5"),
                valid.replace("\"score\":7", "\"score\":\"7\""), valid.replace("\"score\":7", "\"score\":true"),
                valid.replace("\"score\":7", "\"score\":null"), valid.replace("\"score\":7", "\"score\":2147483648"),
                valid.replace("\"playerId\":1", "\"playerId\":2"), valid.replace("\"playerId\":1", "\"playerId\":9"),
                valid.replace("\"playerId\":1", "\"playerId\":\"1\""), "{\"scores\":[]}", "{\"scores\":[null]}",
                "{\"scores\":[{\"playerId\":1,\"score\":1}]}", "{\"scores\":[{\"playerId\":1}]}",
                valid + " {}", valid.replace("\"score\":7", "\"score\":7,\"score\":8"), "{"};
        for (String body : invalid) {
            mvc.perform(post(ROUNDS).contentType(APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
            mvc.perform(put(ROUNDS+"/1").contentType(APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
        mvc.perform(get(GAME)).andExpect(jsonPath("$.rounds.length()").value(1))
                .andExpect(jsonPath("$.totals['1']").value(15));
    }
}
