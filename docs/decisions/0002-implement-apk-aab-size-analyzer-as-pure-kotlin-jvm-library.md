# Implement APK/AAB size analyzer as pure Kotlin/JVM library

Status: accepted (generated, pending human review)

## Context

Need to break down APK/AAB size by category and compare builds with a budget.

## Decision

Use java.util.zip streaming with safety limits, categorize by path patterns, parse DEX headers manually, and provide CLI budget check.

## Consequences

No external dependencies, covers all acceptance criteria, tests build archives in memory.
