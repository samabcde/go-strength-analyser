package com.samabcde.analyse.metric;

import java.math.BigDecimal;
import java.util.List;

public record MoveVariation(
        int order,
        List<String> moves,
        Long visits,
        Long edgeVisits,
        BigDecimal winrate,
        BigDecimal scoreLead,
        BigDecimal scoreStdev,
        BigDecimal noResultValue,
        BigDecimal prior,
        List<BigDecimal> ownership,
        List<BigDecimal> ownershipStdev) {
    public MoveVariation {
        moves = List.copyOf(moves);
        ownership = ownership == null ? List.of() : List.copyOf(ownership);
        ownershipStdev = ownershipStdev == null ? List.of() : List.copyOf(ownershipStdev);
    }

    public MoveVariation(int order, List<String> moves) {
        this(order, moves, null, null, null, null, null, null, null, List.of(), List.of());
    }

    public String firstMove() {
        return moves.isEmpty() ? null : moves.getFirst();
    }
}
