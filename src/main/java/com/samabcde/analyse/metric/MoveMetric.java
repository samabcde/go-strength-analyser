package com.samabcde.analyse.metric;

import com.samabcde.analyse.core.AnalyseKey;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@ToString
@Builder
@AllArgsConstructor
@EqualsAndHashCode
/*
 * Contain data needed to calculate go strength score
 * */
public class MoveMetric {
    @Getter
    private final AnalyseKey analyseKey;
    @Getter
    private final BigDecimal winrate;
    @Getter
    private final BigDecimal scoreLead;
    @Getter
    private final BigDecimal scoreStdev;
    @Getter
    private final Long visits;
    @Getter
    private final BigDecimal noResultValue;
    @Getter
    private final Long rootVisits;
    @Getter
    private final BigDecimal rawVarTimeLeft;
    @Getter
    private final BigDecimal rawNoResultProb;
    @Getter
    @Builder.Default
    private final List<BigDecimal> ownership = List.of();
    @Getter
    @Builder.Default
    private final List<BigDecimal> ownershipStdev = List.of();
    @Getter
    private final String bestMove;
    @Getter
    @Builder.Default
    private final List<MoveVariation> bestVariations = List.of();

    public MoveMetric(AnalyseKey analyseKey, BigDecimal winrate, BigDecimal scoreLead) {
        this.analyseKey = analyseKey;
        this.winrate = winrate;
        this.scoreLead = scoreLead;
        this.scoreStdev = null;
        this.visits = null;
        this.noResultValue = null;
        this.rootVisits = null;
        this.rawVarTimeLeft = null;
        this.rawNoResultProb = null;
        this.ownership = List.of();
        this.ownershipStdev = List.of();
        this.bestMove = "";
        this.bestVariations = List.of();
    }

    public int getMoveNo() {
        return this.analyseKey.moveNo();
    }

    public BigDecimal getBlackWinrate() {
        return this.getMoveNo() % 2 == 0 ? this.winrate : new BigDecimal("1").subtract(winrate);
    }

    public BigDecimal getBlackWinratePercentage() {
        return this.getBlackWinrate().multiply(new BigDecimal("100"));
    }

    public BigDecimal getBlackScoreLead() {
        return this.getMoveNo() % 2 == 0 ? scoreLead : scoreLead.negate();
    }

    public BigDecimal getRespectiveWinrate() {
        return new BigDecimal("1").subtract(winrate);
    }

    public BigDecimal getRespectiveScoreLead() {
        return scoreLead.negate();
    }

    public boolean isBlack() {
        return this.getMoveNo() % 2 == 0;
    }

    public String getOwnershipPerspective() {
        return isBlack() ? "B" : "W";
    }

    public boolean isWhite() {
        return !isBlack();
    }
}