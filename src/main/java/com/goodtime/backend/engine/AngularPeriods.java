package com.goodtime.backend.engine;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

final class AngularPeriods {
    record Arc(int index, Instant from, Instant to) {}

    static List<Arc> divide(Instant start, Instant end, int divisions, ToDoubleFunction<Instant> angle) {
        var result = new ArrayList<Arc>();
        double segment = 360.0 / divisions;
        Instant from = start;
        int index = index(angle.applyAsDouble(start), segment);
        for (Instant cursor = start; cursor.isBefore(end); ) {
            Instant probe = Astronomy.earlier(cursor.plusSeconds(7200), end);
            int next = index(angle.applyAsDouble(probe), segment);
            if (index != next) {
                final int previousIndex = index;
                Instant transition = Astronomy.boundary(cursor, probe,
                        instant -> index(angle.applyAsDouble(instant), segment) != previousIndex);
                if (from.isBefore(transition)) result.add(new Arc(index, from, transition));
                from = transition;
                index = next;
            }
            cursor = probe;
        }
        if (from.isBefore(end)) result.add(new Arc(index, from, end));
        return List.copyOf(result);
    }

    private static int index(double angle, double segment) {
        return (int) Math.floor(Astronomy.normalize(angle) / segment);
    }
}
