import com.dutchblitzscorer.application.*;
import com.dutchblitzscorer.domain.factory.*;
import com.dutchblitzscorer.domain.model.*;
import com.dutchblitzscorer.domain.observer.*;
import com.dutchblitzscorer.domain.strategy.*;
import com.dutchblitzscorer.infrastructure.*;
import java.util.*;
import java.util.stream.IntStream;

/** Dependency-free core verification when Maven/JUnit are unavailable. */
public class Stage1Smoke {
    private static int passed;
    private static GameService service() {
        return new GameService(new DutchBlitzGameCreator(), new InMemoryGameStore(),
                new HighestScoreWinningStrategy());
    }
    private static GameService started() {
        GameService s = service();
        s.startGame(List.of("Alice", "Ben", "Cara"));
        return s;
    }
    private static List<ScoreEntry> scores(int... values) {
        return IntStream.range(0, values.length).mapToObj(i -> new ScoreEntry(i + 1, values[i])).toList();
    }
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Check failed");
    }
    private static void rejects(Class<? extends RuntimeException> expected, Runnable action) {
        try { action.run(); }
        catch (RuntimeException e) { if (expected.isInstance(e)) return; throw e; }
        throw new AssertionError("Expected " + expected.getSimpleName());
    }
    private static void run(String name, Runnable test) {
        try { test.run(); passed++; System.out.println("PASS " + name); }
        catch (Throwable e) { throw new AssertionError("FAIL " + name, e); }
    }
    public static void main(String[] args) {
        run("AC-01 valid setup", () -> {
            var g = started().getGame();
            check(g.players().size() == 3 && g.totals().equals(Map.of(1, 0L, 2, 0L, 3, 0L)));
            check(g.status() == GameStatus.ACTIVE && g.rounds().isEmpty());
        });
        run("AC-02 invalid setup atomicity", () -> {
            var s = started(); var before = s.addRound(scores(1,2,3));
            for (var names : List.of(List.of("A"), List.of("A","B","C","D","E"), List.of("A"," ")))
                rejects(IllegalArgumentException.class, () -> s.startGame(names));
            check(before.equals(s.getGame()));
        });
        run("AC-03 signed scores", () -> check(started().addRound(scores(15,-4,0)).totals().equals(Map.of(1,15L,2,-4L,3,0L))));
        run("AC-04 accumulation", () -> {
            var s = started(); s.addRound(scores(20,0,0)); check(s.addRound(scores(15,0,0)).totals().get(1) == 35L);
        });
        run("AC-05 snapshot data (not browser rendering)", () -> {
            var s = started(); s.addRound(scores(20,-4,0)); s.addRound(scores(15,4,0)); var g = s.getGame();
            check(g.players().stream().map(Player::name).toList().equals(List.of("Alice","Ben","Cara")));
            check(g.rounds().get(0).getScores().equals(Map.of(1,20,2,-4,3,0)) && g.rounds().get(1).getScores().equals(Map.of(1,15,2,4,3,0)));
            check(g.totals().equals(Map.of(1,35L,2,0L,3,0L)));
        });
        run("AC-06 edit latest", () -> {
            var s = started(); s.addRound(scores(20,0,0)); s.addRound(scores(15,0,0)); var g = s.editLastRound(scores(10,0,0));
            check(g.totals().get(1)==30L && g.rounds().get(1).getNumber()==2);
        });
        run("AC-07 delete latest", () -> {
            var s = started(); s.addRound(scores(20,0,0)); s.addRound(scores(10,0,0)); var g = s.deleteLastRound();
            check(g.totals().get(1)==20L && g.rounds().size()==1);
        });
        run("AC-08 empty history", () -> {
            var s = started(); var before = s.getGame();
            rejects(IllegalStateException.class, () -> s.editLastRound(scores(1,2,3)));
            rejects(IllegalStateException.class, s::deleteLastRound);
            rejects(IllegalStateException.class, () -> s.editRound(1,scores(1,2,3)));
            rejects(IllegalStateException.class, () -> s.deleteRound(1)); check(before.equals(s.getGame()));
        });
        run("AC-09 highest wins", () -> {
            var s = started(); s.addRound(scores(70,69,0)); var g = s.addRound(scores(10,7,0));
            check(g.status()==GameStatus.COMPLETED && g.winnerIds().equals(List.of(1)));
        });
        run("AC-10 tied winners at 75", () -> {
            var g = started().addRound(scores(75,75,74)); check(g.winnerIds().equals(List.of(1,2)) && g.status()==GameStatus.COMPLETED);
        });
        run("AC-11 completed add rejected", () -> {
            var s = started(); var before = s.addRound(scores(75,0,0));
            rejects(IllegalStateException.class, () -> s.addRound(scores(1,2,3))); check(before.equals(s.getGame()));
        });
        run("AC-12 edit/delete reopen", () -> {
            var s = started(); s.addRound(scores(70,0,0)); s.addRound(scores(10,0,0));
            var g = s.editLastRound(scores(4,0,0)); check(g.status()==GameStatus.ACTIVE && g.winnerIds().isEmpty());
            s.addRound(scores(2,0,0)); g=s.deleteLastRound(); check(g.status()==GameStatus.ACTIVE && g.winnerIds().isEmpty());
        });
        run("AC-13 replace game", () -> {
            var s = started(); s.addRound(scores(75,0,0)); var g=s.startGame(List.of("New A","New B"));
            check(g.totals().equals(Map.of(1,0L,2,0L)) && g.rounds().isEmpty() && g.status()==GameStatus.ACTIVE);
        });
        run("AC-14 invalid score entries (typed Java only)", () -> {
            var s = started(); var before=s.addRound(scores(5,-1,0));
            for (var invalid : List.of(scores(1,2), scores(1,2,3,4),
                List.of(new ScoreEntry(1,1),new ScoreEntry(1,2),new ScoreEntry(3,3)),
                List.of(new ScoreEntry(1,1),new ScoreEntry(2,2),new ScoreEntry(99,3)),
                List.of(new ScoreEntry(1,null),new ScoreEntry(2,2),new ScoreEntry(3,3)))) {
                rejects(IllegalArgumentException.class, () -> s.addRound(invalid));
                rejects(IllegalArgumentException.class, () -> s.editRound(1,invalid));
                check(before.equals(s.getGame()));
            }
        });
        run("Any-round edit/delete and renumbering", () -> {
            var s=started(); s.addRound(scores(10,2,0)); s.addRound(scores(20,3,0)); s.addRound(scores(30,4,0));
            check(s.editRound(1,scores(5,2,0)).totals().get(1)==55L);
            var g=s.deleteRound(2); check(g.totals().get(1)==35L && g.rounds().get(1).getNumber()==2 && g.rounds().get(1).getScores().get(1)==30);
            check(s.addRound(scores(1,1,1)).rounds().get(2).getNumber()==3);
        });
        run("Earlier corrections change winners and reopen", () -> {
            var s=started(); s.addRound(scores(50,50,0)); s.addRound(scores(30,26,0));
            check(s.editRound(1,scores(46,50,0)).winnerIds().equals(List.of(1,2)));
            check(s.editRound(1,scores(40,50,0)).winnerIds().equals(List.of(2)));
            check(s.deleteRound(1).status()==GameStatus.ACTIVE);
        });
        run("Invalid round targets atomicity", () -> {
            var s=started(); var before=s.addRound(scores(5,0,0));
            rejects(NoSuchElementException.class, () -> s.editRound(2,scores(1,2,3)));
            rejects(NoSuchElementException.class, () -> s.deleteRound(2));
            rejects(IllegalArgumentException.class, () -> s.deleteRound(0)); check(before.equals(s.getGame()));
        });
        run("Unique cards, duplicate names, default cards", () -> {
            var s=service(); var g=s.startGame(List.of("Same","Same"),List.of(Card.RED_BUGGY,Card.YELLOW_BUCKET));
            check(g.players().get(0).id()!=g.players().get(1).id() && g.players().get(0).card()==Card.RED_BUGGY);
            rejects(IllegalArgumentException.class, () -> s.startGame(List.of("A","B"),List.of(Card.BLUE_PLOW,Card.BLUE_PLOW)));
            rejects(IllegalArgumentException.class, () -> s.startGame(List.of("A","B"),List.of(Card.BLUE_PLOW)));
            check(g.equals(s.getGame()));
            check(s.startGame(List.of("A","B","C","D")).players().stream().map(Player::card).toList().equals(List.of(Card.values())));
        });
        run("Missing game", () -> { var s=service(); rejects(NoSuchElementException.class,s::getGame); rejects(NoSuchElementException.class, () -> s.addRound(scores(1,2))); });
        run("Immutable snapshot", () -> {
            var s=started(); var g=s.addRound(scores(1,2,3));
            rejects(UnsupportedOperationException.class, () -> g.rounds().get(0).getScores().put(1,99));
            rejects(UnsupportedOperationException.class, () -> g.totals().put(1,99L));
            s.editRound(1,scores(5,6,7)); check(g.totals().get(1)==1L && g.rounds().get(0).getScores().get(1)==1);
        });
        run("Long totals avoid overflow", () -> {
            var s=started(); s.addRound(scores(Integer.MIN_VALUE,0,0)); var g=s.addRound(scores(Integer.MIN_VALUE,0,0));
            check(g.totals().get(1)==-4294967296L && g.status()==GameStatus.ACTIVE);
        });
        run("Builder validation and observer notifications", () -> {
            var g=new DutchBlitzGameCreator().createGame(List.of("A","B"));
            var calls=new int[]{0}; g.registerObserver(new WinnerObserver(new HighestScoreWinningStrategy())); g.registerObserver(changed -> calls[0]++);
            var b=new Round.Builder(1,g.playerIds()).addScore(1,80);
            rejects(IllegalArgumentException.class,b::build); rejects(IllegalArgumentException.class, () -> b.addScore(1,5));
            rejects(IllegalArgumentException.class, () -> b.addScore(3,5)); var r=b.addScore(2,0).build();
            g.addRound(r); rejects(IllegalStateException.class, () -> g.addRound(r)); check(calls[0]==1);
            g.editRound(1,new Round.Builder(1,g.playerIds()).addScore(1,10).addScore(2,0).build()); g.deleteRound(1); check(calls[0]==3);
        });
        System.out.println("RESULT: " + passed + " core scenarios passed; no REST/browser/JUnit execution.");
    }
}
