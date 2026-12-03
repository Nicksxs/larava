package dev.larava.queue;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Laravel-style fluent Cron Task Scheduler.
 */
public final class Scheduler {

    public static final class ScheduledTask {
        private final String name;
        private final Runnable action;
        private CronExpression cron = new CronExpression("* * * * *");

        ScheduledTask(String name, Runnable action) {
            this.name = name;
            this.action = action;
        }

        public ScheduledTask cron(String expression) {
            this.cron = new CronExpression(expression);
            return this;
        }

        public ScheduledTask everyMinute() {
            return cron("* * * * *");
        }

        public ScheduledTask everyFiveMinutes() {
            return cron("*/5 * * * *");
        }

        public ScheduledTask hourly() {
            return cron("0 * * * *");
        }

        public ScheduledTask daily() {
            return cron("0 0 * * *");
        }

        public ScheduledTask dailyAt(int hour, int minute) {
            return cron(minute + " " + hour + " * * *");
        }

        public boolean isDue(ZonedDateTime now) {
            return cron.matches(now);
        }

        public String name() {
            return name;
        }

        public String expression() {
            return cron.expression();
        }
    }

    private final List<ScheduledTask> tasks = new ArrayList<>();

    public ScheduledTask call(String name, Runnable action) {
        ScheduledTask task = new ScheduledTask(name, action);
        tasks.add(task);
        return task;
    }

    public int runDue(ZonedDateTime now) {
        int executed = 0;
        for (ScheduledTask task : tasks) {
            if (task.isDue(now)) {
                task.action.run();
                executed++;
            }
        }
        return executed;
    }

    public List<ScheduledTask> tasks() {
        return List.copyOf(tasks);
    }
}
