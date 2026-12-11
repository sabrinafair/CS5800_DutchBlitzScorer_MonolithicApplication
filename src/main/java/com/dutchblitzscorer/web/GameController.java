package com.dutchblitzscorer.web;

import com.dutchblitzscorer.application.GameService;
import com.dutchblitzscorer.application.GameSnapshot;
import com.dutchblitzscorer.application.ScoreEntry;
import com.dutchblitzscorer.domain.model.Card;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

/** HTTP boundary: checks JSON types before passing values to the application facade. */
@RestController
@RequestMapping("/api/game")
public class GameController {
    private final GameService service;

    public GameController(GameService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GameSnapshot startGame(@RequestBody JsonNode body) {
        List<String> names = new ArrayList<>();
        for (JsonNode name : array(body, "names")) {
            if (!name.isTextual()) throw new IllegalArgumentException("Names must be strings.");
            names.add(name.textValue());
        }
        if (!body.has("cards")) return service.startGame(names);
        List<Card> cards = new ArrayList<>();
        for (JsonNode card : array(body, "cards")) {
            if (!card.isTextual()) throw new IllegalArgumentException("Select a valid card.");
            try { cards.add(Card.valueOf(card.textValue())); }
            catch (IllegalArgumentException e) { throw new IllegalArgumentException("Unknown card selection."); }
        }
        return service.startGame(names, cards);
    }

    @GetMapping
    public GameSnapshot getGame() { return service.getGame(); }

    @PostMapping("/rounds")
    public GameSnapshot addRound(@RequestBody JsonNode body) { return service.addRound(scores(body)); }

    @PutMapping("/rounds/{roundNumber}")
    public GameSnapshot editRound(@PathVariable("roundNumber") int number, @RequestBody JsonNode body) {
        return service.editRound(number, scores(body));
    }

    @DeleteMapping("/rounds/{roundNumber}")
    public GameSnapshot deleteRound(@PathVariable("roundNumber") int number) { return service.deleteRound(number); }

    @PutMapping("/rounds/last")
    public GameSnapshot editLastRound(@RequestBody JsonNode body) { return service.editLastRound(scores(body)); }

    @DeleteMapping("/rounds/last")
    public GameSnapshot deleteLastRound() { return service.deleteLastRound(); }

    private static JsonNode array(JsonNode body, String field) {
        if (body == null || !body.isObject() || !body.path(field).isArray()) {
            throw new IllegalArgumentException(field + " must be an array.");
        }
        return body.get(field);
    }

    private static List<ScoreEntry> scores(JsonNode body) {
        List<ScoreEntry> entries = new ArrayList<>();
        for (JsonNode entry : array(body, "scores")) {
            if (!entry.isObject()) throw new IllegalArgumentException("Each score must be an object.");
            entries.add(new ScoreEntry(integer(entry, "playerId"), integer(entry, "score")));
        }
        return entries;
    }

    // JsonNode avoids Jackson's implicit string/floating-point-to-integer coercion.
    private static int integer(JsonNode entry, String field) {
        JsonNode value = entry.path(field);
        if (!value.isIntegralNumber() || !value.canConvertToInt()) {
            throw new IllegalArgumentException(field + " must be a signed 32-bit integer.");
        }
        return value.intValue();
    }
}
