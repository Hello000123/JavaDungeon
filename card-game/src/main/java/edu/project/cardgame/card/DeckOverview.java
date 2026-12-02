package edu.project.cardgame.card;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Immutable, read-only snapshot shared by both views. Never holds gameplay piles or a Player. */
public final class DeckOverview {
    public enum Sort {
        NAME("Name, then MP"), MP("MP, then name");
        private final String label;
        Sort(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }
    public record Entry(Card.Definition definition, long count) { }
    public record Composition(CardCategory category, long count, double percent) { }

    private final List<Entry> entries;
    private final int total;
    private final double average;
    private final List<Composition> composition;

    public DeckOverview(List<? extends Card> cards) {
        List<Card.Definition> definitions = cards.stream().map(Card::definition).toList();
        total = definitions.size();
        average = definitions.stream().mapToInt(Card.Definition::cost).average().orElse(0);
        entries = definitions.stream().collect(Collectors.groupingBy(d -> d, Collectors.counting()))
                .entrySet().stream().map(e -> new Entry(e.getKey(), e.getValue())).toList();
        Map<CardCategory, Long> counts = definitions.stream().collect(
                Collectors.groupingBy(Card.Definition::category, Collectors.counting()));
        composition = java.util.Arrays.stream(CardCategory.values()).map(category -> {
            long count = counts.getOrDefault(category, 0L);
            return new Composition(category, count, total == 0 ? 0 : 100.0 * count / total);
        }).toList();
    }

    public int totalCards() { return total; }
    public double averageCost() { return average; }
    public List<Composition> composition() { return composition; }

    /** Null category means all types. Secondary keys and effect parameters break every tie. */
    public List<Entry> entries(CardCategory category, Sort sort) {
        Objects.requireNonNull(sort, "sort");
        Comparator<Card.Definition> name = Comparator.comparing(Card.Definition::name,
                String.CASE_INSENSITIVE_ORDER).thenComparing(Card.Definition::name);
        Comparator<Card.Definition> cost = Comparator.comparingInt(Card.Definition::cost);
        Comparator<Card.Definition> order = (sort == Sort.NAME ? name.thenComparing(cost) : cost.thenComparing(name))
                .thenComparing(Card.Definition::category).thenComparing(Card.Definition::implementation)
                .thenComparing(Card.Definition::target).thenComparing(Card.Definition::description)
                .thenComparing(d -> d.parameters().toString());
        return entries.stream().filter(e -> category == null || e.definition().category() == category)
                .sorted(Comparator.comparing(Entry::definition, order)).toList();
    }

    public String summary() {
        return String.format(Locale.ROOT, "Whole deck: %d cards | Average MP: %.2f", total, average);
    }

    public String compositionText() {
        return composition.stream().map(c -> String.format(Locale.ROOT, "%s: %d (%.1f%%)",
                c.category(), c.count(), c.percent())).collect(Collectors.joining(" | "));
    }
}
