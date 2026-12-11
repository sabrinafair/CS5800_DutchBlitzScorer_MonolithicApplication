package com.dutchblitzscorer;

import com.dutchblitzscorer.application.GameService;
import com.dutchblitzscorer.domain.factory.DutchBlitzGameCreator;
import com.dutchblitzscorer.domain.strategy.HighestScoreWinningStrategy;
import com.dutchblitzscorer.infrastructure.InMemoryGameStore;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class DutchBlitzScorerApplication {
    public static void main(String[] args) {
        SpringApplication.run(DutchBlitzScorerApplication.class, args);
    }

    // One shared service and in-memory store for the entire local application.
    @Bean
    public GameService gameService() {
        return new GameService(new DutchBlitzGameCreator(),
                new InMemoryGameStore(), new HighestScoreWinningStrategy());
    }
}
