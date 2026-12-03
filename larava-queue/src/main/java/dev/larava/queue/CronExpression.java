package dev.larava.queue;

import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.Set;

/**
 * Standard 5-field cron expression parser and matcher ({@code minute hour dayOfMonth month dayOfWeek}).
 */
public final class CronExpression {

    private final String expression;
    private final Set<Integer> minutes;
    private final Set<Integer> hours;
    private final Set<Integer> daysOfMonth;
    private final Set<Integer> months;
    private final Set<Integer> daysOfWeek;

    public CronExpression(String expression) {
        String[] parts = expression.trim().split("\\s+");
        if (parts.length != 5) {
            throw new IllegalArgumentException("Cron expression must have exactly 5 fields: " + expression);
        }
        this.expression = expression.trim();
        this.minutes = parseField(parts[0], 0, 59);
        this.hours = parseField(parts[1], 0, 23);
        this.daysOfMonth = parseField(parts[2], 1, 31);
        this.months = parseField(parts[3], 1, 12);
        this.daysOfWeek = parseField(parts[4], 0, 6);
    }

    public boolean matches(ZonedDateTime dt) {
        int dow = dt.getDayOfWeek().getValue() % 7; // Sunday = 0, Monday = 1, ..., Saturday = 6
        return minutes.contains(dt.getMinute())
                && hours.contains(dt.getHour())
                && daysOfMonth.contains(dt.getDayOfMonth())
                && months.contains(dt.getMonthValue())
                && daysOfWeek.contains(dow);
    }

    public String expression() {
        return expression;
    }

    private static Set<Integer> parseField(String field, int min, int max) {
        Set<Integer> values = new HashSet<>();
        for (String token : field.split(",")) {
            token = token.trim();
            if (token.equals("*")) {
                addRange(values, min, max, 1);
            } else if (token.startsWith("*/")) {
                int step = Integer.parseInt(token.substring(2));
                addRange(values, min, max, step);
            } else if (token.contains("-")) {
                String[] rangeStep = token.split("/");
                int step = rangeStep.length > 1 ? Integer.parseInt(rangeStep[1]) : 1;
                String[] bounds = rangeStep[0].split("-");
                addRange(values, Integer.parseInt(bounds[0]), Integer.parseInt(bounds[1]), step);
            } else {
                int val = Integer.parseInt(token);
                if (val == 7 && max == 6) val = 0; // Sunday alias
                values.add(val);
            }
        }
        return values;
    }

    private static void addRange(Set<Integer> values, int start, int end, int step) {
        for (int i = start; i <= end; i += step) {
            values.add(i);
        }
    }
}
