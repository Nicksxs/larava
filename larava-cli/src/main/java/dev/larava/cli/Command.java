package dev.larava.cli;

import java.io.PrintStream;
import java.util.List;

/**
 * Artisan CLI command contract.
 */
public interface Command {
    String name();
    String description();
    int execute(List<String> args, PrintStream out) throws Exception;
}
