package com.samabcde.analyse.metric;

import com.samabcde.analyse.info.MoveInfo;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class MoveMetricExtractor {
    private static final Pattern MOVE_INFO_START = Pattern.compile("(?<!\\S)info move\\s+");
    private static final Set<String> MOVE_INFO_END_FIELDS = Set.of("rootInfo", "ownership", "ownershipStdev");
    private static final Set<String> PV_END_FIELDS = Set.of(
            "noResultValue", "pvVisits", "pvEdgeVisits", "movesOwnership", "movesOwnershipStdev",
            "rootInfo", "ownership", "ownershipStdev");

    public MoveMetric extractMoveMetric(MoveInfo moveInfo) {
        String raw = moveInfo.info();
        Map<Integer, ParsedInfo> infosByOrder = new TreeMap<>();
        Matcher matcher = MOVE_INFO_START.matcher(raw);
        List<Integer> starts = new ArrayList<>();
        while (matcher.find()) {
            starts.add(matcher.start());
        }
        for (int i = 0; i < starts.size(); i++) {
            int end = i + 1 < starts.size() ? starts.get(i + 1) : raw.length();
            String section = raw.substring(starts.get(i), end).trim();
            int rootStart = firstFieldIndex(section, MOVE_INFO_END_FIELDS);
            if (rootStart >= 0) {
                section = section.substring(0, rootStart).trim();
            }
            ParsedInfo parsedInfo = parseInfo(section);
            infosByOrder.put(parsedInfo.order(), parsedInfo);
        }
        List<ParsedInfo> infos = List.copyOf(infosByOrder.values());
        if (infos.isEmpty()) {
            throw new IllegalArgumentException("invalid info:" + raw);
        }
        ParsedInfo best = infos.getFirst();
        RootInfo rootInfo = parseRootInfo(raw);
        return MoveMetric.builder()
                .analyseKey(moveInfo.analyseKey())
                .bestMove(best.move())
                .winrate(best.winrate())
                .scoreLead(best.scoreLead())
                .scoreStdev(best.scoreStdev())
                .visits(best.visits())
                .noResultValue(best.noResultValue())
                .rootVisits(rootInfo.visits())
                .rawVarTimeLeft(rootInfo.rawVarTimeLeft())
                .rawNoResultProb(rootInfo.rawNoResultProb())
                .ownership(rootInfo.ownership())
                .ownershipStdev(rootInfo.ownershipStdev())
                .bestVariations(infos.stream().map(ParsedInfo::toMoveVariation).toList())
                .build();
    }

    private ParsedInfo parseInfo(String info) {
        String[] parts = info.split("\\s+", 4);
        if (parts.length < 4 || !parts[0].equals("info") || !parts[1].equals("move")) {
            throw new IllegalArgumentException("Can't parse info line: " + info);
        }
        String fields = parts[3];
        List<String> pv = principalVariation(fields);
        if (pv == null) {
            throw new IllegalArgumentException("Missing pv field in KataGo move info: " + info);
        }
        return new ParsedInfo(parts[2],
                requiredDecimal(fields, "winrate", info),
                requiredDecimal(fields, "scoreLead", info),
                optionalDecimal(fields, "scoreStdev"),
                optionalLong(fields, "visits"),
                optionalLong(fields, "edgeVisits"),
                optionalDecimal(fields, "noResultValue"),
                optionalDecimal(fields, "prior"),
                requiredInteger(fields, "order", info),
                pv,
                optionalDecimalList(fields, "movesOwnership"),
                optionalDecimalList(fields, "movesOwnershipStdev"));
    }

    private static List<String> principalVariation(String fields) {
        String[] tokens = fields.trim().split("\\s+");
        for (int i = 0; i < tokens.length; i++) {
            if (!tokens[i].equals("pv")) {
                continue;
            }
            List<String> moves = new ArrayList<>();
            for (int j = i + 1; j < tokens.length && !PV_END_FIELDS.contains(tokens[j]); j++) {
                moves.add(tokens[j]);
            }
            return List.copyOf(moves);
        }
        return null;
    }

    private static RootInfo parseRootInfo(String raw) {
        int rootInfoIndex = raw.indexOf("rootInfo ");
        String rootFields = "";
        if (rootInfoIndex >= 0) {
            int start = rootInfoIndex + "rootInfo ".length();
            String remaining = raw.substring(start);
            int end = firstFieldIndex(remaining, Set.of("ownership", "ownershipStdev"));
            rootFields = end < 0 ? remaining : remaining.substring(0, end);
        }
        List<BigDecimal> ownership = optionalDecimalList(raw, "ownership");
        List<BigDecimal> ownershipStdev = optionalDecimalList(raw, "ownershipStdev");
        return new RootInfo(optionalLong(rootFields, "visits"),
                optionalDecimal(rootFields, "rawVarTimeLeft"),
                optionalDecimal(rootFields, "rawNoResultProb"),
                ownership == null ? List.of() : ownership,
                ownershipStdev == null ? List.of() : ownershipStdev);
    }

    private static BigDecimal requiredDecimal(String fields, String name, String raw) {
        BigDecimal value = optionalDecimal(fields, name);
        if (value == null) {
            throw new IllegalArgumentException("Missing " + name + " field in KataGo move info: " + raw);
        }
        return value;
    }

    private static int requiredInteger(String fields, String name, String raw) {
        String value = fieldValue(fields, name);
        if (value == null) {
            throw new IllegalArgumentException("Missing " + name + " field in KataGo move info: " + raw);
        }
        return Integer.parseInt(value);
    }

    private static BigDecimal optionalDecimal(String fields, String name) {
        String value = fieldValue(fields, name);
        return value == null ? null : new BigDecimal(value);
    }

    private static Long optionalLong(String fields, String name) {
        String value = fieldValue(fields, name);
        return value == null ? null : Long.parseLong(value);
    }

    private static List<BigDecimal> optionalDecimalList(String fields, String name) {
        String[] tokens = fields.trim().split("\\s+");
        for (int i = 0; i < tokens.length; i++) {
            if (!tokens[i].equals(name)) {
                continue;
            }
            List<BigDecimal> values = new ArrayList<>();
            for (int j = i + 1; j < tokens.length; j++) {
                try {
                    values.add(new BigDecimal(tokens[j]));
                } catch (NumberFormatException e) {
                    break;
                }
            }
            return List.copyOf(values);
        }
        return null;
    }

    private static String fieldValue(String fields, String name) {
        String[] tokens = fields.trim().split("\\s+");
        for (int i = 0; i + 1 < tokens.length; i++) {
            if (tokens[i].equals(name)) {
                return tokens[i + 1];
            }
        }
        return null;
    }

    private static int firstFieldIndex(String text, Set<String> fields) {
        int earliest = -1;
        for (String field : fields) {
            Matcher matcher = Pattern.compile("(?<!\\S)" + Pattern.quote(field) + "(?=\\s)").matcher(text);
            if (matcher.find() && (earliest < 0 || matcher.start() < earliest)) {
                earliest = matcher.start();
            }
        }
        return earliest;
    }

    private record ParsedInfo(String move, BigDecimal winrate, BigDecimal scoreLead, BigDecimal scoreStdev,
                              Long visits, Long edgeVisits, BigDecimal noResultValue, BigDecimal prior,
                              int order, List<String> pv, List<BigDecimal> ownership,
                              List<BigDecimal> ownershipStdev) {
        private MoveVariation toMoveVariation() {
            return new MoveVariation(order, pv, visits, edgeVisits, winrate, scoreLead, scoreStdev,
                    noResultValue, prior, ownership, ownershipStdev);
        }
    }

    private record RootInfo(Long visits, BigDecimal rawVarTimeLeft, BigDecimal rawNoResultProb,
                            List<BigDecimal> ownership, List<BigDecimal> ownershipStdev) {
    }
}
