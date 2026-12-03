# Contributing to Larava

Thank you for your interest in contributing to **Larava**!

## Development Setup

1. Install **JDK 21+** and **Maven 3.9+**.
2. Clone the repository and run the full test suite:
   ```bash
   mvn clean test
   ```

## Guidelines

- Keep external dependencies minimal; prefer standard JDK 21 APIs where practical.
- Every new feature or bug fix must include JUnit 5 tests.
- Follow the explicit, convention-over-configuration design described in `AGENTS.md`.
- Open a clear pull request describing the motivation, API design, and test coverage.
