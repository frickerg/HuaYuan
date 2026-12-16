package io.mugen.huayuan.common;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("huayuan")
public record HuaYuanProperties(String zone, Limits limits, boolean demoTools, int quizPassPercent,
                                boolean toneUnit) {

    public record Limits(int newWordsPerDay, int newGrammarPointsPerDay, int newTonesPerDay,
                         int newPracticeCardsPerDay) {
    }
}
